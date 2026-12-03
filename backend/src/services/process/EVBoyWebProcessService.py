import asyncio
from collections.abc import AsyncGenerator
from injector import inject
from fastapi.concurrency import run_in_threadpool
from services.data import EVBoySearchDataService
from models.exceptions import BrowserProcessingException, MappingDataException, ProcessingDataException
from services.scraper.EVBoyScraperService import EVBoyScraperService


class EVBoyWebProcessService():

    @inject
    def __init__(self,
                 ev_boy_scraper_service: EVBoyScraperService,
                 ev_boy_search_data_service: EVBoySearchDataService
                 ):
        self._ev_boy_scraper_service = ev_boy_scraper_service
        self._ev_boy_search_data_service = ev_boy_search_data_service
        self._lock = asyncio.Lock()

    def is_locked(self) -> bool:
        return self._lock.locked()

    async def trigger_scrap_once(self) -> AsyncGenerator[None]:
        if self.is_locked():
            raise BrowserProcessingException(
                "Scraping process is already running. Please wait until it completes.")
        await self._scrap_once_process()
        return

    async def _scrap_once_process(self) -> AsyncGenerator[None]:
        async with self._lock:
            driver = await run_in_threadpool(self._ev_boy_scraper_service.create_web_driver)
            charger_data = None
            try:
                charger_data = await run_in_threadpool(self._ev_boy_scraper_service.fetch_charger_data, driver)
            except Exception as e:
                print(f"Error occurred while fetching charger data: {e}")
                raise ProcessingDataException(
                    "Error During Saving Data to Database")
            finally:
                await run_in_threadpool(driver.quit)
            try:
                if charger_data is None:
                    raise ProcessingDataException(
                        "Failed to scrap from EV Boy")
                await self._ev_boy_search_data_service.create_search_data(
                                    charger_data
                                )
            except Exception as e:
                print("Error: No Data Scraped from EV Boy")
            return
