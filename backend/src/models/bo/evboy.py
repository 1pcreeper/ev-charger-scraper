from pydantic import BaseModel, Field
from models.modifiers import NaiveDateTime
from typing import List, Dict, Tuple
from datetime import datetime


class EVBoySpotBOS1(BaseModel):
    id: int = Field(alias="id")
    coordinates: Tuple[float, float] = Field(alias="coordinates")
    weight: float = Field(alias="weight")
    name: str = Field(alias="name")

    model_config = {
        "from_attributes": True
    }


class EVBoySearchBOS1(BaseModel):
    id: int = Field(alias="id")
    search_at: str = Field(alias="searchAt")
    spots: List[EVBoySpotBOS1] = Field(alias="spots")
    model_config = {
        "from_attributes": True
    }
