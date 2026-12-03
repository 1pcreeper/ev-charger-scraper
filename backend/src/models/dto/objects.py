import pydantic
import typing


class SpotAvgUsageDTOV1(pydantic.BaseModel):
    model_config: pydantic.ConfigDict = {
        "from_attributes": True
    }
    spot_id: int = pydantic.Field(alias="spotId")
    spot_name: str = pydantic.Field(alias="spotName")
    long: float = pydantic.Field(alias="long")
    lat: float = pydantic.Field(alias="lat")
    avg_usage_by_daily: dict[str, float] = pydantic.Field(
        alias="avgUsageByDaily")

# --- HA Multi Zone ---


class HAZoneRequest(pydantic.BaseModel):
    id: str
    lat: float
    long: float


class SpotAvgUsageWithZoneDTOV1(pydantic.BaseModel):
    model_config: pydantic.ConfigDict = {
        "from_attributes": True
    }
    spot_id: int = pydantic.Field(alias="spotId")
    spot_name: str = pydantic.Field(alias="spotName")
    long: float = pydantic.Field(alias="long")
    lat: float = pydantic.Field(alias="lat")
    avg_usage_by_daily: dict[str, float] = pydantic.Field(
        alias="avgUsageByDaily")
    linked_zone_id: str = pydantic.Field(alias="linkedZoneId")
    linked_zone_name: str = pydantic.Field(alias="linkedZoneName")


# --- Spot Detail (Charger Level) ---
class ChargerHistorySnapshot(pydantic.BaseModel):
    time: str
    is_available: bool = pydantic.Field(alias="isAvailable")
    charging_status: typing.Optional[str] = pydantic.Field(
        alias="chargingStatus")


class SpotChargerDetailDTO(pydantic.BaseModel):
    charger_id: int = pydantic.Field(alias="chargerId")
    web_id: str = pydantic.Field(alias="webId")
    power_kw: float = pydantic.Field(alias="powerKw")
    charger_type: typing.Optional[str] = pydantic.Field(alias="chargerType")
    history: typing.List[ChargerHistorySnapshot]
