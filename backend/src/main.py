from collections.abc import AsyncGenerator
from contextlib import asynccontextmanager

from fastapi import FastAPI, status
from fastapi.responses import JSONResponse
from sqlalchemy import text
from sqlalchemy.exc import SQLAlchemyError

from src.album.route import album_router
from src.auth import auth_router
from src.bonfire.route import bonfire_router, my_bonfires_router
from src.common import (
    Problem,
    create_database_if_not_exists,
    create_tables,
    engine,
    register_exception_handlers,
    session_factory,
)
from src.membership.route import (
    membership_router,
    my_invitations_router,
)
from src.message.route import message_router
from src.moderation.pages import legal_router
from src.moderation.route import moderation_router
from src.realtime.route import realtime_router
from src.reference.route import reference_router
from src.reference.seed import seed_topics
from src.user.route import media_router, profile_router


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncGenerator[None, None]:
    await create_database_if_not_exists()
    async with session_factory() as session, session.begin():
        await session.execute(
            text(
                "SELECT pg_advisory_xact_lock(hashtext('dcampfire.schema'))"
            )
        )
        await create_tables()
        await seed_topics(session)
    try:
        yield
    finally:
        await engine.dispose()


app = FastAPI(
    title="Dcampfire API",
    lifespan=lifespan,
    generate_unique_id_function=lambda route: route.name,
    responses={"default": {"model": Problem}},
)
register_exception_handlers(app)


@app.get("/health", include_in_schema=False)
async def health() -> JSONResponse:
    try:
        async with session_factory() as session:
            await session.execute(text("SELECT 1"))
    except (SQLAlchemyError, OSError):
        return JSONResponse(
            {"status": "unavailable"},
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
        )
    return JSONResponse({"status": "ok"})


for router in (
    auth_router,
    reference_router,
    profile_router,
    media_router,
    my_bonfires_router,
    bonfire_router,
    album_router,
    membership_router,
    my_invitations_router,
    message_router,
    moderation_router,
    realtime_router,
):
    app.include_router(router, prefix="/api/v1")

app.include_router(legal_router)
