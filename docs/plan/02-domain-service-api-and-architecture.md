# `backend/domain-service` — Architecture, Runners & API Redesign

> **Template Base:** `https://github.com/1pcreeper/domain` (`backend/domain-service`, Java 23, Spring Boot 3.5.7)
> **Package Root:** `project.domain`
> **Context Path:** `/api/v1` (configured via `DOMAIN_SERVICE_SERVLET_CONTEXT_PATH`)

---

## 1. Layered Package Structure (Aligned with `domain` Template)

Keep all `domain` template core modules (`advice`, `aspect`, `config`, `filter`, `handler`, `mapper`, `properties`, `service.auth`, `service.base`, `service.cache`, `service.storage`, `util`) intact, and add EV-Boy domain components strictly following the dependency rules:

```text
project.domain
├── client
│   └── ScraperClient.java                     # @FeignClient calling Python scraper-service
├── config
│   ├── SchedulingConfig.java                  # @EnableScheduling (toggleable via property)
│   └── EvBoyProperties.java                   # @ConfigurationProperties(prefix = "evboy")
├── controller.common
│   ├── admin
│   │   ├── AdminUserController.java           # (from template)
│   │   └── AdminHaZoneController.java         # CRUD / seed sync for HA Zones
│   ├── auth
│   │   └── AuthController.java                # (from template)
│   ├── file
│   │   └── FileController.java                # (from template)
│   └── evboy
│       ├── SpotController.java                # Spot listing, search, geo-range, HA nearby, hardware detail
│       ├── UsageAnalyticsController.java      # Hourly/Daily usage & 24h flow chart endpoints + CSV export
│       └── ScrapeController.java              # Manual scrape trigger & scrape run history
├── mapper
│   ├── EvBoySpotMapper.java
│   ├── EvBoyUsageMapper.java
│   ├── EvBoyScrapeMapper.java
│   └── EvBoyHaZoneMapper.java
├── model
│   ├── bo
│   │   └── EvBoyRawPayloadBO.java             # Internal deserialized payload from scraper-service
│   ├── dto
│   │   ├── client                             # Feign response DTOs matching ChargerDataHandler.ashx
│   │   │   ├── ScraperRawStationDTO.java
│   │   │   ├── ScraperRawChargerDTO.java
│   │   │   └── ScraperEnvelopeDTO.java
│   │   ├── objects
│   │   │   ├── SpotSummaryDTO.java
│   │   │   ├── SpotUsagePointDTO.java
│   │   │   ├── HourlyFlowPointDTO.java
│   │   │   ├── ChargerTierUsageDTO.java
│   │   │   ├── ChargerDetailDTO.java
│   │   │   ├── ChargerSnapshotPointDTO.java
│   │   │   ├── HaZoneDTO.java
│   │   │   └── ScrapeRunDTO.java
│   │   ├── request
│   │   │   ├── GeoRangeUsageRequestDTO.java
│   │   │   ├── HaZoneUsageRequestDTO.java
│   │   │   └── HaZoneUpsertRequestDTO.java
│   │   └── response
│   │       ├── SpotUsageOverviewResponseDTO.java
│   │       ├── SpotHourlyFlowResponseDTO.java
│   │       ├── SpotDetailResponseDTO.java
│   │       └── ScrapeTriggerResponseDTO.java
│   └── entity
│       ├── enums
│       │   ├── ScrapeStatus.java
│       │   └── ScrapeTriggerSource.java
│       ├── EvBoyServiceProvider.java
│       ├── EvBoySpot.java
│       ├── EvBoyCharger.java
│       ├── EvBoyScrape.java
│       ├── EvBoyScrapeSpotSnapshot.java
│       ├── EvBoyScrapeChargerSnapshot.java
│       ├── EvBoySpotHourlyStat.java
│       └── EvBoyHaZone.java
├── repository
│   ├── EvBoyServiceProviderRepository.java
│   ├── EvBoySpotRepository.java
│   ├── EvBoyChargerRepository.java
│   ├── EvBoyScrapeRepository.java
│   ├── EvBoyScrapeChargerSnapshotRepository.java
│   ├── EvBoySpotHourlyStatRepository.java
│   ├── EvBoyHaZoneRepository.java
│   └── JdbcEvBoyIngestionRepository.java        # High-speed batch insert + hourly rollup SQL
├── runner
│   ├── RootUserRunner.java                    # (from template)
│   └── EvBoyScrapeRunner.java                 # CommandLineRunner: optional initial scrape on boot
└── service
    ├── cache
    │   ├── UserCacheService.java              # (from template)
    │   ├── EvBoySpotCacheService.java         # Caches spot/HA zone lookups
    │   └── EvBoyUsageCacheService.java        # Caches latest scrape / hourly chart read queries
    ├── checker
    │   ├── AccountCheckerService.java         # (from template)
    │   └── EvBoyQueryCheckerService.java      # Validates time ranges, radius bounds, coordinates
    ├── common
    │   ├── EvBoySpotService.java
    │   ├── EvBoyUsageAnalyticsService.java
    │   ├── EvBoyHaZoneService.java
    │   └── EvBoyScrapeService.java            # Orchestrates Feign call -> ingestion -> cache eviction
    ├── manager
    │   └── *ManagerService.java               # Thin managers extending AbstractBaseService
    └── worker
        └── EvBoyScrapeSchedulerWorker.java    # @Scheduled every 15 minutes -> EvBoyScrapeService
```

