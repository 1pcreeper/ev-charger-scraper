from dataclasses import dataclass
import os
from dotenv import load_dotenv

load_dotenv()


def _parse_bool(raw: str | None, default: bool) -> bool:
    if raw is None:
        return default
    return raw.strip().lower() in {"1", "true", "yes", "on"}


@dataclass(frozen=True)
class ScraperSettings:
    host: str
    port: int
    api_key: str
    target_url: str
    headless: bool
    page_load_timeout_seconds: int
    fetch_timeout_seconds: int
    settle_delay_seconds: float
    chrome_profile_path: str
    chrome_profile_name: str

    @classmethod
    def from_env(cls) -> "ScraperSettings":
        return cls(
            host=os.environ.get("SCRAPER_HOST", "127.0.0.1"),
            port=int(os.environ.get("SCRAPER_PORT", "5001")),
            api_key=os.environ.get("SCRAPER_API_KEY", "").strip(),
            target_url=os.environ.get("SCRAPER_TARGET_URL", "https://maps.ev-boy.com/").strip(),
            headless=_parse_bool(os.environ.get("SCRAPER_HEADLESS"), default=True),
            page_load_timeout_seconds=int(os.environ.get("SCRAPER_PAGE_LOAD_TIMEOUT_SECONDS", "30")),
            fetch_timeout_seconds=int(os.environ.get("SCRAPER_FETCH_TIMEOUT_SECONDS", "30")),
            settle_delay_seconds=float(os.environ.get("SCRAPER_SETTLE_DELAY_SECONDS", "2.0")),
            chrome_profile_path=os.environ.get("CHROME_PROFILE_PATH", "").strip(),
            chrome_profile_name=os.environ.get("CHROME_PROFILE_NAME", "").strip(),
        )
