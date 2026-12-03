from injector import inject
from repositories.ev_boy_repositories import *
from typing import List
from services.data import EVBoySearchDataService
from services.data import EVBoyCollectDataService, EVBoyChargerFilteringOption
from models.modifiers import NaiveDateTime
from models.dto import SpotAvgUsageRequestDTOV1
from models.dto import SpotAvgUsageResponseDTOV1
from models.dto import SpotAvgUsageGeoRangeRequestDTOV1
from models.dto import SpotAvgUsagesGeoRangeResponseDTOV1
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
from utils.formatter import get_geom_str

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
            "ev-boy",request_dto.spot_id,request_dto.start_time,request_dto.end_time,
            request_dto.time_unit
        )
        return SpotAvgUsageResponseDTOV1(**{
            "spot": spot
        })

    async def find_avg_usage_in_ev_boy_by_geo_range(self,request_dto:SpotAvgUsageGeoRangeRequestDTOV1) -> SpotAvgUsagesGeoRangeResponseDTOV1:
        geom = get_geom_str(request_dto.long,request_dto.lat)
        spots = await self._ev_boy_spot_repository.find_by_geom_range(
            geom, request_dto.radius_meters)
        spot_avgs = await self._find_avg_usages(
            spots, request_dto.start_time, request_dto.end_time,
            request_dto.time_unit)

        return SpotAvgUsagesGeoRangeResponseDTOV1(**{
            "searchLong": request_dto.long,
            "searchLat": request_dto.lat,
            "spots": spot_avgs
        })

    async def _find_avg_usage(self,platform:str,spot_id:int,start_time:NaiveDateTime,end_time:NaiveDateTime,time_unit:str="day") -> SpotAvgUsageDTOV1:
        if platform == "ev-boy":
            spot = await self._ev_boy_spot_repository.find_by_id(record_id=spot_id)
            spot_avgs = await self._find_avg_usages([spot], start_time, end_time, time_unit)
            return spot_avgs[0]

    async def _find_avg_usages(self, spots, start_time: NaiveDateTime,
                               end_time: NaiveDateTime, time_unit: str = "day") -> List[SpotAvgUsageDTOV1]:
        usage_rows = await self._ev_boy_search_charger_snapshot_repository.get_usage_by_spot_ids(
            [spot.id for spot in spots], start_time, end_time, time_unit)
        usage_by_spot = {spot.id: {} for spot in spots}
        for row in usage_rows:
            usage_by_spot[row.spot_id].setdefault(row.period, []).append(row)

        spot_avgs = []
        for spot in spots:
            period_usages = {}
            for period, rows in usage_by_spot[spot.id].items():
                charger_types = {}
                for row in rows:
                    power_kw = float(row.power_kw) if row.power_kw is not None else None
                    type_label = f"{power_kw:g}kW {row.charger_type}" \
                        if power_kw and power_kw > 0 else row.charger_type
                    charger_types[type_label] = {
                        "avgUsage": round(
                            row.unavailable_count / row.total_count, 4),
                        "avgInUse": round(
                            row.unavailable_count / row.search_count, 4),
                        "chargingKw": round(
                            float(row.charging_power_sum or 0) /
                            row.search_count, 2)
                    }
                period_usages[period] = {
                    "avgUsage": round(
                        sum(row.unavailable_count for row in rows) /
                        sum(row.total_count for row in rows), 4),
                    "avgInUse": round(sum(
                        usage["avgInUse"] for usage in charger_types.values()
                    ), 4),
                    "totalChargingKw": round(sum(
                        usage["chargingKw"] for usage in charger_types.values()
                    ), 2),
                    "chargerTypes": charger_types
                }

            long, lat = self._ev_boy_spot_repository.get_long_lat(spot=spot)
            spot_avgs.append(SpotAvgUsageDTOV1(**{
                "spotId": spot.id,
                "spotName": spot.name,
                "long": long,
                "lat": lat,
                "avgUsageByDaily": period_usages
            }))
        return spot_avgs
            
    async def create_geo_range_task(self, request_dto: SpotAvgUsageGeoRangeRequestDTOV1) -> str:
        import uuid
        from models.entities import EvBoyTask, SearchStatus
        task_id = str(uuid.uuid4())
        task = EvBoyTask(
            id=task_id,
            status=SearchStatus.PENDING,
            task_type="GEO_RANGE_USAGE",
            request_params=request_dto.model_dump(mode="json", by_alias=True)
        )
        self._ev_boy_task_repository.session.add(task)
        await self._ev_boy_task_repository.session.commit()
        return task_id

    async def execute_queued_task(self, task_id: str):
        from models.entities import SearchStatus
        import repositories.base

        try:
            task = await self._ev_boy_task_repository.find_by_id(task_id)
            if not task or task.status != SearchStatus.PENDING:
                return

            try:
                if task.task_type == "GEO_RANGE_USAGE":
                    request_dto = SpotAvgUsageGeoRangeRequestDTOV1.model_validate(
                        task.request_params)
                    await self.execute_geo_range_task(task_id, request_dto)
                elif task.task_type == "HA_ZONES_USAGE":
                    request_dto = SpotAvgUsageHAZonesAsyncRequestDTOV1.model_validate(
                        task.request_params)
                    await self.execute_ha_zones_task(task_id, request_dto)
                else:
                    raise ValueError(f"Unknown task type: {task.task_type}")
            except Exception as e:
                task.status = SearchStatus.FAILED
                task.result_data = {"error": str(e)}
                await self._ev_boy_task_repository.session.commit()
        finally:
            await repositories.base.SqlalchemySessionRepository.session.remove()

    async def recover_unfinished_tasks(self):
        from models.entities import SearchStatus
        import repositories.base

        try:
            tasks = await self._ev_boy_task_repository.find_unfinished_tasks()
            for task in tasks:
                if task.status == SearchStatus.PROCESSING:
                    task.status = SearchStatus.PENDING
            await self._ev_boy_task_repository.session.commit()
            return tasks
        finally:
            await repositories.base.SqlalchemySessionRepository.session.remove()

    async def fail_task(self, task_id: str, message: str):
        from models.entities import SearchStatus
        task = await self._ev_boy_task_repository.find_by_id(task_id)
        if task:
            task.status = SearchStatus.FAILED
            task.result_data = {"error": message}
            await self._ev_boy_task_repository.session.commit()

    async def execute_geo_range_task(self, task_id: str, request_dto: SpotAvgUsageGeoRangeRequestDTOV1):
        from models.entities import SearchStatus

        task = await self._ev_boy_task_repository.find_by_id(task_id)
        if not task or task.status != SearchStatus.PENDING:
            return

        task.status = SearchStatus.PROCESSING
        await self._ev_boy_task_repository.session.commit()

        try:
            result_dto = await self.find_avg_usage_in_ev_boy_by_geo_range(request_dto)
            task.result_data = result_dto.model_dump(by_alias=True)
            task.status = SearchStatus.READY
            await self._ev_boy_task_repository.session.commit()
        except Exception as e:
            task.status = SearchStatus.FAILED
            task.result_data = {"error": str(e)}
            await self._ev_boy_task_repository.session.commit()

    async def get_active_task(self) -> dict:
        task = await self._ev_boy_task_repository.find_active_task()
        if not task:
            return {"taskId": None, "status": None}
        return {
            "taskId": task.id,
            "status": task.status.value,
            "taskType": task.task_type
        }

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

    # --- HA Multi Zone Logic ---
    async def find_ha_zones(self, request_dto: SpotAvgUsageMultiGeoRequestDTOV1) -> SpotAvgUsagesMultiGeoResponseDTOV1:
        zones_data = [{
            "lat": zone.lat,
            "long": zone.long,
            "zone_id": zone.id,
            "zone_name": zone.id
        } for zone in request_dto.zones]
        return await self._find_ha_zone_usages(
            zones_data, request_dto.radius_meters,
            request_dto.start_time, request_dto.end_time, request_dto.time_unit)

    async def _find_ha_zone_usages(
            self, zones_data, radius_meters: float, start_time: NaiveDateTime,
            end_time: NaiveDateTime, time_unit: str = "day") -> SpotAvgUsagesMultiGeoResponseDTOV1:
        spot_zone_mappings = await self._ev_boy_spot_repository.find_by_geom_range_multi(
            zones_data, radius_meters)
        unique_spots_map = {}
        for item in spot_zone_mappings:
            spot = item["spot"]
            if spot.id not in unique_spots_map:
                unique_spots_map[spot.id] = item

        avg_usage_dtos = await self._find_avg_usages(
            [item["spot"] for item in unique_spots_map.values()],
            start_time, end_time, time_unit)
        avg_usage_by_spot = {dto.spot_id: dto for dto in avg_usage_dtos}
        spot_avgs = []
        for spot_id, item in unique_spots_map.items():
            spot = item["spot"]
            avg_usage_dto = avg_usage_by_spot[spot_id]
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
        from models.entities import SearchStatus
        from constants.ha_zones import HA_ZONES

        task = await self._ev_boy_task_repository.find_by_id(task_id)
        if not task or task.status != SearchStatus.PENDING:
            return

        task.status = SearchStatus.PROCESSING
        await self._ev_boy_task_repository.session.commit()

        try:
            zones_data = [{
                "lat": zone["lat"],
                "long": zone["long"],
                "zone_id": zone["id"],
                "zone_name": zone["name"]
            } for zone in HA_ZONES]
            result_dto = await self._find_ha_zone_usages(
                zones_data, request_dto.radius_meters,
                request_dto.start_time, request_dto.end_time, request_dto.time_unit)
            task.result_data = result_dto.model_dump(by_alias=True)
            task.status = SearchStatus.READY
            await self._ev_boy_task_repository.session.commit()
        except Exception as e:
            task.status = SearchStatus.FAILED
            task.result_data = {"error": str(e)}
            await self._ev_boy_task_repository.session.commit()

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
            latest_power_snapshot = max(
                (s for s in snaps if s.charging_power_kw),
                key=lambda s: s.search.search_at, default=None)
            latest_type_snapshot = max(
                (s for s in snaps if s.charger_type),
                key=lambda s: s.search.search_at, default=None)
            latest_kw = float(latest_power_snapshot.charging_power_kw) \
                if latest_power_snapshot else 0
            latest_type = latest_type_snapshot.charger_type \
                if latest_type_snapshot else "Unknown"
            
            for s in valid_snaps:
                history.append(ChargerHistorySnapshot(
                    time=s.search.search_at.isoformat(),
                    isAvailable=s.is_available,
                    chargingStatus=s.actual_charging_status,
                    chargingKw=float(s.charging_power_kw)
                    if s.charging_power_kw is not None else None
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
