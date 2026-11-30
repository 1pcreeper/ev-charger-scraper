from pydantic import BaseModel, Field
from typing import Generic, TypeVar, Any

T = TypeVar("Data", bound=Any)


class APIBaseResponseDTO(BaseModel, Generic[T]):
    success: bool = Field(alias="success")
    message: str = Field(alias="message")
    data: T = Field(alias="data")

    model_config = {
        "from_attributes": True
    }


def success(data: Generic[T]) -> APIBaseResponseDTO[T]:
    return APIBaseResponseDTO(**{
        "success": True,
        "message": "",
        "data": data
    })


def error(message: str) -> APIBaseResponseDTO[None]:
    return APIBaseResponseDTO(**{
        "success": False,
        "message": message,
        "data": None
    })
