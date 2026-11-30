import asyncio
import uuid
from injector import inject
from fastapi.concurrency import run_in_threadpool
from models.exceptions import BrowserProcessingException, BadRequestException
from services.scraper.EVBoyScraperService import EVBoyScraperService
from repositories.ev_boy_repositories import *
from models.entities import *
from models.exceptions import MappingDataException
from geoalchemy2 import Geometry
from datetime import datetime, timedelta
import math


class EVBoySearchDataService():

    @inject
    def __init__(self,
                 ev_boy_area_repository: EvBoyAreaRepository,
                 ev_boy_service_provider_repository: EvBoyServiceProviderRepository,
                 ev_boy_spot_repository: EvBoySpotRepository,
                 ev_boy_charger_repository: EvBoyChargerRepository,
                 ev_boy_search_repository: EvBoySearchRepository,
                 ev_boy_search_shot_snapshot_repository: EvBoySearchSpotSnapshotRepository,
                 ev_boy_search_charger_snapshot_repository: EvBoySearchChargerSnapshotRepository
                 ):
        self._ev_boy_area_repository = ev_boy_area_repository
        self._ev_boy_service_provider_repository = ev_boy_service_provider_repository
        self._ev_boy_spot_repository = ev_boy_spot_repository
        self._ev_boy_charger_repository = ev_boy_charger_repository
        self._ev_boy_search_repository = ev_boy_search_repository
        self._ev_boy_search_shot_snapshot_repository = ev_boy_search_shot_snapshot_repository
        self._ev_boy_search_charger_snapshot_repository = ev_boy_search_charger_snapshot_repository

    async def aggregate_searches(self, interval: int, threshold: int, start_time: datetime, end_time: datetime, auto_align: bool) -> List[EvBoySearch]:
        if interval <= 0 or threshold < 0:
            raise BadRequestException("Bad interval or threshold")
        interval_half: int = math.floor(interval / 2)
        if threshold != 0:
            if threshold > interval_half:
                raise BadRequestException(
                    "threshold cannot exceed over the half of interval")

        interval_mins: timedelta = timedelta(minutes=float(interval))
        threshold_mins: timedelta = timedelta(minutes=threshold)
        time_mid_ptr: datetime = start_time

        times: List[EvBoySearch] = []
        while time_mid_ptr <= end_time:
            time_left_ptr: datetime = time_mid_ptr - threshold_mins
            time_right_ptr: datetime = time_mid_ptr + threshold_mins

            if time_left_ptr < start_time:
                time_left_ptr = start_time
            if time_right_ptr > end_time:
                time_right_ptr = end_time

            nearst_left_search: Optional[EvBoySearch] = await self._ev_boy_search_repository.find_by_search_at_range_last(
                time_left_ptr, time_mid_ptr)
            nearst_right_search: Optional[EvBoySearch] = await self._ev_boy_search_repository.find_by_search_at_range_first(
                time_mid_ptr, time_right_ptr)

            nearst_left_search_diff = None
            nearst_right_search_diff = None
            if nearst_left_search is not None:
                nearst_left_search_diff = time_mid_ptr - nearst_left_search.search_at
            if nearst_right_search is not None:
                nearst_right_search_diff = nearst_right_search.search_at - time_mid_ptr

            if nearst_left_search_diff is None and nearst_right_search_diff is None:
                time_mid_ptr = self._increment_time_mid_ptr_by_auto_align(
                    auto_align=False,
                    time_mid_ptr=time_mid_ptr,
                    time=None,
                    interval_mins=interval_mins
                )
                continue
            if nearst_left_search_diff is None:
                times.append(nearst_right_search)
                time_mid_ptr = self._increment_time_mid_ptr_by_auto_align(
                    auto_align=auto_align,
                    time_mid_ptr=time_mid_ptr,
                    time=nearst_right_search,
                    interval_mins=interval_mins
                )
                continue
            if nearst_right_search_diff is None:
                times.append(nearst_left_search)
                time_mid_ptr = self._increment_time_mid_ptr_by_auto_align(
                    auto_align=auto_align,
                    time_mid_ptr=time_mid_ptr,
                    time=nearst_left_search,
                    interval_mins=interval_mins
                )
                continue

            if nearst_left_search_diff <= nearst_right_search_diff:
                times.append(nearst_left_search)
                time_mid_ptr = self._increment_time_mid_ptr_by_auto_align(
                    auto_align=auto_align,
                    time_mid_ptr=time_mid_ptr,
                    time=nearst_left_search,
                    interval_mins=interval_mins
                )
            else:
                times.append(nearst_right_search)
                time_mid_ptr = self._increment_time_mid_ptr_by_auto_align(
                    auto_align=auto_align,
                    time_mid_ptr=time_mid_ptr,
                    time=nearst_right_search,
                    interval_mins=interval_mins
                )
        return times

    def _increment_time_mid_ptr_by_auto_align(self, auto_align: bool, time_mid_ptr: datetime, time: EvBoySearch | None, interval_mins: timedelta) -> datetime:
        if auto_align:
            return time.search_at + interval_mins
        return time_mid_ptr + interval_mins

    async def create_search_data(self, charger_data: any) -> None:
        created_search = await self._create_processing_search()
        await self._ev_boy_search_repository.begin()
        try:
            for charger_spot in charger_data:
                await self._perform_saving_search(charger_spot, created_search)
            await self._ev_boy_search_repository.commit()
            await self._finish_search(created_search, SearchStatus.READY)
        except Exception as e:
            print(e)
            await self._ev_boy_search_repository.rollback()
            await self._finish_search(created_search, SearchStatus.FAILED)
            raise MappingDataException("Error")

    async def _create_processing_search(self) -> EvBoySearch:
        await self._ev_boy_search_repository.begin()
        new_search = EvBoySearch(status=SearchStatus.PROCESSING)
        created_search = await self._ev_boy_search_repository.save(new_search)
        await self._ev_boy_search_repository.commit()
        return created_search

    async def _finish_search(self, search: EvBoySearch, status: SearchStatus) -> EvBoySearch:
        await self._ev_boy_search_repository.begin()
        search.status = status
        finished_search = await self._ev_boy_search_repository.save(search)
        await self._ev_boy_search_repository.commit()
        return finished_search

    async def _perform_saving_search(self, charger_spot: any, search: EvBoySearch):
        service_provider_name = charger_spot.get(
            "ServiceProvider", "UNKNOWN")
        existing_service_provider = await self._ev_boy_service_provider_repository.find_by_key(
            service_provider_name)
        if existing_service_provider is None:
            new_service_provider = EvBoyServiceProvider()
            new_service_provider.name = service_provider_name
            new_service_provider.key = service_provider_name
            existing_service_provider = await self._ev_boy_service_provider_repository.save(
                new_service_provider)
        await self._ev_boy_service_provider_repository.merge(
            existing_service_provider)

        spot_name = charger_spot.get("ChargerName")
        spot_long = charger_spot.get("Longitude")
        spot_lat = charger_spot.get("Latitude")
        spot_geom = f"POINT({spot_long} {spot_lat})"
        existing_spot = await self._ev_boy_spot_repository.find_by_geom_and_name(
            spot_geom, spot_name)
        if existing_spot is None:
            new_spot = EvBoySpot()
            new_spot.name = spot_name
            new_spot.geom = spot_geom
            new_spot.parking_instructions = charger_spot.get(
                "ParkingInstructions", "")
            new_spot.address = charger_spot.get("ChargerAddress", "")
            new_spot.charger_address_with_parking_instructions = charger_spot.get(
                "ChargerAddressWithParkingInsturctions", "")
            new_spot.service_provider_id = existing_service_provider.id
            existing_spot = await self._ev_boy_spot_repository.save(new_spot)
        await self._ev_boy_spot_repository.merge(existing_spot)

        chargers = charger_spot.get("Chargers", [])
        new_charger_snapshots: List[EvBoySearchChargerSnapshot] = []
        if chargers is not None:
            for charger in chargers:
                charger_id = charger.get("ChargerID")
                parking_lot = charger.get("ParkingLot")
                web_id: str = f"UNTRACE"
                if charger_id is not None:
                    web_id = charger_id
                elif parking_lot is not None:
                    web_id = parking_lot
                existing_charger = await self._ev_boy_charger_repository.find_by_web_id(
                    web_id=web_id)
                if existing_charger is None:
                    new_charger = EvBoyCharger()
                    new_charger.web_id = web_id
                    new_charger.spot_id = existing_spot.id
                    existing_charger = await self._ev_boy_charger_repository.save(
                        new_charger)
                await self._ev_boy_charger_repository.merge(existing_charger)

                new_charger_snapshot = EvBoySearchChargerSnapshot()
                new_charger_snapshot.charger_id = existing_charger.id
                new_charger_snapshot.search_id = search.id
                new_charger_snapshot.charger_type = charger.get(
                    "ChargerType", "")
                new_charger_snapshot.actual_charging_status = charger.get(
                    "ActualChargingStatus", "")
                new_charger_snapshot.charging_fee = charger.get(
                    "ChargingFee", 0)
                new_charger_snapshot.charging_fee_unit = charger.get(
                    "ChargingFeeUnit", "")
                new_charger_snapshot.charging_power_kw = charger.get(
                    "ChargingPowerkW", 0)
                new_charger_snapshot.is_fake_available_status = charger.get(
                    "IsFakeAvailableStatus", False)
                new_charger_snapshot.parking_lot = charger.get(
                    "ParkingLot", "")
                new_charger_snapshot.is_available = charger.get("IsAvailable")
                new_charger_snapshots.append(new_charger_snapshot)
            await self._ev_boy_search_charger_snapshot_repository.save_all(
                new_charger_snapshots)

        new_spot_snapshot = EvBoySearchSpotSnapshot()
        new_spot_snapshot.search_id = search.id
        new_spot_snapshot.spot_id = existing_spot.id

        new_spot_snapshot.is_free_parking_when_charging = charger_spot.get(
            "IsFreeParkingWhenCharging")
        new_spot_snapshot.is_free_charge_exist = charger_spot.get(
            "IsFreeChargeExist")
        new_spot_snapshot.is_paid_charge_exist = charger_spot.get(
            "IsPaidChargeExist")
        new_spot_snapshot.paid_fee_description = charger_spot.get(
            "PaidFeeDescription")
        new_spot_snapshot.free_or_paid_description = charger_spot.get(
            "FreeOrPaidDescription")
        new_spot_snapshot.latitude_map_display = charger_spot.get(
            "Latitude_MapDisplay")
        new_spot_snapshot.longitude_map_display = charger_spot.get(
            "Longitude_MapDisplay")
        new_spot_snapshot.station_plug_types = [].extend(charger_spot.get(
            "StationPlugTypes", []))
        created_spot_snapshot = await self._ev_boy_search_shot_snapshot_repository.save(
            new_spot_snapshot)