---

## 2. Scrape Orchestration (`runner` + `worker` + `client`)

### 2.1 Why `CommandLineRunner` + `@Scheduled` Worker?
- **`runner.EvBoyScrapeRunner` (`implements CommandLineRunner`):**
  - Runs once at application startup (controlled by `evboy.scraper.run-on-startup`, default `false` or `true` per preference).
  - Never blocks startup forever: delegates asynchronously (`@Async` or bounded executor) or triggers the first scrape cleanly with proper error logging so `domain-service` HTTP server still starts even if `scraper-service` is temporarily down.
- **`service.worker.EvBoyScrapeSchedulerWorker`:**
  - Annotated with `@Scheduled(fixedDelayString = "${evboy.scraper.interval-ms:900000}")` (every 15 minutes after the previous run completes).
  - Calls `EvBoyScrapeService.scrapeAndIngest(ScrapeTriggerSource.SCHEDULED, null)`.
- **Concurrency & Overlap Protection:**
  - `EvBoyScrapeService` uses an `AtomicBoolean` / `ReentrantLock` (`tryLock()`) so a manual `POST /scrapes/trigger` and the 15-minute scheduled job never run concurrently. If already running, throws `StateConflictException` (`409 Conflict`).
- **OpenFeign `ScraperClient` (`project.domain.client`):**
  - Calls `${clients.scraper.url}` (e.g. `http://localhost:5001`).
  - Configured with extended read timeout (`DOMAIN_SERVICE_SCRAPER_READ_TIMEOUT_MILLIS=60000`) because Selenium loading `maps.ev-boy.com` + `time.sleep` typically takes 5–15 seconds.
  - Sends `X-Request-ID` (via existing `FeignClientConfig`) and an optional internal shared secret header (`X-Scraper-Key`) so `scraper-service` isn't open to arbitrary internet callers.
  - Note: Does **not** forward user cookies or JWTs (safe per `backend-infrastructure.md`).

### 2.2 Ingestion Transaction Flow
```text
EvBoyScrapeService.scrapeAndIngest(source, actorUserId)
  1. Acquire scrape lock (or throw 409 StateConflictException)
  2. Create ev_boy_scrapes row (status = RUNNING) in separate committed transaction
  3. Call ScraperClient.fetchEvBoyRaw() -> List<ScraperRawStationDTO>  (HTTP outside DB transaction!)
  4. Validate non-empty payload
  5. @Transactional ingestPayload(scrapeId, scrapedAt, stations):
       - Upsert ev_boy_service_providers
       - Upsert ev_boy_spots (compute spot_key, normalize plug_types, set active=true)
       - Upsert ev_boy_chargers (compute safe charger_key: ID vs LOT:spot_id:parkingLot)
       - Batch-insert ev_boy_scrape_spot_snapshots + ev_boy_scrape_charger_snapshots
       - Upsert ev_boy_spot_hourly_stats for this scrape's HKT hour_bucket
       - Mark ev_boy_scrapes as READY (spot_count, charger_count, duration_ms)
  6. Post-commit: evict usage/spot caches
  7. On exception: mark ev_boy_scrapes as FAILED with redacted error_message
```
*(Crucial improvement over `v002`: Step 3 HTTP/Selenium call runs **outside** any database transaction so Postgres connections are never held open while Chrome is loading!)*

---

## 3. Redesigned REST Endpoints (`/api/v1/...`)

`v002` used awkward RPC-style `POST` endpoints (`/spot/ev-boy/avg/geo-range/async`, `/spot/ev-boy/spot-detail`, `/power/ev-boy/spot`). `v003` adopts clean, resource-oriented REST contracts returning `APIBaseResponseDTO<T>` (and `PaginationBaseResponseDTO<T>` for unbounded collections per `backend-coding-guidelines.md`).

