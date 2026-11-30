import os

BACKEND_SERVER_PORT = int(os.environ.get(
    "BACKEND_SERVER_PORT", 8000)
)
BACKEND_SERVER_DATABASE_SQLALCHEMY_URL: str = os.environ.get(
    "BACKEND_SERVER_DATABASE_SQLALCHEMY_URL", "postgresql+asyncpg://postgres:admin@localhost:5432/ev_charger_db"
)
BACKEND_SERVER_CORS_ORIGINS: str = os.environ.get(
    "BACKEND_SERVER_CORS_ORIGINS", "http://localhost:5173"
)
