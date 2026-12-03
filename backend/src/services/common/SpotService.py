from injector import inject
from repositories.ev_boy_repositories import *
from models.dto import PowerSpotCreateRequestDTO, PowerSpotCreateResponseDTO
from typing import List
from datetime import datetime, timedelta
from services.data import EVBoySearchDataService
from models.entities import EvBoySearch, EvBoySearchSpotSnapshot
from services.data import EVBoyCollectDataService, EVBoyChargerFilteringOption
from models.bo.evboy import EVBoySpotBOS1, EVBoySearchBOS1
from models.modifiers import NaiveDateTime
from utils.formatter import get_response_datetime_str
from models.dto import SpotAvgUsageRequestDTOV1
from models.dto import SpotAvgUsageResponseDTOV1
from models.dto import SpotAvgUsageGeoRangeRequestDTOV1
from models.dto import SpotAvgUsagesGeoRangeResponseDTOV1
import os
import json
from models.dto.objects import (
    SpotAvgUsageWithZoneDTOV1,
    SpotChargerDetailDTO,
    ChargerHistorySnapshot,
    SpotAvgUsageDTOV1
)
from models.dto.requests import SpotAvgUsageHAZonesAsyncRequestDTOV1, SpotAvgUsageMultiGeoRequestDTOV1
from models.dto.responses import (
    SpotAvgUsagesMultiGeoResponseDTOV1,
    SpotChargerDetailResponseDTOV1
)
from enum import Enum
import datetime
from datetime import timedelta
from datetime import datetime, date
import types
import math
from utils.formatter import datetime_to_ymd_string, get_geom_str

