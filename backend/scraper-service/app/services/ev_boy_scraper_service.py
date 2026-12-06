from datetime import datetime, timezone
import logging
import threading
import time
from typing import Any

from selenium.webdriver.support.ui import WebDriverWait

from app.config import ScraperSettings
from app.services.chrome_driver_factory import ChromeDriverFactory

logger = logging.getLogger(__name__)


class ScrapeInProgressError(RuntimeError):
    """Raised when a scrape is requested while another scrape holds the lock."""


class UpstreamScrapeError(RuntimeError):
    """Raised when EV-Boy page load, token refresh, or data fetch fails."""


_IN_BROWSER_FETCH_SCRIPT = """
const callback = arguments[arguments.length - 1];
(async () => {
  try {
    const tokenRes = await fetch('/TokenRefreshHandler.ashx', {
      method: 'POST',
      credentials: 'include'
    });
    if (!tokenRes.ok) {
      const text = await tokenRes.text();
      callback({ ok: false, stage: 'token', status: tokenRes.status, error: text.slice(0, 300) });
      return;
    }
    const tokenJson = await tokenRes.json();
    if (!tokenJson || !tokenJson.token || !tokenJson.csrf) {
      callback({ ok: false, stage: 'token', status: 502, error: 'Missing token or csrf in response' });
      return;
    }

    const dataRes = await fetch('/ChargerDataHandler.ashx', {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ token: tokenJson.token, csrf: tokenJson.csrf })
    });
    if (!dataRes.ok) {
      const text = await dataRes.text();
      callback({ ok: false, stage: 'data', status: dataRes.status, error: text.slice(0, 300) });
      return;
    }
    const stations = await dataRes.json();
    if (!Array.isArray(stations)) {
      callback({ ok: false, stage: 'data', status: 502, error: 'ChargerDataHandler did not return a JSON array' });
      return;
    }
    callback({ ok: true, stations });
  } catch (err) {
    callback({ ok: false, stage: 'fetch', status: 502, error: String(err) });
  }
})();
"""


class EvBoyScraperService:
    """Stateless EV-Boy scraper using isolated Selenium sessions."""

    def __init__(self, settings: ScraperSettings, driver_factory: ChromeDriverFactory | None = None):
        self._settings = settings
        self._driver_factory = driver_factory or ChromeDriverFactory(settings)
        self._lock = threading.Lock()

    @property
    def is_busy(self) -> bool:
        return self._lock.locked()

    def scrape(self, request_id: str | None = None) -> dict[str, Any]:
        if not self._lock.acquire(blocking=False):
            raise ScrapeInProgressError("A scrape job is already running")

        started = time.monotonic()
        scraped_at = datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")
        session = None
        try:
            logger.info("Starting EV-Boy scrape request_id=%s headless=%s", request_id, self._settings.headless)
            session = self._driver_factory.create()
            driver = session.driver
            driver.get(self._settings.target_url)

            WebDriverWait(driver, self._settings.page_load_timeout_seconds).until(
                lambda d: d.execute_script("return document.readyState") == "complete"
            )
            if self._settings.settle_delay_seconds > 0:
                time.sleep(self._settings.settle_delay_seconds)

            result = driver.execute_async_script(_IN_BROWSER_FETCH_SCRIPT)
            if not isinstance(result, dict) or not result.get("ok"):
                stage = result.get("stage", "unknown") if isinstance(result, dict) else "unknown"
                status = result.get("status", 502) if isinstance(result, dict) else 502
                detail = result.get("error", "Unknown browser fetch error") if isinstance(result, dict) else str(result)
                raise UpstreamScrapeError(f"EV-Boy {stage} failed (status={status}): {detail}")

            stations = result["stations"]
            duration_ms = int((time.monotonic() - started) * 1000)
            logger.info(
                "Completed EV-Boy scrape request_id=%s stations=%d duration_ms=%d",
                request_id,
                len(stations),
                duration_ms,
            )
            return {
                "success": True,
                "scrapedAt": scraped_at,
                "durationMs": duration_ms,
                "stationCount": len(stations),
                "stations": stations,
            }
        except (ScrapeInProgressError, UpstreamScrapeError):
            raise
        except Exception as exc:
            logger.exception("Unexpected Selenium failure request_id=%s", request_id)
            raise UpstreamScrapeError(f"Selenium scrape failed: {exc}") from exc
        finally:
            if session is not None:
                session.close()
            self._lock.release()
