import pydantic
import typing


class ChargerTypeDailyUsageDTOV1(pydantic.BaseModel):
    avg_usage: float = pydantic.Field(alias="avgUsage")
    avg_in_use: float = pydantic.Field(alias="avgInUse")
    charging_kw: float = pydantic.Field(alias="chargingKw")


class DailyChargingUsageDTOV1(pydantic.BaseModel):
    avg_usage: float = pydantic.Field(alias="avgUsage")
    avg_in_use: float = pydantic.Field(alias="avgInUse")
    total_charging_kw: float = pydantic.Field(alias="totalChargingKw")
    charger_types: dict[str, ChargerTypeDailyUsageDTOV1] = pydantic.Field(
        alias="chargerTypes")


class SpotAvgUsageDTOV1(pydantic.BaseModel):
    model_config: pydantic.ConfigDict = {
        "from_attributes": True
    }
    spot_id: int = pydantic.Field(alias="spotId")
    spot_name: str = pydantic.Field(alias="spotName")
    long: float = pydantic.Field(alias="long")
    lat: float = pydantic.Field(alias="lat")
    avg_usage_by_daily: dict[str, DailyChargingUsageDTOV1] = pydantic.Field(
        alias="avgUsageByDaily")


class SpotAvgUsageWithZoneDTOV1(SpotAvgUsageDTOV1):
    linked_zone_id: str = pydantic.Field(alias="linkedZoneId")
    linked_zone_name: str = pydantic.Field(alias="linkedZoneName")


class ChargerHistorySnapshot(pydantic.BaseModel):
    time: str
    is_available: bool = pydantic.Field(alias="isAvailable")
    charging_status: typing.Optional[str] = pydantic.Field(
        alias="chargingStatus")
    charging_kw: typing.Optional[float] = pydantic.Field(
        alias="chargingKw")


class SpotChargerDetailDTO(pydantic.BaseModel):
    charger_id: int = pydantic.Field(alias="chargerId")
    web_id: str = pydantic.Field(alias="webId")
    power_kw: float = pydantic.Field(alias="powerKw")
    charger_type: typing.Optional[str] = pydantic.Field(alias="chargerType")
    history: typing.List[ChargerHistorySnapshot]
