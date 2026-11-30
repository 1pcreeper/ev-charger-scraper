from pydantic import BaseModel, EmailStr, Field
from datetime import datetime
from models.modifiers import NaiveDateTime
from typing import Dict, List
from models.bo.evboy import EVBoySpotBOS1, EVBoySearchBOS1
from models.dto.objects import SpotAvgUsageDTOV1


class PowerSpotCreateResponseDTO(BaseModel):
    model_config = {
        "from_attributes": True
    }
    timeline: List[EVBoySearchBOS1] = Field(alias="timeline")
    search_count: int = Field(alias="searchCount")

class SpotAvgUsageResponseDTOV1(BaseModel):
    model_config = {
        "from_attributes": True
    }
    spot: SpotAvgUsageDTOV1 = Field(alias="spot")

class SpotAvgUsagesGeoRangeResponseDTOV1(BaseModel):
    model_config = {
        "from_attributes": True
    }
    search_long: float = Field(alias="searchLong")
    search_lat: float =  Field(alias="searchLat")
    spots: List[SpotAvgUsageDTOV1] = Field(alias="spots")