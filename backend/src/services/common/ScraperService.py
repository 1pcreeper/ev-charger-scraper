import asyncio

from injector import inject
from fastapi.concurrency import run_in_threadpool
from models.exceptions import BrowserProcessingException
from services.scraper.EVBoyScraperService import EVBoyScraperService
from services.process.EVBoyWebProcessService import EVBoyWebProcessService


class ScraperService():

    @inject
    def __init__(self,
                 ev_boy_web_process_service: EVBoyWebProcessService):
        self._ev_boy_web_process_service = ev_boy_web_process_service

    async def create_ev_boy_search_data_once(self) -> None:
        await self._ev_boy_web_process_service.trigger_scrap_once()
