# `backend/scraper-service` — Stateless Flask + Selenium Proxy Design

> **Location:** `E:\I-Charge\Project\001_EV-Boy Data Collector\code\v003\ev-charger-scraper\backend\scraper-service`
> **Role:** Pure stateless HTTP scraping proxy. Receives scrape requests from `domain-service`, drives Selenium against `https://maps.ev-boy.com/`, and returns raw JSON back to `domain-service`. **Zero database connection, zero SQLAlchemy, zero PostGIS.**

---

## 1. Design Principles

1. **Stateless & DB-Free:**
   - No database credentials, no Alembic, no models/entities for persistence.
   - Only responsibility: bypass anti-bot/session requirements via real Chrome, obtain fresh `token`, `csrf`, and cookies from `TokenRefreshHandler.ashx`, and fetch `ChargerDataHandler.ashx`.
2. **Improvements Over `v002` Scraper:**
   - **Browser-Context `fetch()` instead of `driver.request`:**
     - `v002` relied on `driver.request.post(...)` (non-standard Selenium attribute) and manually copied cookies.
     - Executing `fetch('/TokenRefreshHandler.ashx', { method: 'POST', credentials: 'include' })` followed by `fetch('/ChargerDataHandler.ashx', ...)` directly inside Chrome via `driver.execute_async_script(...)` guarantees identical TLS fingerprint, cookies, `Origin`/`Referer`, and `User-Agent` — and handles relative same-origin endpoints natively.
   - **Dedicated Ephemeral or Managed Chrome Profile:**
     - `v002` required `CHROME_DEFAULT_PROFILE_PATH` pointing at the user's personal Chrome profile (which crashes with "user data directory is already in use" whenever the user has Chrome open!).
     - `v003` supports headless/ephemeral `tempfile.mkdtemp()` by default (with optional profile path override via `.env`) and explicit WebDriverWait for page readiness instead of blind `time.sleep(5)` + `implicitly_wait(1000)`.
   - **Single-Flight Concurrency Guard:**
     - A `threading.Lock(blocking=False)` ensures at most one Chrome scrape runs at a time inside `scraper-service`. Concurrent calls return `409 Conflict` immediately instead of spawning competing Chrome instances.
   - **Always Clean Up Chrome:**
     - `try ... finally` ensures `driver.quit()` and temp profile cleanup even on timeouts or exceptions, preventing zombie `chrome.exe` / `chromedriver` processes.

---

## 2. Package Layout

```text
backend/scraper-service/
├── .env.example
├── .gitignore
├── requirements.txt
├── wsgi.py                              # Production WSGI entrypoint (waitress / gunicorn)
└── app/
    ├── __init__.py                      # Flask app factory, config, logging, error handlers
    ├── config.py                        # Env-backed Settings (PORT, API_KEY, HEADLESS, TIMEOUTS)
    ├── routes/
    │   ├── health_routes.py             # GET /health
    │   └── scraper_routes.py            # POST /api/v1/scrape/ev-boy
    └── services/
        ├── chrome_driver_factory.py     # Builds Chrome WebDriver (headless/headed, clean temp dir)
        └── ev_boy_scraper_service.py    # Navigates to maps.ev-boy.com + executes fetch sequence
```

---

## 3. HTTP Contract (`scraper-service` <-> `domain-service`)

### 3.1 `GET /health`
Returns service readiness and whether a scrape is currently in progress.
```json
{
  "status": "UP",
  "busy": false
}
```

### 3.2 `POST /api/v1/scrape/ev-boy`
- **Headers:**
  - `X-Request-ID`: propagated from `domain-service` for correlated logging
  - `X-Scraper-Key`: optional shared secret configured in `.env` (`SCRAPER_API_KEY`)
- **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "scrapedAt": "2026-12-07T07:15:00Z",
    "durationMs": 4820,
    "stationCount": 512,
    "stations": [
      {
        "ChargerName": "韶關街公共停車場",
        "ChargerAddress": "韶關街",
        "ParkingInstructions": null,
        "IsFreeParkingWhenCharging": false,
        "ChargerAddressWithParkingInsturctions": "韶關街",
        "Latitude": 22.159615,
        "Longitude": 113.557071,
        "Latitude_MapDisplay": null,
        "Longitude_MapDisplay": null,
        "IsPaidChargeExist": true,
        "IsFreeChargeExist": false,
        "FreeOrPaidDescription": "收費",
        "PaidFeeDescription": "收費(最高 MOP3.10/kWh)",
        "Chargers": [ ... ],
        "StationPlugTypes": ["CCS2", "GB/T", "CHAdeMO"],
        "ChargerTypes": "快充",
        "ServiceProvider": "澳電",
        "Region": 2
      }
    ]
  }
  ```
- **Error Responses:**
  - `401 Unauthorized`: invalid/missing `X-Scraper-Key` (when configured)
  - `409 Conflict`: scrape already in progress
  - `502 Bad Gateway`: upstream `maps.ev-boy.com` returned non-200 or invalid JSON/token
  - `504 Gateway Timeout`: Selenium navigation or fetch exceeded `SCRAPE_TIMEOUT_SECONDS`

---

## 4. Runtime & Deployment Notes

- **Windows Local Dev:** Run via `waitress-serve --host=127.0.0.1 --port=5001 wsgi:app` (or `flask run` in dev). Waitress handles concurrent health checks cleanly while `POST /api/v1/scrape/ev-boy` holds the single-flight lock.
- **Linux / Docker:** Can run with `gunicorn` + `chromedriver` / Chromium in container (`--no-sandbox`, `--disable-dev-shm-usage`, `--headless=new`).
- **Port:** Default `5001` (avoids colliding with `domain-service` on `8080` and `user-web` on `5173`).
- **Session Reuse Optimization (Optional Phase 2):**
  - Instead of cold-launching Chrome every 15 minutes, `scraper-service` can validate whether `TokenRefreshHandler.ashx` + `ChargerDataHandler.ashx` succeeds using the last cached cookies/headers via `requests` first, and only launch Chrome when the upstream session expires or returns 401/403/HTML challenge. We will start with reliable fresh Selenium runs and measure latency before adding session reuse.
