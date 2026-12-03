from pydantic import BaseModel, Field
from models.entities import EvBoySearchChargerSnapshot, SearchStatus
from models.modifiers import NaiveDateTime
from typing import List, Dict
from datetime import datetime

class SpotAvgUsageDTOV1(BaseModel):
    model_config = {
        "from_attributes": True
    }
    spot_id: int = Field(alias="spotId")
    spot_name: str = Field(alias="spotName")
    long: float = Field(alias="long")
    lat: float = Field(alias="lat")
    avg_usage_by_daily: dict[str,float] = Field(alias="avgUsageByDaily")
from pydantic import BaseModel, Field
from typing import List, Dict, Optional
from models.modifiers import NaiveDateTime

# --- HA Multi Zone ---
class HAZoneRequest(BaseModel):
    id: str
    lat: float
    long: float

class SpotAvgUsageHAZonesAsyncRequestDTOV1(BaseModel):
    radius_meters: float = Field(alias="radiusMeters")
    start_time: NaiveDateTime = Field(alias="startTime")
    end_time: NaiveDateTime = Field(alias="endTime")

class SpotAvgUsageMultiGeoRequestDTOV1(BaseModel):
    zones: List[HAZoneRequest] = Field(alias="zones")
    radius_meters: float = Field(alias="radiusMeters")
    start_time: NaiveDateTime = Field(alias="startTime")
    end_time: NaiveDateTime = Field(alias="endTime")

class SpotAvgUsageWithZoneDTOV1(BaseModel):
    model_config = {
        "from_attributes": True
    }
    spot_id: int = Field(alias="spotId")
    spot_name: str = Field(alias="spotName")
    long: float = Field(alias="long")
    lat: float = Field(alias="lat")
    avg_usage_by_daily: dict[str,float] = Field(alias="avgUsageByDaily")
    linked_zone_id: str = Field(alias="linkedZoneId")
    linked_zone_name: str = Field(alias="linkedZoneName")

class SpotAvgUsagesMultiGeoResponseDTOV1(BaseModel):
    model_config = {
        "from_attributes": True
    }
    spots: List[SpotAvgUsageWithZoneDTOV1] = Field(alias="spots")


# --- Spot Detail (Charger Level) ---
class ChargerHistorySnapshot(BaseModel):
    time: str
    is_available: bool = Field(alias="isAvailable")
    charging_status: Optional[str] = Field(alias="chargingStatus")

class SpotChargerDetailDTO(BaseModel):
    charger_id: int = Field(alias="chargerId")
    web_id: str = Field(alias="webId")
    power_kw: float = Field(alias="powerKw")
    charger_type: Optional[str] = Field(alias="chargerType")
    history: List[ChargerHistorySnapshot]

class SpotChargerDetailResponseDTOV1(BaseModel):
    spot_id: int = Field(alias="spotId")
    chargers: List[SpotChargerDetailDTO]
