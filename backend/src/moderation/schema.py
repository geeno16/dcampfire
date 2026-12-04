from datetime import datetime
from enum import StrEnum
from typing import Annotated

from pydantic import BaseModel, ConfigDict, Field, StringConstraints

from src.common.config import ID_MAX, Id
from src.user.schema import UserBrief


class ReportTarget(StrEnum):
    MESSAGE = "message"
    USER = "user"
    BONFIRE = "bonfire"


class ReportRequest(BaseModel):
    target: ReportTarget
    target_id: Annotated[Id, Field(ge=1, le=ID_MAX)]
    reason: Annotated[
        str,
        StringConstraints(
            strip_whitespace=True, min_length=1, max_length=250
        ),
    ]


class ModerationState(BaseModel):
    blocked_users: list[UserBrief]
    hidden_message_ids: list[Id]


class Resolution(StrEnum):
    DISMISS = "dismiss"
    HIDE = "hide"
    SUSPEND = "suspend"
    HIDE_SUSPEND = "hide_suspend"


class ReviewRequest(BaseModel):
    resolution: Resolution


class ReportRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: Id
    reporter_id: Id | None
    target: ReportTarget
    target_id: Id
    subject_id: Id | None
    excerpt: str
    reason: str
    created_at: datetime
