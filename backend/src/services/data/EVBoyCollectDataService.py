from injector import inject
from repositories.ev_boy_repositories import *
from models.dto import PowerSpotCreateRequestDTO
import datetime
from typing import List
from datetime import datetime, timedelta
from services.data import EVBoySearchDataService
from models.entities import EvBoySearch, EvBoySearchSpotSnapshot
from enum import Enum
from constants.fee_unit_factors import fee_unit_factors
from constants.charging_factors import charging_factors


class EVBoyChargerFilteringOption(Enum):
    ALL = "ALL"
    AVAILABLE = "AVAILABLE"
    UNAVAILABLE = "UNAVAILABLE"


class EVBoyCollectDataService():
    @inject
    def __init__(self,
                 ev_boy_area_repository: EvBoyAreaRepository,
                 ev_boy_service_provider_repository: EvBoyServiceProviderRepository,
                 ev_boy_spot_repository: EvBoySpotRepository,
                 ev_boy_charger_repository: EvBoyChargerRepository,
                 ev_boy_search_repository: EvBoySearchRepository,
                 ev_boy_search_shot_snapshot_repository: EvBoySearchSpotSnapshotRepository,
                 ev_boy_search_charger_snapshot_repository: EvBoySearchChargerSnapshotRepository):
        self._ev_boy_area_repository = ev_boy_area_repository
        self._ev_boy_service_provider_repository = ev_boy_service_provider_repository
        self._ev_boy_spot_repository = ev_boy_spot_repository
        self._ev_boy_charger_repository = ev_boy_charger_repository
        self._ev_boy_search_repository = ev_boy_search_repository
        self._ev_boy_search_shot_snapshot_repository = ev_boy_search_shot_snapshot_repository
        self._ev_boy_search_charger_snapshot_repository = ev_boy_search_charger_snapshot_repository

    async def collect_spot_chargers_by_kw(self, spot_snap: EvBoySearchSpotSnapshot, filter_option: EVBoyChargerFilteringOption) -> dict[float, List[dict]]:
        chargers_by_kwh: dict[float, List[EvBoySearchChargerSnapshot]] = dict()
        chargers = await self._ev_boy_charger_repository.find_by_spot_id(spot_snap.spot_id)
        for charger in chargers:
            charger_snap = await self._ev_boy_search_charger_snapshot_repository.find_by_search_and_charger(
                search_id=spot_snap.search_id,
                charger_id=charger.id
            )
            if charger_snap is not None:
                if charger_snap.is_active:
                    need_append: bool = False
                    match filter_option:
                        case EVBoyChargerFilteringOption.AVAILABLE:
                            if charger_snap.is_available:
                                need_append = True
                        case EVBoyChargerFilteringOption.UNAVAILABLE:
                            if charger_snap.is_available == False:
                                need_append = True
                        case EVBoyChargerFilteringOption.ALL:
                            need_append = True
                    if need_append:
                        unit: str = charger_snap.charging_fee_unit
                        kwh_unit_factor = 60
                        for factor_key, factor_val in fee_unit_factors.items():
                            if unit == factor_key:
                                kwh_unit_factor = factor_val
                                break

                        charging_status = charger_snap.actual_charging_status
                        charging_factor: bool = False
                        if charging_status is None:
                            charging_factor = not charger_snap.is_available
                        elif charging_status == "":
                            charging_factor = not charger_snap.is_available
                        else:
                            if charging_status in charging_factors:
                                charging_factor = True
                        chargers_by_kwh_key = charger_snap.charging_power_kw
                        chargers_by_kwh_val = chargers_by_kwh.get(
                            chargers_by_kwh_key, [])
                        chargers_by_kwh_val.append(dict(
                            {
                                "charger_snap": charger_snap,
                                "kwh_unit_factor": kwh_unit_factor,
                                "charging_factor": charging_factor
                            }
                        ))
                        chargers_by_kwh.update(
                            {chargers_by_kwh_key: chargers_by_kwh_val})
        return chargers_by_kwh
