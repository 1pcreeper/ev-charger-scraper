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