import asyncio
import logging
from contextlib import suppress

from injector import inject

from services.common.SpotService import SpotService


class TaskQueueService:
    @inject
    def __init__(self, spot_service: SpotService):
        self.spot_service = spot_service
        self.queue = asyncio.Queue[str](maxsize=100)
        self.worker: asyncio.Task | None = None
        self.tracked_task_ids: set[str] = set()

    async def enqueue(self, task_id: str) -> None:
        if task_id in self.tracked_task_ids:
            return

        self.queue.put_nowait(task_id)
        self.tracked_task_ids.add(task_id)

    async def start(self) -> None:
        if self.worker is not None and not self.worker.done():
            return

        self.worker = asyncio.create_task(self._run())
        unfinished_tasks = await self.spot_service.recover_unfinished_tasks()
        for task in unfinished_tasks:
            if task.id not in self.tracked_task_ids:
                await self.queue.put(task.id)
                self.tracked_task_ids.add(task.id)

    async def stop(self) -> None:
        if self.worker is None:
            return

        self.worker.cancel()
        with suppress(asyncio.CancelledError):
            await self.worker
        self.worker = None

    async def _run(self) -> None:
        while True:
            task_id = await self.queue.get()
            try:
                await self.spot_service.execute_queued_task(task_id)
            except Exception:
                logging.exception("Queued task %s failed unexpectedly", task_id)
            finally:
                self.queue.task_done()
                self.tracked_task_ids.discard(task_id)
