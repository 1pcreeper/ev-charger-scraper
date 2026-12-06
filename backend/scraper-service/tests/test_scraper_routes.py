from app import create_app
from app.config import ScraperSettings
from app.services.ev_boy_scraper_service import ScrapeInProgressError, UpstreamScrapeError


def _make_settings(api_key: str = "secret-key") -> ScraperSettings:
    return ScraperSettings(
        host="127.0.0.1",
        port=5001,
        api_key=api_key,
        target_url="https://maps.ev-boy.com/",
        headless=True,
        page_load_timeout_seconds=10,
        fetch_timeout_seconds=10,
        settle_delay_seconds=0.0,
        chrome_profile_path="",
        chrome_profile_name="",
    )


class _StubScraperService:
    def __init__(self, result=None, error=None, busy=False):
        self.result = result
        self.error = error
        self.is_busy = busy

    def scrape(self, request_id=None):
        if self.error:
            raise self.error
        return self.result


def test_health_reports_up_and_busy_flag():
    app = create_app(_make_settings(), _StubScraperService(busy=True))
    client = app.test_client()

    res = client.get("/health")
    assert res.status_code == 200
    assert res.get_json() == {"status": "UP", "busy": True}


def test_scrape_rejects_missing_api_key():
    app = create_app(_make_settings("expected-secret"), _StubScraperService(result={}))
    client = app.test_client()

    res = client.post("/api/v1/scrape/ev-boy")
    assert res.status_code == 401
    assert res.get_json()["success"] is False


def test_scrape_returns_409_when_busy():
    app = create_app(
        _make_settings("expected-secret"),
        _StubScraperService(error=ScrapeInProgressError("busy")),
    )
    client = app.test_client()

    res = client.post("/api/v1/scrape/ev-boy", headers={"X-Scraper-Key": "expected-secret"})
    assert res.status_code == 409


def test_scrape_returns_502_on_upstream_error():
    app = create_app(
        _make_settings("expected-secret"),
        _StubScraperService(error=UpstreamScrapeError("bad token")),
    )
    client = app.test_client()

    res = client.post("/api/v1/scrape/ev-boy", headers={"X-Scraper-Key": "expected-secret"})
    assert res.status_code == 502


def test_scrape_returns_stations_payload():
    payload = {
        "success": True,
        "scrapedAt": "2026-12-07T00:00:00Z",
        "durationMs": 1200,
        "stationCount": 1,
        "stations": [{"ChargerName": "Test Station", "Region": 2}],
    }
    app = create_app(_make_settings("expected-secret"), _StubScraperService(result=payload))
    client = app.test_client()

    res = client.post(
        "/api/v1/scrape/ev-boy",
        headers={"X-Scraper-Key": "expected-secret", "X-Request-ID": "req-1"},
    )
    assert res.status_code == 200
    assert res.get_json()["stationCount"] == 1
