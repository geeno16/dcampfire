import os
from typing import Annotated

from fastapi import APIRouter, Depends, Query, status
from sqlalchemy import delete, select
from sqlalchemy.dialects.postgresql import insert

from src.auth.dependency import CurrentUserDependency
from src.bonfire.model import Bonfire
from src.bonfire.service import BonfireService
from src.common.config import IdPath
from src.common.database import SessionDependency
from src.common.exception import (
    ConflictError,
    NotFoundError,
    PermissionDeniedError,
    UnprocessableError,
)
from src.membership.model import BonfireMember
from src.message.model import Message
from src.moderation.model import (
    HiddenMessage,
    ModerationReport,
    UserBlock,
    UserSuspension,
)
from src.moderation.repository import blocked_users
from src.moderation.schema import (
    ModerationState,
    ReportRead,
    ReportRequest,
    ReportTarget,
    Resolution,
    ReviewRequest,
)
from src.realtime.publisher import RealtimePublisher
from src.user.model import User
from src.user.service import avatar_url, user_brief

moderation_router = APIRouter(prefix="/moderation", tags=["Moderation"])


async def require_moderator(user: CurrentUserDependency) -> User:
    email = os.getenv("MODERATOR_EMAIL", "").strip().casefold()
    if not email or user.email.casefold() != email:
        raise PermissionDeniedError()
    return user


Moderator = Annotated[User, Depends(require_moderator)]


@moderation_router.get("/state")
async def get_moderation_state(
    user: CurrentUserDependency, session: SessionDependency
) -> ModerationState:
    blocked = await session.scalars(
        select(User)
        .where(User.id.in_(blocked_users(user.id)))
        .order_by(User.nickname)
    )
    hidden = await session.scalars(
        select(HiddenMessage.message_id)
        .join(Message, Message.id == HiddenMessage.message_id)
        .join(
            BonfireMember,
            BonfireMember.bonfire_id == Message.bonfire_id,
        )
        .where(BonfireMember.user_id == user.id)
    )
    return ModerationState(
        blocked_users=[user_brief(account) for account in blocked],
        hidden_message_ids=list(hidden),
    )


async def report_context(
    data: ReportRequest, user: User, session: SessionDependency
) -> tuple[int | None, str]:
    match data.target:
        case ReportTarget.MESSAGE:
            message = await session.get(Message, data.target_id)
            if message is None:
                raise NotFoundError()
            await BonfireService(session).get_for_member(
                user, message.bonfire_id
            )
            return message.author_id, message.body
        case ReportTarget.USER:
            target = await session.get(User, data.target_id)
            if target is None or not target.email_verified:
                raise NotFoundError("USER_NOT_FOUND")
            profile = avatar_url(target.avatar_path)
            return target.id, " ".join(
                part for part in (target.nickname, profile) if part
            )
        case ReportTarget.BONFIRE:
            bonfire = await session.get(Bonfire, data.target_id)
            if bonfire is None:
                raise NotFoundError("BONFIRE_NOT_FOUND")
            if not bonfire.is_open:
                await BonfireService(session).get_for_member(
                    user, bonfire.id
                )
            return bonfire.owner_id, " ".join(
                part
                for part in (bonfire.name, bonfire.album_title)
                if part
            )


@moderation_router.post(
    "/reports", status_code=status.HTTP_204_NO_CONTENT
)
async def submit_report(
    data: ReportRequest,
    user: CurrentUserDependency,
    session: SessionDependency,
) -> None:
    subject_id, excerpt = await report_context(data, user, session)
    if user.id == subject_id:
        raise UnprocessableError("OWN_CONTENT")
    await session.execute(
        insert(ModerationReport)
        .values(
            reporter_id=user.id,
            target=data.target.value,
            target_id=data.target_id,
            subject_id=subject_id,
            excerpt=excerpt,
            reason=data.reason,
        )
        .on_conflict_do_nothing(
            index_elements=["reporter_id", "target", "target_id"]
        )
    )


@moderation_router.put(
    "/blocks/{user_id}", status_code=status.HTTP_204_NO_CONTENT
)
async def block_user(
    user_id: IdPath,
    user: CurrentUserDependency,
    session: SessionDependency,
) -> None:
    if user.id == user_id:
        raise UnprocessableError("OWN_CONTENT")
    target = await session.get(User, user_id)
    if target is None or not target.email_verified:
        raise NotFoundError("USER_NOT_FOUND")
    await session.execute(
        insert(UserBlock)
        .values(blocker_id=user.id, blocked_id=user_id)
        .on_conflict_do_nothing()
    )
    RealtimePublisher(session).publish(
        [user.id], "moderation.updated", {}
    )


@moderation_router.delete(
    "/blocks/{user_id}", status_code=status.HTTP_204_NO_CONTENT
)
async def unblock_user(
    user_id: IdPath,
    user: CurrentUserDependency,
    session: SessionDependency,
) -> None:
    await session.execute(
        delete(UserBlock).where(
            UserBlock.blocker_id == user.id,
            UserBlock.blocked_id == user_id,
        )
    )
    RealtimePublisher(session).publish(
        [user.id], "moderation.updated", {}
    )


@moderation_router.get("/queue")
async def list_reports(
    moderator: Moderator,
    session: SessionDependency,
    limit: Annotated[int, Query(ge=1, le=100)] = 50,
) -> list[ReportRead]:
    reports = await session.scalars(
        select(ModerationReport)
        .where(ModerationReport.resolution.is_(None))
        .order_by(ModerationReport.id)
        .limit(limit)
    )
    return [ReportRead.model_validate(report) for report in reports]


async def hide_reported_content(
    report: ModerationReport, session: SessionDependency
) -> None:
    if report.target == ReportTarget.MESSAGE:
        message = await session.get(
            Message, report.target_id, with_for_update=True
        )
        if message is not None:
            await session.execute(
                insert(HiddenMessage)
                .values(message_id=message.id)
                .on_conflict_do_nothing()
            )
            members = await BonfireService(session).member_ids(
                message.bonfire_id
            )
            RealtimePublisher(session).publish(
                members, "moderation.updated", {}
            )
    elif report.target == ReportTarget.BONFIRE:
        bonfire = await session.get(
            Bonfire, report.target_id, with_for_update=True
        )
        if bonfire is not None:
            await BonfireService(session).remove(bonfire)
    else:
        raise UnprocessableError("INVALID_MODERATION_ACTION")


@moderation_router.post(
    "/queue/{report_id}/review", status_code=status.HTTP_204_NO_CONTENT
)
async def review_report(
    report_id: IdPath,
    data: ReviewRequest,
    moderator: Moderator,
    session: SessionDependency,
) -> None:
    report = await session.get(
        ModerationReport, report_id, with_for_update=True
    )
    if report is None:
        raise NotFoundError()
    if report.resolution == data.resolution.value:
        return
    if report.resolution is not None:
        raise ConflictError("REPORT_REVIEWED")

    if data.resolution in (Resolution.HIDE, Resolution.HIDE_SUSPEND):
        await hide_reported_content(report, session)
    if data.resolution in (Resolution.SUSPEND, Resolution.HIDE_SUSPEND):
        if (
            report.subject_id is None
            or report.subject_id == moderator.id
        ):
            raise UnprocessableError("INVALID_MODERATION_ACTION")
        await session.execute(
            insert(UserSuspension)
            .values(user_id=report.subject_id)
            .on_conflict_do_nothing()
        )
        RealtimePublisher(session).disconnect_user(report.subject_id)

    report.resolution = data.resolution.value
