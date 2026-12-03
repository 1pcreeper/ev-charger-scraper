import asyncio
import typing
import injector as injector_
import contexts.AppModule
import repositories.base


async def run_scraper() -> typing.NoReturn:
    """
    Run the scraper in a loop with a 15-minute interval.
    """
    injector = injector_.Injector([contexts.AppModule.AppModule()])
    # get the EVBoyWebProcessService instance from the injector
    ev_boy_web_process_service: contexts.AppModule.EVBoyWebProcessService = injector.get(
        contexts.AppModule.EVBoyWebProcessService)
    while True:
        print(
                    "🛌 [FastAPI] Sleeping for 15 minutes before next scrap...", flush=True)
        await asyncio.sleep(900)  # Sleep for 15 minutes
        print("🚀 [FastAPI] Starting scrap process...", flush=True)
        try:
            pass
            await ev_boy_web_process_service.trigger_scrap_once()
        except Exception as e:
            print(
                f"⚠️ [FastAPI] Unexpected error occurred during scrap process: {e}", flush=True)
        finally:
            await repositories.base.SqlalchemySessionRepository.session.remove()
