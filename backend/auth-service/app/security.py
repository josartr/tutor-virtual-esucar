import base64
import hashlib
import hmac
import secrets

ITERATIONS = 120_000
KEY_LENGTH = 32


def new_salt() -> str:
    return base64.b64encode(secrets.token_bytes(16)).decode("utf-8")


def hash_password(password: str, salt: str) -> str:
    salt_bytes = base64.b64decode(salt.encode("utf-8"))
    derived = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt_bytes, ITERATIONS, dklen=KEY_LENGTH)
    return base64.b64encode(derived).decode("utf-8")


def verify_password(password: str, salt: str, expected_hash: str) -> bool:
    if not salt or not expected_hash:
        return False
    candidate = hash_password(password, salt)
    return hmac.compare_digest(candidate, expected_hash)
