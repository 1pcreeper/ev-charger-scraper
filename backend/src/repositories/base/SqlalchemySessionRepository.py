from typing import TypeVar, Generic, Type, Optional, List, Any
from sqlalchemy.orm import Session, scoped_session
from sqlalchemy.exc import SQLAlchemyError
from datetime import datetime

# Adjust this import based on your actual project structure
from models.entities import (
    Base,
    EvBoyArea,
    EvBoySpot,
    EvBoyCharger,
    EvBoySearch,
    EvBoySearchSpotSnapshot,
    EvBoySearchChargerSnapshot
)
from sqlalchemy.ext.asyncio import async_scoped_session, AsyncSession


class SqlalchemySessionRepository:
    """
    Base class holding the task-safe async session and transaction methods.
    IMPORTANT: 'session' must be injected as an async_scoped_session at app startup.
    """
    session: async_scoped_session | AsyncSession = None

    @classmethod
    def set_session(cls, session: async_scoped_session):
        """Inject the async_scoped_session into the base class."""
        cls.session = session

    @classmethod
    async def commit(cls) -> None:
        """Asynchronously commits the current transaction."""
        if cls.session is None:
            raise RuntimeError("Database session is not initialized.")
        try:
            await cls.session.commit()
        except SQLAlchemyError as e:
            await cls.session.rollback()
            raise e

    @classmethod
    async def rollback(cls) -> None:
        """Asynchronously rolls back the current transaction."""
        if cls.session is not None:
            await cls.session.rollback()

    @classmethod
    async def merge(cls, instance: Any) -> Any:
        """Asynchronously merges an instance into the current session state."""
        if cls.session is None:
            raise RuntimeError("Database session is not initialized.")
        return await cls.session.merge(instance)

    @classmethod
    async def begin(cls) -> Any:
        """
        Asynchronously starts a new transaction context.
        Usage: async with SqlalchemySessionRepository.begin():
        """
        if cls.session is None:
            raise RuntimeError("Database session is not initialized.")
        # Returns an async context manager, do not await directly her
        return await cls.session.begin()

    @classmethod
    async def flush(cls, instance: Any) -> Any:
        if cls.session is None:
            raise RuntimeError("Database session is not initialized.")
        return await cls.session.flush(instance)
