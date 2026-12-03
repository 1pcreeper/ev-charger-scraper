import typing
import pydantic
import models.bo.evboy
from .objects import SpotAvgUsageDTOV1, SpotAvgUsageWithZoneDTOV1, SpotChargerDetailDTO


class PowerSpotCreateResponseDTO(pydantic.BaseModel):
    model_config: pydantic.ConfigDict = {
        "from_attributes": True
    }
    timeline: typing.List[models.bo.evboy.EVBoySearchBOS1] = pydantic.Field(
        alias="timeline")
    search_count: int = pydantic.Field(alias="searchCount")


class SpotAvgUsageResponseDTOV1(pydantic.BaseModel):
    model_config: pydantic.ConfigDict = {
        "from_attributes": True
    }
    spot: SpotAvgUsageDTOV1 = pydantic.Field(alias="spot")

class SpotAvgUsagesGeoRangeResponseDTOV1(pydantic.BaseModel):
    model_config: pydantic.ConfigDict = {
        "from_attributes": True
    }
    search_long: float = pydantic.Field(alias="searchLong")
    search_lat: float = pydantic.Field(alias="searchLat")
    spots: typing.List[SpotAvgUsageDTOV1] = pydantic.Field(
        alias="spots")

class SpotAvgUsagesMultiGeoResponseDTOV1(pydantic.BaseModel):
    model_config: pydantic.ConfigDict = {
        "from_attributes": True
    }
    spots: typing.List[SpotAvgUsageWithZoneDTOV1] = pydantic.Field(
        alias="spots")

class SpotChargerDetailResponseDTOV1(pydantic.BaseModel):
    spot_id: int = pydantic.Field(alias="spotId")
    chargers: typing.List[SpotChargerDetailDTO]
