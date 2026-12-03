import asyncio
from fastapi import APIRouter
from fastapi_injector import Injected
from fastapi_utils.cbv import cbv
from models.dto.base import APIBaseResponseDTO
from models.exceptions import BadRequestException
from services.common import SpotService, TaskQueueService
from models.dto.base import success
from models.dto import (
    SpotAvgUsageRequestDTOV1,
    SpotAvgUsageResponseDTOV1,
    SpotAvgUsagesGeoRangeResponseDTOV1,
    SpotAvgUsageGeoRangeRequestDTOV1,
    SpotAvgUsageMultiGeoRequestDTOV1,
    SpotAvgUsageHAZonesAsyncRequestDTOV1,
    SpotChargerDetailResponseDTOV1,
    SpotAvgUsagesMultiGeoResponseDTOV1
)

spot_router = APIRouter()


@cbv(spot_router)
class SpotController:

    spot_service: SpotService = Injected(SpotService)
    task_queue_service: TaskQueueService = Injected(TaskQueueService)

    @spot_router.post("/spot/ev-boy/avg", response_model=APIBaseResponseDTO[SpotAvgUsageResponseDTOV1])
    async def find_avg_usage_in_ev_boy(self,request_dto:SpotAvgUsageRequestDTOV1) -> APIBaseResponseDTO[SpotAvgUsageResponseDTOV1]:
        return success(await self.spot_service.find_avg_usage_in_ev_boy(request_dto=request_dto))

    @spot_router.post("/spot/ev-boy/avg/geo-range", response_model=APIBaseResponseDTO[SpotAvgUsagesGeoRangeResponseDTOV1])
    async def find_avg_usage_in_ev_boy_by_geo_range(self,request_dto:SpotAvgUsageGeoRangeRequestDTOV1) -> APIBaseResponseDTO[SpotAvgUsagesGeoRangeResponseDTOV1]:
        return success(await self.spot_service.find_avg_usage_in_ev_boy_by_geo_range(request_dto=request_dto))

    @spot_router.post("/spot/ev-boy/avg/geo-range/async", response_model=APIBaseResponseDTO[dict])
    async def find_avg_usage_in_ev_boy_by_geo_range_async(self, request_dto: SpotAvgUsageGeoRangeRequestDTOV1) -> APIBaseResponseDTO[dict]:
        task_id = await self.spot_service.create_geo_range_task(request_dto=request_dto)
        try:
            await self.task_queue_service.enqueue(task_id)
        except asyncio.QueueFull:
            message = "Task queue is full. Please try again later."
            await self.spot_service.fail_task(task_id, message)
            raise BadRequestException(message) from None
        return success({"taskId": task_id, "status": "PENDING"})

    @spot_router.get("/spot/ev-boy/task/{task_id}", response_model=APIBaseResponseDTO[dict])
    async def get_task_status(self, task_id: str) -> APIBaseResponseDTO[dict]:
        return success(await self.spot_service.get_task_status(task_id))

    @spot_router.get("/spot/ev-boy/tasks/active", response_model=APIBaseResponseDTO[dict])
    async def get_active_task(self) -> APIBaseResponseDTO[dict]:
        task = await self.spot_service.get_active_task()
        return success(task)

    @spot_router.get("/spot/ev-boy/tasks", response_model=APIBaseResponseDTO[list])
    async def get_all_tasks(self) -> APIBaseResponseDTO[list]:
        return success(await self.spot_service.get_all_tasks())

    @spot_router.post("/spot/ev-boy/task/{task_id}/cancel", response_model=APIBaseResponseDTO[str])
    async def cancel_task(self, task_id: str) -> APIBaseResponseDTO[str]:
        await self.spot_service.cancel_task(task_id)
        return success("Task Canceled")

    @spot_router.post("/spot/ev-boy/ha-zones", response_model=APIBaseResponseDTO[SpotAvgUsagesMultiGeoResponseDTOV1])
    async def find_ha_zones(self, request_dto: SpotAvgUsageMultiGeoRequestDTOV1) -> APIBaseResponseDTO[SpotAvgUsagesMultiGeoResponseDTOV1]:
        return success(await self.spot_service.find_ha_zones(request_dto=request_dto))

    @spot_router.post("/spot/ev-boy/ha-zones/async", response_model=APIBaseResponseDTO[dict])
    async def find_ha_zones_async(self, request_dto: SpotAvgUsageHAZonesAsyncRequestDTOV1) -> APIBaseResponseDTO[dict]:
        task_id = await self.spot_service.create_ha_zones_task(request_dto=request_dto)
        try:
            await self.task_queue_service.enqueue(task_id)
        except asyncio.QueueFull:
            message = "Task queue is full. Please try again later."
            await self.spot_service.fail_task(task_id, message)
            raise BadRequestException(message) from None
        return success({"taskId": task_id, "status": "PENDING"})

    @spot_router.post("/spot/ev-boy/spot-detail", response_model=APIBaseResponseDTO[SpotChargerDetailResponseDTOV1])
    async def get_spot_charger_details(self, request_dto: SpotAvgUsageRequestDTOV1) -> APIBaseResponseDTO[SpotChargerDetailResponseDTOV1]:
        return success(await self.spot_service.get_spot_charger_details(request_dto=request_dto))
