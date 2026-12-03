import asyncio
import contextlib
import typing
import injector as injector_
import fastapi
import fastapi_injector
import contexts.AppModule
import controllers.ScraperController
import controllers.HelloController
import controllers.PowerController
import controllers.SpotController
import sqlalchemy.ext.asyncio
import config.env
import runners.run_scraper
from config.error import BadRequestException as BadRequestException, BrowserProcessingException as BrowserProcessingException, FastAPI as FastAPI, FetchDataException as FetchDataException, JSONResponse as JSONResponse, MappingDataException as MappingDataException, ProcessingDataException as ProcessingDataException, Request as Request, error as error, handle_bad_request_exception as handle_bad_request_exception, handle_browser_processing_exception as handle_browser_processing_exception, handle_fetch_data_exception as handle_fetch_data_exception, handle_mapping_data_exception as handle_mapping_data_exception, handle_processing_data_exception as handle_processing_data_exception
import repositories.base
from models.exceptions import BadRequestException as BadRequestException, BrowserProcessingException as BrowserProcessingException, FetchDataException as FetchDataException, MappingDataException as MappingDataException, ProcessingDataException as ProcessingDataException
import fastapi.middleware.cors


@contextlib.asynccontextmanager
async def lifespan(app: fastapi.FastAPI) -> typing.AsyncGenerator[None, None]:
    print("⚡ [FastAPI] Booting up background workers...", flush=True)
    run_scraper_task: asyncio.Task[typing.NoReturn] = asyncio.create_task(
        runners.run_scraper())
    task_queue_service: contexts.AppModule.TaskQueueService = injector.get(
        contexts.AppModule.TaskQueueService)
    try:
        await task_queue_service.start()
        yield
    finally:
        print("🛑 [FastAPI] Shutting down workers...", flush=True)
        run_scraper_task.cancel()
        await task_queue_service.stop()
        with contextlib.suppress(asyncio.CancelledError):
            await run_scraper_task
        await engine.dispose()

engine: sqlalchemy.ext.asyncio.AsyncEngine = sqlalchemy.ext.asyncio.create_async_engine(
    config.env.BACKEND_SERVER_DATABASE_SQLALCHEMY_URL,
    echo=False,
    pool_pre_ping=True)
session: sqlalchemy.ext.asyncio.async_sessionmaker[sqlalchemy.ext.asyncio.AsyncSession] = sqlalchemy.ext.asyncio.async_sessionmaker(autocommit=False, autoflush=False,
                                                                                                                                    bind=engine, class_=sqlalchemy.ext.asyncio.AsyncSession, expire_on_commit=False)
thread_safe_session: sqlalchemy.ext.asyncio.async_scoped_session[sqlalchemy.ext.asyncio.AsyncSession] = sqlalchemy.ext.asyncio.async_scoped_session(
    session, scopefunc=asyncio.current_task)
repositories.base.SqlalchemySessionRepository.set_session(thread_safe_session)


async def release_database_session():
    try:
        yield
    finally:
        await thread_safe_session.remove()


app = fastapi.FastAPI(
    title="EV Charger Backend",
    lifespan=lifespan,
    dependencies=[fastapi.Depends(release_database_session)])
options = fastapi_injector.RequestScopeOptions(enable_cleanup=True)
injector = injector_.Injector([contexts.AppModule.AppModule()])
fastapi_injector.attach_injector(app, injector, options=options)

app.add_middleware(
    fastapi.middleware.cors.CORSMiddleware,
    allow_origins=config.env.BACKEND_SERVER_CORS_ORIGINS.split(","),
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.add_exception_handler(FetchDataException, handle_fetch_data_exception)
app.add_exception_handler(BrowserProcessingException,
                          handle_browser_processing_exception)
app.add_exception_handler(MappingDataException, handle_mapping_data_exception)
app.add_exception_handler(BadRequestException, handle_bad_request_exception)

app.include_router(controllers.HelloController.hello_router)
app.include_router(controllers.ScraperController.scraper_router)
app.include_router(controllers.PowerController.power_router)
app.include_router(controllers.SpotController.spot_router)
