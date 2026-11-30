from typing import TypeVar, Generic, Type, Optional, List, Any, Sequence
from sqlalchemy import select
from sqlalchemy.orm import Session, scoped_session
from sqlalchemy.exc import SQLAlchemyError
from datetime import datetime
# Adjust this import based on your actual project structure
from repositories.base.SqlalchemySessionRepository import SqlalchemySessionRepository
from models.entities import (
    EvBoyArea,
    EvBoySpot,
    EvBoyCharger,
    EvBoySearch,
    EvBoySearchSpotSnapshot,
    EvBoySearchChargerSnapshot
)
from models.entities import Base

# Define a generic type variable that is bound to your SQLAlchemy Base
ModelType = TypeVar("ModelType", bound=Base)


class AbstractBaseRepository(SqlalchemySessionRepository, Generic[ModelType]):
    """
    Generic Asynchronous CRUD repository.
    Inherits the class-level async session from SqlalchemySessionRepository.
    """

    def __init__(self, model: Type[ModelType]):
        self.model = model

    async def find_all(self) -> Sequence[ModelType]:
        """Asynchronously fetches all records for the model."""
        stmt = select(self.model)
        result = await self.session.execute(stmt)
        return result.scalars().all()

    async def find_by_id(self, record_id: int) -> Optional[ModelType]:
        """Asynchronously fetches a single record by its ID."""
        stmt = select(self.model).where(self.model.id == record_id)
        result = await self.session.execute(stmt)
        return result.scalar_one_or_none()

    async def save(self, instance: ModelType) -> ModelType:
        """Adds and asynchronously flushes the instance to get an ID."""
        self.session.add(instance)
        await self.session.flush()
        return instance

    async def save_all(self, instances: List[ModelType]) -> List[ModelType]:
        """Adds and asynchronously flushes multiple instances."""
        self.session.add_all(instances)
        await self.session.flush()
        return instances

    async def delete(self, instance: ModelType) -> None:
        """Asynchronously deletes an instance and flushes the state."""
        await self.session.delete(instance)
        await self.session.flush()

    async def delete_by_id(self, record_id: int) -> bool:
        """Finds a record by ID and deletes it if found."""
        instance = await self.find_by_id(record_id)
        if instance:
            await self.delete(instance)
            return True
        return False
