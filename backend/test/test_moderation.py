import pytest
from httpx import AsyncClient
from sqlalchemy.ext.asyncio import AsyncSession

from test.conftest import RecordedEvents, UserFactory
from test.test_membership import create_bonfire, invite, join
from test.test_message import expire_pause, history, send

MODERATION = "/api/v1/moderation"


@pytest.mark.asyncio
async def test_reports_require_access_and_review_is_moderator_only(
    async_client: AsyncClient,
    user_factory: UserFactory,
    events: RecordedEvents,
    monkeypatch: pytest.MonkeyPatch,
):
    author, author_headers = await user_factory("author")
    reporter, reporter_headers = await user_factory("reporter")
    moderator, moderator_headers = await user_factory("moderator")
    monkeypatch.setenv("MODERATOR_EMAIL", moderator.email)

    bonfire = await create_bonfire(async_client, author_headers)
    message = await send(
        async_client, bonfire, "Оскорбление", author_headers
    )
    assert message.status_code == 201
    message_id = message.json()["message"]["id"]
    report = {
        "target": "message",
        "target_id": message_id,
        "reason": "Оскорбление",
    }
    reports = f"{MODERATION}/reports"
    queue = f"{MODERATION}/queue"

    assert (
        await async_client.post(
            reports, json=report, headers=reporter_headers
        )
    ).status_code == 404
    assert (
        await join(async_client, bonfire, reporter_headers)
    ).status_code == 201
    for _ in range(2):
        assert (
            await async_client.post(
                reports, json=report, headers=reporter_headers
            )
        ).status_code == 204
    assert (
        await async_client.get(queue, headers=reporter_headers)
    ).status_code == 403
    pending = (
        await async_client.get(queue, headers=moderator_headers)
    ).json()
    assert len(pending) == 1
    assert pending[0]["excerpt"] == "Оскорбление"

    review = f"{queue}/{pending[0]['id']}/review"
    decision = {"resolution": "hide"}
    assert (
        await async_client.post(
            review, json=decision, headers=reporter_headers
        )
    ).status_code == 403
    assert (
        await async_client.post(
            review, json=decision, headers=moderator_headers
        )
    ).status_code == 204
    assert (
        await history(async_client, bonfire, reporter_headers)
    ).json() == []
    state = await async_client.get(
        f"{MODERATION}/state", headers=reporter_headers
    )
    assert state.json()["hidden_message_ids"] == [message_id]
    assert events.of_type("moderation.updated") == [
        ({author.id, reporter.id}, {})
    ]

    report.update(target="user", target_id=author.id)
    assert (
        await async_client.post(
            reports, json=report, headers=reporter_headers
        )
    ).status_code == 204
    pending = (
        await async_client.get(queue, headers=moderator_headers)
    ).json()
    assert (
        await async_client.post(
            f"{queue}/{pending[0]['id']}/review",
            json={"resolution": "suspend"},
            headers=moderator_headers,
        )
    ).status_code == 204
    assert (
        await history(async_client, bonfire, author_headers)
    ).status_code == 401
    assert events.closed == [author.id]


@pytest.mark.asyncio
async def test_block_filters_history_realtime_and_invitations(
    async_client: AsyncClient,
    user_factory: UserFactory,
    db_session: AsyncSession,
    events: RecordedEvents,
):
    author, author_headers = await user_factory("author")
    guest, guest_headers = await user_factory("guest")
    bonfire = await create_bonfire(async_client, author_headers)
    private = await create_bonfire(
        async_client, author_headers, is_open=False
    )
    assert (
        await join(async_client, bonfire, guest_headers)
    ).status_code == 201
    assert (
        await invite(async_client, private, "guest", author_headers)
    ).status_code == 204
    assert (
        await send(async_client, bonfire, "Первое", author_headers)
    ).status_code == 201
    assert (
        len(
            (await history(async_client, bonfire, guest_headers)).json()
        )
        == 1
    )

    block = f"{MODERATION}/blocks/{author.id}"
    assert (
        await async_client.put(block, headers=guest_headers)
    ).status_code == 204
    assert (
        await history(async_client, bonfire, guest_headers)
    ).json() == []
    state = await async_client.get(
        f"{MODERATION}/state", headers=guest_headers
    )
    assert [user["id"] for user in state.json()["blocked_users"]] == [
        author.id
    ]
    assert (
        await async_client.get(
            "/api/v1/me/invitations", headers=guest_headers
        )
    ).json() == []
    assert (
        await join(async_client, private, guest_headers)
    ).status_code == 404
    assert (
        await invite(async_client, private, "guest", author_headers)
    ).status_code == 403

    await expire_pause(db_session, author.id)
    assert (
        await send(async_client, bonfire, "Второе", author_headers)
    ).status_code == 201
    assert guest.id not in events.of_type("message.created")[-1][0]
    assert (
        await async_client.delete(block, headers=guest_headers)
    ).status_code == 204
    assert (
        len(
            (await history(async_client, bonfire, guest_headers)).json()
        )
        == 2
    )


@pytest.mark.asyncio
@pytest.mark.parametrize("path", ["/rules", "/privacy"])
async def test_legal_pages_are_public(
    async_client: AsyncClient, path: str
):
    response = await async_client.get(path)
    assert response.status_code == 200
    assert response.headers["content-type"].startswith("text/html")
    assert "send.zpko@gmail.com" in response.text
