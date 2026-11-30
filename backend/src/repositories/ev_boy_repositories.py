from typing import TypeVar, Generic, Type, Optional, List, Any, Tuple
from sqlalchemy.orm import Session, scoped_session
from sqlalchemy.exc import SQLAlchemyError
from sqlalchemy import func, cast
from geoalchemy2 import Geography
from datetime import datetime
from sqlalchemy import select
from geoalchemy2.shape import to_shape
from sqlalchemy.orm import joinedload
# Adjust this import based on your actual project structure
from models.entities import (
    Base,
    EvBoyArea,
    EvBoyServiceProvider,
    EvBoySpot,
    EvBoyCharger,
    EvBoySearch,
    EvBoySearchSpotSnapshot,
    EvBoySearchChargerSnapshot,
    EvBoyTask
)
from models.entities import SearchStatus

from repositories.base.AbstractBaseRepository import AbstractBaseRepository
from sqlalchemy.orm import selectinload

class EvBoyAreaRepository(AbstractBaseRepository[EvBoyArea]):
    def __init__(self):
        super().__init__(EvBoyArea)

    async def find_by_name(self, name: str) -> Optional[EvBoyArea]:
        stmt = select(self.model).where(self.model.name == name)
        result = await self.session.execute(stmt)
        return result.scalars().first()


class EvBoyServiceProviderRepository(AbstractBaseRepository[EvBoyServiceProvider]):
    def __init__(self):
        super().__init__(EvBoyServiceProvider)

    async def find_by_key(self, key: str) -> Optional[EvBoyServiceProvider]:
        stmt = select(self.model).where(self.model.key == key)
        result = await self.session.execute(stmt)
        return result.scalars().first()


class EvBoySpotRepository(AbstractBaseRepository[EvBoySpot]):
    def __init__(self):
        super().__init__(EvBoySpot)

    async def find_by_geom_range(self, geom: str, radius_meters: float) -> List[EvBoySpot]:
        target_point = cast(func.ST_GeomFromText(geom, 4326), Geography)
        model_point = cast(self.model.geom, Geography)

        stmt = (
            select(self.model)
            .where(
                func.ST_DWithin(model_point, target_point, radius_meters)
            )
            # Optional: sort results from closest to farthest
            .order_by(func.ST_Distance(model_point, target_point))
        )
        result = await self.session.execute(stmt)
        return list(result.scalars().all())

    async def find_by_geom_and_name(self, geom: str, name: str) -> Optional[EvBoySpot]:
        stmt = select(self.model).where(
            func.ST_Equals(self.model.geom, func.ST_GeomFromText(geom, 4326)),
            self.model.name == name
        )
        result = await self.session.execute(stmt)
        return result.scalars().first()

    def get_long_lat(self, spot: EvBoySpot) -> Optional[Tuple[float, float]]:
        shapely_point = to_shape(spot.geom)
        return (shapely_point.x, shapely_point.y)


class EvBoyChargerRepository(AbstractBaseRepository[EvBoyCharger]):
    def __init__(self):
        super().__init__(EvBoyCharger)

    async def find_by_web_id(self, web_id: str) -> Optional[EvBoyCharger]:
        """Queries the UNIQUE(web_id) constraint."""
        stmt = select(self.model).where(self.model.web_id == web_id)
        result = await self.session.execute(stmt)
        return result.scalars().first()

    async def find_by_spot_id(self, spot_id: int) -> List[EvBoyCharger]:
        """Queries the UNIQUE(web_id) constraint."""
        stmt = select(self.model).where(self.model.spot_id == spot_id)
        result = await self.session.execute(stmt)
        return result.scalars().all()


class EvBoySearchRepository(AbstractBaseRepository[EvBoySearch]):
    def __init__(self):
        super().__init__(EvBoySearch)

    async def find_by_search_at(self, search_at: datetime) -> Optional[EvBoySearch]:
        """Queries the UNIQUE(search_at) constraint."""
        stmt = select(self.model).where(
            self.model.search_at == search_at,
            self.model.is_active == True
        )
        result = await self.session.execute(stmt)
        return result.scalars().first()

    async def find_by_search_at_range_first(self, start_at: datetime, end_at: datetime) -> Optional[EvBoySearch]:
        stmt = select(self.model).where(
            self.model.search_at >= start_at,
            self.model.search_at <= end_at,
            self.model.status == SearchStatus.READY,
            self.model.is_active == True
        ).order_by(self.model.search_at.asc())
        result = await self.session.execute(stmt)
        return result.scalars().first()

    async def find_by_search_at_range_last(self, start_at: datetime, end_at: datetime) -> Optional[EvBoySearch]:
        stmt = select(self.model).where(
            self.model.search_at >= start_at,
            self.model.search_at <= end_at,
            self.model.status == SearchStatus.READY,
            self.model.is_active == True
        ).order_by(self.model.search_at.desc())
        result = await self.session.execute(stmt)
        return result.scalars().first()