### 3.1 Spots & Discovery (`/spots`)
| Method & Path | Purpose | Replaces (`v002`) |
|---|---|---|
| `GET /spots` | Paginated search/list of EV-Boy spots (`?q=`, `?region=`, `?providerId=`, `?page=`, `?size=`) | Missing in `v002` (user had to guess numeric `spotId`!) |
| `GET /spots/{spotId}` | Single spot metadata + current hardware list (`ev_boy_chargers`) | Part of `POST /spot/ev-boy/spot-detail` |
| `GET /spots/nearby` | Spots within radius (`?lat=`, `&lng=`, `&radiusMeters=`, `&start=`, `&end=`, `&granularity=HOUR\|DAY`) + summary metrics | `POST /spot/ev-boy/avg/geo-range` + `/async` |
| `GET /spots/ha-nearby` | Spots within radius of all active HA zones (`?radiusMeters=`, `&start=`, `&end=`, `&granularity=HOUR\|DAY`, `&zoneCode=`) | `POST /spot/ev-boy/ha-zones` + `/async` |

### 3.2 Usage & Daily-Per-Hour Flow Charts (`/spots/{spotId}/usage` & `/analytics`)
| Method & Path | Purpose | Replaces (`v002`) |
|---|---|---|
| `GET /spots/{spotId}/usage/timeline` | Chronological usage series (`?start=`, `&end=`, `&granularity=HOUR\|DAY`) broken down by total + charger power/type tiers | `POST /spot/ev-boy/avg` |
| `GET /spots/{spotId}/usage/hourly-profile` | **Boss's key requirement:** 24-hour daily usage per hour flow profile (`00:00`–`23:00` HKT) averaged across the date range (`?start=`, `&end=`, `&dayFilter=ALL\|WEEKDAY\|WEEKEND`), grouped overall + per charger power/type | **NEW** (missing in `v002`) |
| `GET /spots/{spotId}/chargers/history` | Per-charger timeline snapshots within bounded `[start, end]` (max 7–14 days validated by `EvBoyQueryCheckerService`) | `POST /spot/ev-boy/spot-detail` |
| `GET /spots/{spotId}/usage/hourly-profile/export` | Download CSV of the spot's daily-per-hour flow data (`Content-Type: text/csv`) | **NEW** (great for boss's Excel/reporting!) |
| `GET /analytics/network/hourly-profile` | Network-wide (or region/HA-zone filtered) 24-hour flow chart across all matched spots | **NEW** |

### 3.3 HA Zones (`/ha-zones`)
| Method & Path | Purpose | Replaces (`v002`) |
|---|---|---|
| `GET /ha-zones` | List all active Housing Authority zones (coordinates + codes) | Hardcoded `haZones.ts` & `ha_zones.py` |
| `POST /ha-zones` / `PUT /ha-zones/{id}` / `DELETE /ha-zones/{id}` | Admin management of HA zones (fixes inaccurate placeholder coordinates without redeploy) | Impossible in `v002` |

### 3.4 Scraper Control & Monitoring (`/scrapes`)
| Method & Path | Purpose | Replaces (`v002`) |
|---|---|---|
| `POST /scrapes/trigger` | Trigger an immediate scrape via `scraper-service` (returns `ScrapeRunDTO`, `409` if already running) | `POST /scraper/ev-boy/once` |
| `GET /scrapes` | Paginated history of scrape runs (`status`, `triggerSource`, `scrapedAt`, `spotCount`, `chargerCount`, `durationMs`, `errorMessage`) | Missing in `v002` |
| `GET /scrapes/latest` | Latest `READY` scrape timestamp & summary (shown in UI header as "Last updated") | Missing in `v002` |

---

## 4. Caching Strategy (`Caffeine` via `TransactionAwareCacheManagerProxy`)

Following `docs/backend-caching-guidelines.md`:
- `users`: existing template auth cache (30m TTL).
- `ha-zones`: caches the 27 HA zones list (`CacheKey: "all"`), evicted on HA zone create/update/delete.
- `spots-meta`: caches spot metadata by `spotId` (`ev_boy_spots`), evicted on scrape commit if spot metadata changed.
- `usage-queries`: short-TTL cache (e.g. 5–15 minutes, or evicted post-commit on every successful scrape!) keyed by canonical query tuple `(queryType, lat/lng/radius, startHour, endHour, granularity)` so switching tabs or re-opening the dashboard hits memory in `< 2 ms`.

---

## 5. Security & Access Control

Per confirmed requirements, authentication is **required** across `user-web` and all EV-Boy APIs (`SecurityConfig` keeps only `/auth/login`, `/auth/register`, `/auth/token`, `/auth/refresh`, `/auth/password/reset` public via `@PermitAll`, and `/admin/**` restricted to `ADMIN`).
- Predefined staff/admin accounts (`root` via `RootUserRunner` + predefined `icharge_admin` / `icharge_staff` via `PredefinedUserRunner`) are bootstrapped idempotently at startup from environment-backed properties.
- Read endpoints (`/spots/**`, `/analytics/**`, `/ha-zones`, `/scrapes`, `/scrapes/latest`) require any authenticated `USER` or `ADMIN`.
- Mutating endpoints (`POST /scrapes/trigger`, `POST/PUT/DELETE /ha-zones/**`) require `ADMIN`.
