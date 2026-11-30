from fastapi import APIRouter
from fastapi_injector import Injected
from fastapi_utils.cbv import cbv
from models.dto.base import APIBaseResponseDTO
from services.common import ScraperService
from models.dto.base import success, error

scraper_router = APIRouter()


@cbv(scraper_router)
class ScraperController:

    scraper_service: ScraperService = Injected(
        ScraperService)

    @scraper_router.post("/scraper/ev-boy/once", response_model=APIBaseResponseDTO[str])
    async def trigger_scrap_ev_boy_once(self) -> APIBaseResponseDTO[str]:
        await self.scraper_service.create_ev_boy_search_data_once()
        return success("Scrap Data from EVBoy Successfully")
