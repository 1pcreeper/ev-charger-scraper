from collections.abc import AsyncGenerator

from models.exceptions import FetchDataException
from drivers.chrome import DefaultChromeDriver
import time
from selenium.webdriver.remote.webdriver import WebDriver
import asyncio
from injector import inject


class EVBoyScraperService():

    @inject
    def __init__(self):
        pass

    async def create_web_driver(self) -> AsyncGenerator[WebDriver, None]:
        try:
            driver = DefaultChromeDriver.create_default_chrome_driver()
            driver.maximize_window()
            driver.get("https://maps.ev-boy.com/")
            driver.implicitly_wait(1000)
            await asyncio.sleep(5)
            return driver
        except Exception as e:
            print(f"Error occurred while opening browser: {e}")
            raise FetchDataException(f"Failed to open browser: {e}")

    async def fetch_charger_data(self, driver: WebDriver) -> AsyncGenerator[any, None]:
        token_refresh_response = driver.request.post(
            "https://maps.ev-boy.com/TokenRefreshHandler.ashx",
            headers={"Cookie": self._extract_cookies(driver)}
        )
        if token_refresh_response.status != 200:
            raise FetchDataException(
                f"Failed to refresh token: {token_refresh_response.status} - {token_refresh_response.text}")
        token_refresh_response_json = token_refresh_response.json()
        if "token" not in token_refresh_response_json or "csrf" not in token_refresh_response_json:
            raise FetchDataException(
                f"Invalid token refresh response: {token_refresh_response_json}")
        charger_data_response = driver.request.post(
            "https://maps.ev-boy.com/ChargerDataHandler.ashx",
            headers={
                "Cookie": self._extract_cookies(driver)
            },
            json_data={
                "token": token_refresh_response_json.get("token"),
                "csrf": token_refresh_response_json.get("csrf"),
            }
        )
        if charger_data_response.status != 200:
            raise FetchDataException(
                f"Failed to fetch charger data: {charger_data_response.status} - {charger_data_response.text}")
        charger_data_response_json = charger_data_response.json()

        return charger_data_response_json

    def _extract_cookies(self, driver: WebDriver) -> str:
        cookies = driver.get_cookies()
        cookie_dict = {cookie['name']: cookie['value'] for cookie in cookies}
        cookie_strs = [f"{name}={value}" for name,
                       value in cookie_dict.items()]
        cookie = ";".join(cookie_strs)
        return cookie
