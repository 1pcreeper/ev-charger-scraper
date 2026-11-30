import enum
from datetime import datetime
from sqlalchemy import Column, Integer, String, Boolean, DateTime, ForeignKey, Text, Enum, Numeric, func
from sqlalchemy.orm import declarative_base, relationship
from geoalchemy2 import Geometry
from sqlalchemy.dialects.postgresql import ARRAY, JSONB

Base = declarative_base()


class SearchStatus(enum.Enum):
    PENDING = 'PENDING'
    PROCESSING = 'PROCESSING'
    READY = 'READY'
    FAILED = 'FAILED'

# 1. Abstract Mixin to handle the PostgreSQL INHERITS logic


class AbstractAuditableEntity(object):
    """Provides the columns from abstract_auditable_entity and the common is_active flag."""
    __abstract__ = True
    created_at = Column(DateTime, server_default=func.now())
    updated_at = Column(DateTime, onupdate=func.now())
    is_active = Column(Boolean, server_default='true')

# 2. Area Model


class EvBoyArea(AbstractAuditableEntity, Base):
    __tablename__ = 'ev_boy_areas'

    id = Column(Integer, primary_key=True, autoincrement=True)
    name = Column(String(255), nullable=False)


class EvBoyServiceProvider(AbstractAuditableEntity, Base):
    __tablename__ = 'ev_boy_service_providers'

    id = Column(Integer, primary_key=True, autoincrement=True)
    name = Column(String(255), nullable=False)
    key = Column(String(255), nullable=False)

# 3. Spot Model


class EvBoySpot(AbstractAuditableEntity, Base):
    __tablename__ = 'ev_boy_spots'

    id = Column(Integer, primary_key=True, autoincrement=True)
    name = Column(Text, nullable=False)
    geom = Column(Geometry(geometry_type='POINT', srid=4326))
    area_id = Column(Integer, ForeignKey(
        'ev_boy_areas.id', ondelete='CASCADE'), nullable=False)
    address = Column(Text)
    service_provider_id = Column(Integer, ForeignKey(
        'ev_boy_service_providers.id', ondelete='CASCADE'))
    parking_instructions = Column(Text)
    charger_address_with_parking_instructions = Column(Text)

    # Many-To-One relationship only
    area = relationship("EvBoyArea")
    service_provider = relationship("EvBoyServiceProvider")

# 4. Charger Model


class EvBoyCharger(AbstractAuditableEntity, Base):
    __tablename__ = 'ev_boy_chargers'

    id = Column(Integer, primary_key=True, autoincrement=True)
    spot_id = Column(Integer, ForeignKey(
        'ev_boy_spots.id', ondelete='CASCADE'), nullable=False)
    web_id = Column(Text, unique=True, nullable=False)

    # Many-To-One relationship only
    spot = relationship("EvBoySpot")

# 5. Search Model


class EvBoySearch(AbstractAuditableEntity, Base):
    __tablename__ = 'ev_boy_searches'

    id = Column(Integer, primary_key=True, autoincrement=True)
    search_at = Column(DateTime, server_default=func.now(), unique=True)
    status = Column(Enum(SearchStatus, name='search_status'),
                    server_default='PENDING')

# 6. Search Spot Snapshot Model


class EvBoySearchSpotSnapshot(AbstractAuditableEntity, Base):
    __tablename__ = 'ev_boy_search_spot_snapshots'

    id = Column(Integer, primary_key=True, autoincrement=True)
    search_id = Column(Integer, ForeignKey(
        'ev_boy_searches.id', ondelete='CASCADE'), nullable=False)
    spot_id = Column(Integer, ForeignKey(
        'ev_boy_spots.id', ondelete='CASCADE'), nullable=False)
    latitude_map_display = Column(Numeric(30, 10))
    longitude_map_display = Column(Numeric(30, 10))
    station_plug_types = Column(ARRAY(Text))
    free_or_paid_description = Column(Text)
    paid_fee_description = Column(Text)
    is_free_parking_when_charging = Column(Boolean)
    is_paid_charge_exist = Column(Boolean)
    is_free_charge_exist = Column(Boolean)

    # Many-To-One relationships only
    search = relationship("EvBoySearch")
    spot = relationship("EvBoySpot")

# 7. Search Charger Snapshot Model


class EvBoySearchChargerSnapshot(AbstractAuditableEntity, Base):
    __tablename__ = 'ev_boy_search_charger_snapshots'

    id = Column(Integer, primary_key=True, autoincrement=True)
    search_id = Column(Integer, ForeignKey(
        'ev_boy_searches.id', ondelete='CASCADE'), nullable=False)
    charger_id = Column(Integer, ForeignKey(
        'ev_boy_chargers.id', ondelete='CASCADE'), nullable=False)
    actual_charging_status = Column(Text)
    parking_lot = Column(Text)
    charger_type = Column(Text)
    charging_fee = Column(Numeric(20, 5))
    charging_fee_unit = Column(Text)
    charging_power_kw = Column(Numeric(20, 5))
    is_fake_available_status = Column(Boolean, server_default='false')
    is_available = Column(Boolean, nullable=False)

    # Many-To-One relationships only
    search = relationship("EvBoySearch")
    charger = relationship("EvBoyCharger")

# 8. Background Task Model
class EvBoyTask(AbstractAuditableEntity, Base):
    __tablename__ = 'ev_boy_tasks'

    id = Column(String(36), primary_key=True)
    status = Column(Enum(SearchStatus, name='search_status'), server_default='PENDING')
    task_type = Column(String(50), nullable=False)
    request_params = Column(JSONB, nullable=True)
    result_data = Column(JSONB, nullable=True)

