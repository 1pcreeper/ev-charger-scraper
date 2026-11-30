from models.exceptions import *
from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse
from models.dto.base import error


async def handle_fetch_data_exception(request: Request, exc: FetchDataException):
    return JSONResponse(
        status_code=424,
        content=error(str(exc))
    )


async def handle_browser_processing_exception(request: Request, exc: BrowserProcessingException):
    return JSONResponse(
        status_code=226,
        content=error(str(exc))
    )


async def handle_processing_data_exception(request: Request, exc: ProcessingDataException):
    return JSONResponse(
        status_code=500,
        content=error(str(exc))
    )


async def handle_mapping_data_exception(request: Request, exc: MappingDataException):
    return JSONResponse(
        status_code=422,
        content=error(str(exc))
    )


async def handle_bad_request_exception(request: Request, exc: BadRequestException):
    return JSONResponse(
        status_code=400,
        content=error(str(exc))
    )