class EvBoySearchSpotSnapshotRepository(AbstractBaseRepository[EvBoySearchSpotSnapshot]):
    def __init__(self):
        super().__init__(EvBoySearchSpotSnapshot)

    async def find_by_search_and_spot(self, search_id: int, spot_id: int) -> Optional[EvBoySearchSpotSnapshot]:
        """Queries the UNIQUE(search_id, spot_id) constraint."""
        stmt = select(self.model).where(
            self.model.search_id == search_id,
            self.model.spot_id == spot_id
        )
        result = await self.session.execute(stmt)
        return result.scalars().first()

    async def find_by_search_id(self, search_id: int, page: int, per_page: int) -> List[EvBoySearchSpotSnapshot]:
        """Queries the search_id constraint."""
        offset_val = (page) * per_page
        stmt = select(self.model).options(joinedload(self.model.spot)).where(
            self.model.search_id == search_id,
            self.model.is_active == True
        ).offset(offset_val).limit(per_page)
        result = await self.session.execute(stmt)
        return result.scalars().all()


class EvBoySearchChargerSnapshotRepository(AbstractBaseRepository[EvBoySearchChargerSnapshot]):
    def __init__(self):
        super().__init__(EvBoySearchChargerSnapshot)

    async def find_by_search_and_charger(self, search_id: int, charger_id: int) -> Optional[EvBoySearchChargerSnapshot]:
        """Queries the UNIQUE(search_id, charger_id) constraint."""
        stmt = select(self.model).where(
            self.model.search_id == search_id,
            self.model.charger_id == charger_id
        )
        result = await self.session.execute(stmt)
        return result.scalars().first()

    async def find_by_charger(self, charger_id: int) -> List[EvBoySearchChargerSnapshot]:
            """Queries the UNIQUE(charger_id) constraint."""
            stmt = select(self.model).options(selectinload(self.model.search)).where(
                self.model.charger_id == charger_id
            )
            result = await self.session.execute(stmt)
            return result.scalars().all()

class EvBoyTaskRepository(AbstractBaseRepository[EvBoyTask]):
    def __init__(self):
        super().__init__(EvBoyTask)

    async def find_all_tasks(self, limit: int = 50):
        stmt = select(self.model).order_by(self.model.created_at.desc()).limit(limit)
        result = await self.session.execute(stmt)
        return list(result.scalars().all())

    async def find_active_task(self):
        from models.entities import SearchStatus
        stmt = select(self.model).where(self.model.status.in_([SearchStatus.PENDING, SearchStatus.PROCESSING]))
        result = await self.session.execute(stmt)
        return result.scalars().first()

    async def find_by_id(self, record_id: Any) -> Optional[EvBoyTask]:
        stmt = select(self.model).where(self.model.id == record_id)
        result = await self.session.execute(stmt)
        return result.scalars().first()
    async def find_by_geom_range_multi(self, zones: list, radius_meters: float) -> list:
        # Expects a list of dicts: {"lat": float, "long": float, "zone_id": str, "zone_name": str}
        # To avoid massive unions, we will loop in python or use a compiled statement
        # For simplicity and DB safety, we do it via separate queries and merge in service.
        results = []
        for z in zones:
            geom_str = f"POINT({z['long']} {z['lat']})"
            target_point = cast(func.ST_GeomFromText(geom_str, 4326), Geography)
            model_point = cast(self.model.geom, Geography)
            stmt = select(self.model).where(func.ST_DWithin(model_point, target_point, radius_meters))
            res = await self.session.execute(stmt)
            spots = res.scalars().all()
            for s in spots:
                results.append({"spot": s, "linked_zone_id": z['zone_id'], "linked_zone_name": z['zone_name']})
        return results
