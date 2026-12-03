import typing


import pydantic
import models.bo.evboy
import models.dto.objects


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
    spot: models.dto.objects.SpotAvgUsageDTOV1 = pydantic.Field(alias="spot")


class SpotAvgUsagesGeoRangeResponseDTOV1(pydantic.BaseModel):
    model_config: pydantic.ConfigDict = {
        "from_attributes": True
    }
    search_long: float = pydantic.Field(alias="searchLong")
    search_lat: float = pydantic.Field(alias="searchLat")
    spots: typing.List[models.dto.objects.SpotAvgUsageDTOV1] = pydantic.Field(
        alias="spots")


class SpotAvgUsagesMultiGeoResponseDTOV1(pydantic.pydantic.BaseModel):
    model_config: pydantic.ConfigDict = {
        "from_attributes": True
    }
    spots: typing.typing.List[models.dto.objects.SpotAvgUsageWithZoneDTOV1] = pydantic.pydantic.Field(
        alias="spots")


class SpotChargerDetailResponseDTOV1(pydantic.pydantic.BaseModel):
    spot_id: int = pydantic.pydantic.Field(alias="spotId")
    chargers: typing.typing.List[models.dto.objects.SpotChargerDetailDTO]
