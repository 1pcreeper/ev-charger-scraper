# Confirmed Decisions & Implementation Roadmap

---

## 1. Confirmed Decisions (2026-12-07)

1. **Template Copy:** `https://github.com/1pcreeper/domain` copied into `v003/ev-charger-scraper` (preserving `docs/plan/`).
2. **Authentication Required:** All `user-web` and EV-Boy APIs require login (using `domain` JWT + HttpOnly cookie auth), with predefined accounts initialized on startup (`root` + predefined staff accounts).
3. **PostGIS Integration Tests:** Run against Docker `postgis/postgis:16-3.4-alpine`.
4. **Scraper Runtime:** `scraper-service` runs Chrome **headless** with a fresh ephemeral temp profile by default (`HEADLESS=true`), avoiding clashes with local Chrome.
5. **Region & Charging Status Rules:** Store `region_code` as raw integer; evaluate `is_in_use` by inspecting `ActualChargingStatus` (when present) alongside `IsAvailable` & `IsFakeAvailableStatus`.
6. **Boss's Daily-Per-Hour Flow Chart:** **Option A** — 24-hour average daily usage per hour (`00:00–23:00` HKT averaged across the selected date range), matching and improving on `v002` frontend's flow chart presentation, plus CSV export.
7. **Normalized Charger Specs:** `charger_type` and `power_kw` live on `ev_boy_chargers` (not duplicated on every `ev_boy_scrape_charger_snapshots` row).

---

## 2. Implementation Roadmap (Once Approved)

### Phase 1 — Scaffold & Infrastructure
- Copy `1pcreeper/domain` template into `v003/ev-charger-scraper` (preserving `docs/plan/`).
- Configure `backend/domain-service` for `evboy_db`, PostGIS, OpenFeign `ScraperClient`, and `EvBoyProperties`.
- Write Liquibase migrations (`01-create-table.sql` baseline + `02-ev-boy-schema.sql` + `03-seed-ha-zones.sql`).
- Verify empty-DB Liquibase migration against PostgreSQL 16 + PostGIS.

### Phase 2 — `backend/scraper-service` (Python Flask + Selenium)
- Implement stateless Flask app (`GET /health`, `POST /api/v1/scrape/ev-boy`).
- Implement `ChromeDriverFactory` + browser-context `fetch()` sequence for `TokenRefreshHandler.ashx` and `ChargerDataHandler.ashx`.
- Verify live scrape response shape against `maps.ev-boy.com`.

### Phase 3 — `backend/domain-service` Ingestion, Scheduler & APIs
- Implement entities, repositories, batch JDBC ingestion (`JdbcEvBoyIngestionRepository`), and hourly rollup upsert (`ev_boy_spot_hourly_stats`).
- Implement `EvBoyScrapeService`, `EvBoyScrapeRunner` (`CommandLineRunner`), and `EvBoyScrapeSchedulerWorker` (15-min `@Scheduled`).
- Implement `SpotController`, `UsageAnalyticsController`, `HaZoneController`, `ScrapeController`, Caffeine caching, and unit + integration tests.

### Phase 4 — `frontend/user-web`
- Scaffold `frontend/user-web` (migrating and cleaning up `v002/frontend` Deck.gl + Tailwind + Recharts components).
- Wire redesigned APIs (`spots`, `ha-nearby`, `hourly-profile`, `timeline`, `chargers/history`, `scrapes`, CSV export).
- Build `HourlyFlowChart` (24h profile + weekday/weekend filter) & `HourlyTimelineChart`.
- Verify `tsc --noEmit`, `vite build`, and end-to-end flows with live backend + scraper.
