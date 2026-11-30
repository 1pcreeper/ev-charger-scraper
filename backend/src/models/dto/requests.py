from pydantic import BaseModel, EmailStr, Field
from datetime import datetime
from models.modifiers import NaiveDateTime


class PowerSpotCreateRequestDTO(BaseModel):
    title: str = Field(alias="title")
    # Accepts ISO 8601 strings (e.g., "2026-07-17T15:30:00Z")
    start_time: NaiveDateTime = Field(alias="startTime")
    end_time: NaiveDateTime = Field(alias="endTime")
    interval_mins: int = Field(alias="intervalMins")
    threshold_mins: int = Field(alias="thresholdMins")
    auto_align: bool = Field(alias="autoAlign")

class SpotAvgUsageRequestDTOV1(BaseModel):
    spot_id: int = Field(alias="spotId")
    start_time: NaiveDateTime = Field(alias="startTime")
    end_time: NaiveDateTime = Field(alias="endTime")

class SpotAvgUsageGeoRangeRequestDTOV1(BaseModel):
    long: float = Field(alias="long")
    lat: float = Field(alias="lat")
    radius_meters: float = Field(alias="radiusMeters")
    start_time: NaiveDateTime = Field(alias="startTime")
    end_time: NaiveDateTime = Field(alias="endTime")