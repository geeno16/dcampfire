from typing import Any

from src.main import app

SCHEMA: dict[str, Any] = app.openapi()


def parameter(path: str, name: str) -> dict[str, Any]:
    operation = SCHEMA["paths"][f"/api/v1{path}"]["get"]
    return next(
        item["schema"]
        for item in operation["parameters"]
        if item["name"] == name
    )


def test_database_ids_are_int64():
    schemas = SCHEMA["components"]["schemas"]
    for model, field in (
        ("ProfileRead", "id"),
        ("UserBrief", "id"),
        ("BonfireCard", "id"),
        ("BonfireCard", "owner_id"),
        ("MessageRead", "id"),
        ("MessageRead", "bonfire_id"),
    ):
        assert schemas[model]["properties"][field]["format"] == "int64"
    bonfire_id = parameter("/bonfires/{bonfire_id}", "bonfire_id")
    assert bonfire_id["format"] == "int64"
    after_id = parameter("/bonfires/{bonfire_id}/messages", "after_id")
    assert {"type": "integer", "format": "int64"}.items() <= next(
        option
        for option in after_id["anyOf"]
        if option["type"] != "null"
    ).items()


def test_errors_are_described_by_problem():
    reference = {"$ref": "#/components/schemas/Problem"}
    for path in SCHEMA["paths"].values():
        for operation in path.values():
            responses = operation["responses"]
            assert "422" not in responses
            content = responses["default"]["content"]
            assert content["application/json"]["schema"] == reference


def test_avatar_download_declares_binary_images():
    operation = SCHEMA["paths"]["/api/v1/media/avatars/{name}"]["get"]
    content = operation["responses"]["200"]["content"]
    for media_type in ("image/jpeg", "image/png"):
        assert content[media_type]["schema"] == {
            "type": "string",
            "format": "binary",
        }


def test_bonfire_patch_declares_the_optional_nullable_album():
    schemas = SCHEMA["components"]["schemas"]
    patch = schemas["BonfireUpdateRequest"]
    assert not patch.get("required")
    fields = patch["properties"]
    assert fields["name"]["type"] == "string"
    assert {"type": "null"} in fields["album_url"]["anyOf"]
