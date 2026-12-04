from pathlib import Path

from fastapi import APIRouter
from fastapi.responses import FileResponse

legal_router = APIRouter(include_in_schema=False)
_PAGES = Path(__file__).parent


@legal_router.get("/rules")
async def rules() -> FileResponse:
    return FileResponse(
        _PAGES / "rules.html", media_type="text/html; charset=utf-8"
    )


@legal_router.get("/privacy")
async def privacy() -> FileResponse:
    return FileResponse(
        _PAGES / "privacy.html", media_type="text/html; charset=utf-8"
    )
