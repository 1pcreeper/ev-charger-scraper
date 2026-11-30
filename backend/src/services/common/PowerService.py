from injector import inject
from repositories.ev_boy_repositories import *
from models.dto import PowerSpotCreateRequestDTO, PowerSpotCreateResponseDTO
import datetime
from typing import List
from datetime import datetime, timedelta
from services.data import EVBoySearchDataService
from models.entities import EvBoySearch, EvBoySearchSpotSnapshot
from services.data import EVBoyCollectDataService, EVBoyChargerFilteringOption
from models.bo.evboy import EVBoySpotBOS1, EVBoySearchBOS1
from models.modifiers import NaiveDateTime
from utils.formatter import get_response_datetime_str
from enum import Enum


class EVBoyCalculatePowerOption(Enum):
    USAGE_PER_SPOT = "USAGE_PER_SPOT"
    FEE_PER_SPOT = "FEE_PER_SPOT"


class PowerService():
    @inject
    def __init__(self,
                 ev_boy_area_repository: EvBoyAreaRepository,
                 ev_boy_service_provider_repository: EvBoyServiceProviderRepository,
                 ev_boy_spot_repository: EvBoySpotRepository,
                 ev_boy_charger_repository: EvBoyChargerRepository,
                 ev_boy_search_repository: EvBoySearchRepository,
                 ev_boy_search_shot_snapshot_repository: EvBoySearchSpotSnapshotRepository,
                 ev_boy_search_charger_snapshot_repository: EvBoySearchChargerSnapshotRepository,
                 ev_boy_search_data_service: EVBoySearchDataService,
                 ev_boy_collect_data_service: EVBoyCollectDataService
                 ):
        self._ev_boy_area_repository = ev_boy_area_repository
        self._ev_boy_service_provider_repository = ev_boy_service_provider_repository
        self._ev_boy_spot_repository = ev_boy_spot_repository
        self._ev_boy_charger_repository = ev_boy_charger_repository
        self._ev_boy_search_repository = ev_boy_search_repository
        self._ev_boy_search_spot_snapshot_repository = ev_boy_search_shot_snapshot_repository
        self._ev_boy_search_charger_snapshot_repository = ev_boy_search_charger_snapshot_repository
        self._ev_boy_search_data_service = ev_boy_search_data_service
        self._ev_boy_collect_data_service = ev_boy_collect_data_service

    async def calculate_power_usage_per_spot(self, request_dto: PowerSpotCreateRequestDTO) -> PowerSpotCreateResponseDTO:
        return await self._calculate_weight_per_spot(request_dto=request_dto, option=EVBoyCalculatePowerOption.USAGE_PER_SPOT)

    async def _calculate_weight_per_spot(self, request_dto: PowerSpotCreateRequestDTO, option: EVBoyCalculatePowerOption) -> PowerSpotCreateResponseDTO:
        searches: List[EvBoySearch] = await self._ev_boy_search_data_service.aggregate_searches(
            interval=request_dto.interval_mins,
            threshold=request_dto.threshold_mins,
            start_time=request_dto.start_time,
            end_time=request_dto.end_time,
            auto_align=request_dto.auto_align
        )
        calculated_searches: List[EVBoySearchBOS1] = []
        for search in searches:
            if search is None:
                continue
            searching_page = 0
            per_page = 500
            spot_snaps: List[EvBoySearchSpotSnapshot] = await self._ev_boy_search_spot_snapshot_repository.find_by_search_id(
                search_id=search.id,
                page=searching_page,
                per_page=per_page
            )
            power_usage_per_spots: List[EVBoySpotBOS1] = []
            while len(spot_snaps) > 0:
                new_power_usage_per_spots = await self._grab_spots_weight_by_spot_snap_ids(spot_snaps, request_dto.interval_mins, option)
                power_usage_per_spots.extend(new_power_usage_per_spots)
                searching_page = searching_page + 1
                spot_snaps: List[EvBoySearchSpotSnapshot] = await self._ev_boy_search_spot_snapshot_repository.find_by_search_id(
                    search_id=search.id,
                    page=searching_page,
                    per_page=per_page
                )
            calculated_search: EVBoySearchBOS1 = EVBoySearchBOS1(**{
                "id": search.id,
                "searchAt": get_response_datetime_str(search.search_at),
                "spots": power_usage_per_spots
            })
            calculated_searches.append(calculated_search)

        response_dto = PowerSpotCreateResponseDTO(**{
            "timeline": calculated_searches,
            "searchCount": len(calculated_searches)
        })
        return response_dto

    async def _grab_spots_weight_by_spot_snap_ids(self, spot_snaps: List[EvBoySearchSpotSnapshot], interval_mins: int, option: EVBoyCalculatePowerOption) -> List[EVBoySpotBOS1]:
        spots: List[EVBoySpotBOS1] = []
        for spot_snap in spot_snaps:
            charger_bos_by_kw = await self._ev_boy_collect_data_service.collect_spot_chargers_by_kw(spot_snap=spot_snap, filter_option=EVBoyChargerFilteringOption.UNAVAILABLE)
            coordinates = self._ev_boy_spot_repository.get_long_lat(
                spot_snap.spot)
            weight = 0
            for kw, charger_bos in charger_bos_by_kw.items():
                for charger_bo in charger_bos:
                    match option:
                        case EVBoyCalculatePowerOption.USAGE_PER_SPOT:
                            weight += self._calculate_charger_power_usage(
                                charger_bo, interval_mins, False)
                        case EVBoyCalculatePowerOption.FEE_PER_SPOT:
                            weight += self._calculate_charger_power_usage(
                                charger_bo, interval_mins, True)
            if weight <= 0:
                continue
            new_spot_bo = EVBoySpotBOS1(**{
                "id": spot_snap.spot.id,
                "name": spot_snap.spot.name,
                "coordinates": coordinates,
                "weight": weight
            })
            spots.append(new_spot_bo)
        return spots

    def _calculate_charger_power_usage(self, charger_bo: dict, interval_mins: int, includes_fee: bool) -> float:
        kwh_unit_factor = charger_bo.get("kwh_unit_factor")
        charging_factor = 0 if charger_bo.get("charging_factor") else 1
        includes_fee_factor = charger_bo.get(
            "charger_snap").charging_fee if includes_fee else 1
        charger_snap = charger_bo.get("charger_snap")
        return float(charger_snap.charging_power_kw or 0) * (interval_mins / kwh_unit_factor) * charging_factor * float(includes_fee_factor)
