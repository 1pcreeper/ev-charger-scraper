from injector import Module, Binder, singleton
from fastapi_injector import request_scope
from services.scraper import EVBoyScraperService
from services.process import EVBoyWebProcessService
from services.data import EVBoySearchDataService
from services.common import ScraperService
from services.common import PowerService
from services.common import SpotService, TaskQueueService
from repositories.ev_boy_repositories import EvBoyAreaRepository, EvBoyServiceProviderRepository, EvBoySpotRepository, EvBoyChargerRepository, EvBoySearchRepository, EvBoySearchSpotSnapshotRepository, EvBoySearchChargerSnapshotRepository, EvBoyTaskRepository


class AppModule(Module):
    def configure(self, binder: Binder) -> None:
        binder.bind(EvBoyAreaRepository, scope=singleton)
        binder.bind(EvBoyServiceProviderRepository, scope=singleton)
        binder.bind(EvBoySpotRepository, scope=singleton)
        binder.bind(EvBoyChargerRepository, scope=singleton)
        binder.bind(EvBoySearchRepository, scope=singleton)
        binder.bind(EvBoySearchSpotSnapshotRepository, scope=singleton)
        binder.bind(EvBoySearchChargerSnapshotRepository, scope=singleton)
        binder.bind(EvBoyTaskRepository, scope=singleton)
        binder.bind(EVBoyScraperService, scope=singleton)
        binder.bind(EVBoyWebProcessService, scope=singleton)
        binder.bind(EVBoySearchDataService, scope=singleton)
        binder.bind(ScraperService, scope=singleton)
        binder.bind(PowerService, scope=singleton)
        binder.bind(SpotService, scope=singleton)
        binder.bind(TaskQueueService, scope=singleton)
