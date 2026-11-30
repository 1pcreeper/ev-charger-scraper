from fastapi import APIRouter
from fastapi_injector import Injected
from fastapi_utils.cbv import cbv

hello_router = APIRouter()


@cbv(hello_router)
class HelloController:
    @hello_router.get("/hello")
    def say_hello(self) -> str:
        return "Hello, World!"
