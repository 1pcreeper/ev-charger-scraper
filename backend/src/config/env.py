import os

BACKEND_SERVER_PORT = int(os.environ.get(
    "BACKEND_SERVER_PORT", 8000)
)
BACKEND_SERVER_DATABASE_SQLALCHEMY_URL = os.environ.get(
    "BACKEND_SERVER_DATABASE_SQLALCHEMY_URL", "postgresql+asyncpg://postgres:admin@localhost:5432/ev_charger_db"
)
