from sqlalchemy import Select, or_, select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import InstrumentedAttribute

from src.moderation.model import UserBlock, UserSuspension


def blocked_users(blocker_id: int) -> Select[tuple[int]]:
    return select(UserBlock.blocked_id).where(
        UserBlock.blocker_id == blocker_id
    )


async def interaction_blocked(
    session: AsyncSession, first: int, second: int
) -> bool:
    return bool(
        await session.scalar(
            select(either_blocked(first, second).exists())
        )
    )


def either_blocked(
    user_id: int, other_id: int | InstrumentedAttribute[int]
) -> Select[tuple[int]]:
    return select(UserBlock.blocked_id).where(
        or_(
            (UserBlock.blocker_id == user_id)
            & (UserBlock.blocked_id == other_id),
            (UserBlock.blocker_id == other_id)
            & (UserBlock.blocked_id == user_id),
        )
    )


async def suspended(session: AsyncSession, user_id: int) -> bool:
    return await session.get(UserSuspension, user_id) is not None
