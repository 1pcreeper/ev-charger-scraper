import os
from contextlib import asynccontextmanager
from fastapi import FastAPI
from alembic.config import Config
from alembic import command


def run_migrations():
    """Programmatically run alembic upgrade head."""
    # Ensure you are pointing to the correct alembic.ini
    # It's safest to use an absolute path to avoid working directory issues
    current_dir = os.path.dirname(os.path.realpath(__file__))
    alembic_ini_path = os.path.join(current_dir, "../alembic.ini")

    alembic_cfg = Config(alembic_ini_path)

    print("Running database migrations...")
    command.upgrade(alembic_cfg, "head")
    print("Migrations complete!")
