from anyio.to_thread import run_sync
from argon2 import PasswordHasher
from argon2.exceptions import InvalidHashError, VerificationError

_hasher = PasswordHasher(
    time_cost=1,
    memory_cost=512,
    parallelism=1,
)


def hash_secret(secret: str) -> str:
    return _hasher.hash(secret)


def verify_secret(secret: str, hashed: str) -> bool:
    try:
        return _hasher.verify(hashed, secret)
    except (InvalidHashError, TypeError, VerificationError):
        return False


async def hash_secret_async(secret: str) -> str:
    return await run_sync(hash_secret, secret)


async def verify_secret_async(secret: str, hashed: str) -> bool:
    return await run_sync(verify_secret, secret, hashed)
