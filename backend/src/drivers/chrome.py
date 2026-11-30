from selenium import webdriver
from selenium.webdriver.chrome.options import Options
from selenium.webdriver.chrome.service import Service
from dotenv import dotenv_values

chrome_properties = dotenv_values(".env")


class DefaultChromeDriver():
    @staticmethod
    def create_default_chrome_driver():
        options = Options()
        user_data_profile_path = chrome_properties.get(
            "CHROME_DEFAULT_PROFILE_PATH")
        user_data_profile_name = chrome_properties.get(
            "CHROME_DEFAULT_PROFILE_NAME")
        options.add_argument(f"user-data-dir={user_data_profile_path}")
        options.add_argument(f"profile-directory={user_data_profile_name}")
        options.add_argument("--disable-blink-features=AutomationControlled")
        options.add_experimental_option(
            "excludeSwitches", ["enable-automation"])
        options.add_experimental_option("useAutomationExtension", True)
        driver = webdriver.Chrome(options=options)
        driver.delete_all_cookies()
        return driver