class SpotService():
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
                 ev_boy_collect_data_service: EVBoyCollectDataService,
                 ev_boy_task_repository: EvBoyTaskRepository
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
        self._ev_boy_task_repository = ev_boy_task_repository

    async def find_avg_usage_in_ev_boy(self,request_dto:SpotAvgUsageRequestDTOV1) -> SpotAvgUsageResponseDTOV1:
        spot: SpotAvgUsageDTOV1 = await self._find_avg_usage(
            "ev-boy",request_dto.spot_id,request_dto.start_time,request_dto.end_time
        )
        return SpotAvgUsageResponseDTOV1(**{
            "spot": spot
        })

    async def find_avg_usage_in_ev_boy_by_geo_range(self,request_dto:SpotAvgUsageGeoRangeRequestDTOV1) -> SpotAvgUsagesGeoRangeResponseDTOV1:
        print("Begin find spots near by according to geo")
        geom = get_geom_str(request_dto.long,request_dto.lat)
        spots = await self._ev_boy_spot_repository.find_by_geom_range(geom,request_dto.radius_meters)
        spot_avgs = []
        for spot in spots:
            spot_avgs.append(await self._find_avg_usage("ev-boy",spot.id,request_dto.start_time,request_dto.end_time))
        
        return SpotAvgUsagesGeoRangeResponseDTOV1(**{
            "searchLong": request_dto.long,
            "searchLat": request_dto.lat,
            "spots": spot_avgs
        })

    async def _find_avg_usage(self,platform:str,spot_id:int,start_time:NaiveDateTime,end_time:NaiveDateTime) -> SpotAvgUsageDTOV1:
        if platform == "ev-boy":
            print("Begin find average usage of charger daily")
            spot  = await self._ev_boy_spot_repository.find_by_id(record_id=spot_id)
            chargers = await self._ev_boy_charger_repository.find_by_spot_id(spot_id=spot.id)
            charger_usages = {}
            for charger in chargers:
                charger_snaps = await self._ev_boy_search_charger_snapshot_repository.find_by_charger(charger_id=charger.id)
                date_usages = {}
                for snap in charger_snaps:
                    if snap.is_fake_available_status is True or snap.is_active is False:
                        continue
                    if snap.is_available is False:
                        key = datetime_to_ymd_string(snap.search.search_at)+":"+snap.charger_type+":"+ ("NA" if snap.charging_power_kw is None else str(round(float(str(snap.charging_power_kw))))+"kw")
                        date_usages.setdefault(key,0)
                        date_usages[key] = date_usages.get(key,0)+1
                charger_usages[charger.id]=date_usages
            print("Begin to calculate average usage of charger daily")
            date_i : datetime = start_time.date()
            date_usage_aggregated :dict = dict()
            while date_i <= end_time.date():
                for charger_id,charger_usage_count in charger_usages.items():
                    date_j = datetime_to_ymd_string(date_i)
                    for day_with_type,usage in charger_usage_count.items():
                        [day,ty,kw] = day_with_type.split(":")
                        if day == date_j:
                            date_usage_aggregated.setdefault(day_with_type,[])
                            new_date_avg_val:list = date_usage_aggregated.get(day_with_type)
                            new_date_avg_val.append(usage)
                            date_usage_aggregated[day_with_type]=new_date_avg_val
                date_i = date_i + timedelta(days=1)
    
            avg_usage_by_daily = dict()
    
            if len(date_usage_aggregated.values())!=0 :
                avg_usage_in_days = dict()
                for day,cha in date_usage_aggregated.items():
                    print(day,cha)
                    avg_usage_in_days[day] = round(sum(cha)/len(cha),2)
                avg_usage_by_daily=avg_usage_in_days

            [long,lat] = self._ev_boy_spot_repository.get_long_lat(spot=spot)
            return SpotAvgUsageDTOV1(
                **{
                    "spotId": spot.id,
                    "spotName": spot.name,
                    "long": long,
                    "lat": lat,
                    "avgUsageByDaily": avg_usage_by_daily
                }
            )
            
    async def create_geo_range_task(self, request_dto: SpotAvgUsageGeoRangeRequestDTOV1) -> str:
        from models.exceptions import BadRequestException
        active_task = await self._ev_boy_task_repository.find_active_task()
        if active_task:
            raise BadRequestException(f"A task is currently running (ID: {active_task.id}). Please cancel it first or wait.")
        import uuid
        from models.entities import EvBoyTask, SearchStatus
        task_id = str(uuid.uuid4())
        task = EvBoyTask(
            id=task_id,
            status=SearchStatus.PENDING,
            task_type="GEO_RANGE_USAGE",
            request_params={
                "long": request_dto.long,
                "lat": request_dto.lat,
                "radius_meters": request_dto.radius_meters,
                "start_time": request_dto.start_time.isoformat(),
                "end_time": request_dto.end_time.isoformat()
            }
        )
        self._ev_boy_task_repository.session.add(task)
        await self._ev_boy_task_repository.session.commit()
        return task_id

    async def execute_geo_range_task(self, task_id: str, request_dto: SpotAvgUsageGeoRangeRequestDTOV1):
        import models.entities
        from models.entities import SearchStatus
        import asyncio
        import repositories.base
        import sqlalchemy.ext.asyncio
        from config.env import BACKEND_SERVER_DATABASE_SQLALCHEMY_URL
        
        # When running in a background asyncio Task, we must spawn a new SQLAlchemy session 
        # because the HTTP request's scoped session has already been torn down!
        engine = sqlalchemy.ext.asyncio.create_async_engine(BACKEND_SERVER_DATABASE_SQLALCHEMY_URL)
        session_maker = sqlalchemy.ext.asyncio.async_sessionmaker(bind=engine, class_=sqlalchemy.ext.asyncio.AsyncSession, expire_on_commit=False)
        new_session = session_maker()
        try:
            task = await new_session.get(models.entities.EvBoyTask, task_id)
            if not task:
                return
            
            task.status = SearchStatus.PROCESSING
            await new_session.commit()

            try:
                # We need to temporarily set the thread_safe_session to our new session
                # for the duration of this background task since find_avg_usage accesses it via self._ev_boy_spot_repository.session
                repositories.base.SqlalchemySessionRepository.set_session(lambda: new_session)
                result_dto = await self.find_avg_usage_in_ev_boy_by_geo_range(request_dto)
                
                # Serialize the result DTO to dict for JSONB
                task.result_data = result_dto.model_dump(by_alias=True)
                task.status = SearchStatus.READY
                await new_session.commit()
            except Exception as e:
                print(f"Task {task_id} failed: {e}")
                task.status = SearchStatus.FAILED
                await new_session.commit()
        finally:
            await new_session.close()

    async def get_task_status(self, task_id: str) -> dict:
        task = await self._ev_boy_task_repository.find_by_id(task_id)
        if not task:
            return {"status": "NOT_FOUND"}
        
        return {
            "taskId": task.id,
            "status": task.status.value,
            "data": task.result_data if task.result_data else None
        }

    async def get_all_tasks(self) -> list:
        tasks = await self._ev_boy_task_repository.find_all_tasks()
        return [
            {
                "taskId": t.id,
                "status": t.status.value,
                "taskType": t.task_type,
                "createdAt": t.created_at.isoformat() if t.created_at else None
            }
            for t in tasks
        ]

    async def cancel_task(self, task_id: str):
        from models.entities import SearchStatus
        task = await self._ev_boy_task_repository.find_by_id(task_id)
        if task and task.status in [SearchStatus.PENDING, SearchStatus.PROCESSING]:
            task.status = SearchStatus.FAILED
            task.result_data = {"error": "Canceled by user"}
            await self._ev_boy_task_repository.session.commit()

    # --- HA Multi Zone Logic ---\
    async def find_ha_zones(self, request_dto: SpotAvgUsageMultiGeoRequestDTOV1) -> SpotAvgUsagesMultiGeoResponseDTOV1:
        zones_data = [{"lat": z.lat, "long": z.long, "zone_id": z.id, "zone_name": z.id} for z in request_dto.zones]
        spot_zone_mappings = await self._ev_boy_spot_repository.find_by_geom_range_multi(zones_data, request_dto.radius_meters)
        
        # Deduplicate spots
        unique_spots_map = {}
        for item in spot_zone_mappings:
            spot = item["spot"]
            if spot.id not in unique_spots_map:
                unique_spots_map[spot.id] = item

        spot_avgs = []
        for spot_id, item in unique_spots_map.items():
            spot = item["spot"]
            avg_usage_dto = await self._find_avg_usage("ev-boy", spot.id, request_dto.start_time, request_dto.end_time)
            spot_avgs.append(SpotAvgUsageWithZoneDTOV1(**{
                "spotId": spot.id,
                "spotName": spot.name,
                "long": avg_usage_dto.long,
                "lat": avg_usage_dto.lat,
                "avgUsageByDaily": avg_usage_dto.avg_usage_by_daily,
                "linkedZoneId": item["linked_zone_id"],
                "linkedZoneName": item["linked_zone_name"]
            }))
        return SpotAvgUsagesMultiGeoResponseDTOV1(spots=spot_avgs)

    async def create_ha_zones_task(self, request_dto: SpotAvgUsageHAZonesAsyncRequestDTOV1) -> str:
        from models.exceptions import BadRequestException
        active_task = await self._ev_boy_task_repository.find_active_task()
        if active_task:
            raise BadRequestException(f"A task is currently running (ID: {active_task.id}). Please cancel it first or wait.")
        import uuid
        from models.entities import EvBoyTask, SearchStatus
        task_id = str(uuid.uuid4())
        task = EvBoyTask(
            id=task_id,
            status=SearchStatus.PENDING,
            task_type="HA_ZONES_USAGE",
            request_params=request_dto.model_dump(mode="json", by_alias=True)
        )
        self._ev_boy_task_repository.session.add(task)
        await self._ev_boy_task_repository.session.commit()
        return task_id

    async def execute_ha_zones_task(self, task_id: str, request_dto: SpotAvgUsageHAZonesAsyncRequestDTOV1):
        import models.entities
        from models.entities import SearchStatus
        from constants.ha_zones import HA_ZONES
        import repositories.base
        import sqlalchemy.ext.asyncio
        from config.env import BACKEND_SERVER_DATABASE_SQLALCHEMY_URL
        
        engine = sqlalchemy.ext.asyncio.create_async_engine(BACKEND_SERVER_DATABASE_SQLALCHEMY_URL)
        session_maker = sqlalchemy.ext.asyncio.async_sessionmaker(bind=engine, class_=sqlalchemy.ext.asyncio.AsyncSession, expire_on_commit=False)
        new_session = session_maker()
        try:
            task = await new_session.get(models.entities.EvBoyTask, task_id)
            if not task: return
            
            task.status = SearchStatus.PROCESSING
            await new_session.commit()

            try:
                repositories.base.SqlalchemySessionRepository.set_session(lambda: new_session)
                zones_data = [{"lat": z["lat"], "long": z["long"], "zone_id": z["id"], "zone_name": z["name"]} for z in HA_ZONES]
                spot_zone_mappings = await self._ev_boy_spot_repository.find_by_geom_range_multi(zones_data, request_dto.radius_meters)
                
                # Deduplicate spots (a spot might be within range of two different HA zones)
                unique_spots_map = {}
                for item in spot_zone_mappings:
                    spot = item["spot"]
                    if spot.id not in unique_spots_map:
                        unique_spots_map[spot.id] = item

                spot_avgs = []
                for spot_id, item in unique_spots_map.items():
                    spot = item["spot"]
                    avg_usage_dto = await self._find_avg_usage("ev-boy", spot.id, request_dto.start_time, request_dto.end_time)
                    spot_avgs.append(SpotAvgUsageWithZoneDTOV1(**{
                        "spotId": spot.id,
                        "spotName": spot.name,
                        "long": avg_usage_dto.long,
                        "lat": avg_usage_dto.lat,
                        "avgUsageByDaily": avg_usage_dto.avg_usage_by_daily,
                        "linkedZoneId": item["linked_zone_id"],
                        "linkedZoneName": item["linked_zone_name"]
                    }))
                
                result_dto = SpotAvgUsagesMultiGeoResponseDTOV1(spots=spot_avgs)
                task.result_data = result_dto.model_dump(by_alias=True)
                task.status = SearchStatus.READY
                await new_session.commit()
            except Exception as e:
                print(f"HA Zones Task {task_id} failed: {e}")
                task.status = SearchStatus.FAILED
                await new_session.commit()
        finally:
            await new_session.close()

    # --- Spot Detail Drilldown Logic ---
    async def get_spot_charger_details(self, request_dto: SpotAvgUsageRequestDTOV1) -> SpotChargerDetailResponseDTOV1:
        spot = await self._ev_boy_spot_repository.find_by_id(request_dto.spot_id)
        chargers = await self._ev_boy_charger_repository.find_by_spot_id(spot.id)
        
        charger_dtos = []
        for c in chargers:
            snaps = await self._ev_boy_search_charger_snapshot_repository.find_by_charger(c.id)
            
            # Filter snaps by time bounds
            valid_snaps = [s for s in snaps if not s.is_fake_available_status and request_dto.start_time <= s.search.search_at <= request_dto.end_time]
            # Sort chronologically
            valid_snaps.sort(key=lambda s: s.search.search_at)
            
            history = []
            latest_kw = 0
            latest_type = "Unknown"
            
            for s in valid_snaps:
                history.append(ChargerHistorySnapshot(
                    time=s.search.search_at.isoformat(),
                    isAvailable=s.is_available,
                    chargingStatus=s.actual_charging_status
                ))
                if s.charging_power_kw: latest_kw = float(s.charging_power_kw)
                if s.charger_type: latest_type = s.charger_type
                
            charger_dtos.append(SpotChargerDetailDTO(
                chargerId=c.id,
                webId=c.web_id,
                powerKw=latest_kw,
                chargerType=latest_type,
                history=history
            ))
            
        return SpotChargerDetailResponseDTOV1(
            spotId=spot.id,
            chargers=charger_dtos
        )
