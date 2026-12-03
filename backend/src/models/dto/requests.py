import ast
import typing

import pydantic
import models.dto.objects
import models.modifiers
from typing import List


class PowerSpotCreateRequestDTO(pydantic.BaseModel):
    title: str = pydantic.Field(alias="title")
    # Accepts ISO 8601 strings (e.g., "2026-07-17T15:30:00Z")
    start_time: models.modifiers.NaiveDateTime = pydantic.Field(
        alias="startTime")
    end_time: models.modifiers.NaiveDateTime = pydantic.Field(alias="endTime")
    interval_mins: int = pydantic.Field(alias="intervalMins")
    threshold_mins: int = pydantic.Field(alias="thresholdMins")
    auto_align: bool = pydantic.Field(alias="autoAlign")


class SpotAvgUsageRequestDTOV1(pydantic.BaseModel):
    spot_id: int = pydantic.Field(alias="spotId")
    start_time: models.modifiers.NaiveDateTime = pydantic.Field(
        alias="startTime")
    end_time: models.modifiers.NaiveDateTime = pydantic.Field(alias="endTime")
    time_unit: typing.Literal["day", "hour"] = pydantic.Field(
        default="day", alias="timeUnit")


class SpotAvgUsageGeoRangeRequestDTOV1(pydantic.BaseModel):
    long: float = pydantic.Field(alias="long")
    lat: float = pydantic.Field(alias="lat")
    radius_meters: float = pydantic.Field(alias="radiusMeters")
    start_time: models.modifiers.NaiveDateTime = pydantic.Field(
        alias="startTime")
    end_time: models.modifiers.NaiveDateTime = pydantic.Field(alias="endTime")
    time_unit: typing.Literal["day", "hour"] = pydantic.Field(
        default="day", alias="timeUnit")


class SpotAvgUsageHAZonesAsyncRequestDTOV1(pydantic.BaseModel):
    radius_meters: float = pydantic.Field(alias="radiusMeters")
    start_time: models.modifiers.NaiveDateTime = pydantic.Field(
        alias="startTime")
    end_time: models.modifiers.NaiveDateTime = pydantic.Field(alias="endTime")
    time_unit: typing.Literal["day", "hour"] = pydantic.Field(
        default="day", alias="timeUnit")


class HAZoneRequest(pydantic.BaseModel):
    id: str
    lat: float
    long: float

class SpotAvgUsageMultiGeoRequestDTOV1(pydantic.BaseModel):
    zones: List["HAZoneRequest"] = pydantic.Field(
        alias="zones")
    radius_meters: float = pydantic.Field(alias="radiusMeters")
    start_time: models.modifiers.NaiveDateTime = pydantic.Field(
        alias="startTime")
    end_time: models.modifiers.NaiveDateTime = pydantic.Field(alias="endTime")
    time_unit: typing.Literal["day", "hour"] = pydantic.Field(
        default="day", alias="timeUnit")
