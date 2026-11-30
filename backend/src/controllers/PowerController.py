from fastapi import APIRouter
from fastapi_injector import Injected
from services.common import PowerService
from fastapi_utils.cbv import cbv
from models.dto import PowerSpotCreateRequestDTO
from models.dto.base import success, error
from models.dto.base import APIBaseResponseDTO
from models.dto.responses import PowerSpotCreateResponseDTO

power_router = APIRouter()


@cbv(power_router)
class PowerController:

    power_service: PowerService = Injected(
        PowerService)

    @power_router.post("/power/ev-boy/spot", response_model=APIBaseResponseDTO[PowerSpotCreateResponseDTO])
    async def calculate_power_usage_per_spot(self, request_dto: PowerSpotCreateRequestDTO) -> APIBaseResponseDTO[PowerSpotCreateResponseDTO]:
        return success(await self.power_service.calculate_power_usage_per_spot(request_dto=request_dto))
