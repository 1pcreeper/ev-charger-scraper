import shutil
import tempfile
from dataclasses import dataclass
from selenium import webdriver
from selenium.webdriver.chrome.options import Options
from selenium.webdriver.remote.webdriver import WebDriver
from app.config import ScraperSettings


@dataclass
class DriverSession:
    driver: WebDriver
    temp_profile_dir: str | None = None

    def close(self) -> None:
        try:
            self.driver.quit()
        finally:
            if self.temp_profile_dir:
                shutil.rmtree(self.temp_profile_dir, ignore_errors=True)


class ChromeDriverFactory:
    """Creates isolated Selenium Chrome sessions (headless + temp profile by default)."""

    def __init__(self, settings: ScraperSettings):
        self._settings = settings

    def create(self) -> DriverSession:
        options = Options()
        temp_dir: str | None = None

        if self._settings.chrome_profile_path:
            options.add_argument(f"--user-data-dir={self._settings.chrome_profile_path}")
            if self._settings.chrome_profile_name:
                options.add_argument(f"--profile-directory={self._settings.chrome_profile_name}")
        else:
            temp_dir = tempfile.mkdtemp(prefix="evboy-chrome-")
            options.add_argument(f"--user-data-dir={temp_dir}")

        if self._settings.headless:
            options.add_argument("--headless=new")

        options.add_argument("--window-size=1920,1080")
        options.add_argument("--no-sandbox")
        options.add_argument("--disable-dev-shm-usage")
        options.add_argument("--disable-gpu")
        options.add_argument("--disable-blink-features=AutomationControlled")
        options.add_experimental_option("excludeSwitches", ["enable-automation"])
        options.add_experimental_option("useAutomationExtension", False)

        driver = webdriver.Chrome(options=options)
        driver.set_page_load_timeout(self._settings.page_load_timeout_seconds)
        driver.set_script_timeout(self._settings.fetch_timeout_seconds + 10)
        return DriverSession(driver=driver, temp_profile_dir=temp_dir)
