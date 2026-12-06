# `frontend/user-web` — UI/UX & Flow Chart Redesign Plan

> **Location:** `E:\I-Charge\Project\001_EV-Boy Data Collector\code\v003\ev-charger-scraper\frontend\user-web`
> **Reference:** `v002/ev-charger-scraper/frontend` (React 19 + Vite + TypeScript + Deck.gl + Mapbox + Recharts + Tailwind CSS v4)

---

## 1. What Worked Well in `v002` (Keep)

- **3D WebGL Map (`Deck.gl` + `Mapbox`):** `HexagonLayer` + `ScatterplotLayer` + `TextLayer` with toggleable metric (`Charging kW` vs `Chargers in use`), spot pin visibility toggle, and custom map-pin picker.
- **Glassmorphism Floating Controls:** Clean dark-slate HUD, timeline scrubber, HA Zone blue highlighting & label overlay, and error toast.
- **Two-Stage Spot Detail Inspection:** Spot summary -> hardware tier cards -> tier-specific utilization chart.

---

## 2. What Needs Fixing & Upgrading in `v003`

1. **Remove Async Task-Polling Complexity:**
   - Replace `POST .../async` + 2-second `/task/{id}` polling + `DashboardModal` "Task History" table with direct, sub-50ms synchronous `GET` calls backed by `ev_boy_spot_hourly_stats`.
   - Keep IndexedDB (`idb`) purely as an optional fast offline snapshot cache for the user's last viewed dataset (or remove if unnecessary).
2. **First-Class "24-Hour Daily Usage Per Hour Flow Chart" (Option A — Confirmed):**
   - In `SpotDetailPanel` (matching and upgrading `v002`'s Stage 1 & Stage 2 flow charts):
     - **24-Hour Daily Usage Per Hour Profile (`00:00` to `23:00` HKT):**
       - Averages utilization `%`, chargers in use, and charging kW for each hour `00..23` across the selected `[startTime, endTime]` date range.
       - Supports **Day Type Filter** (`All Days`, `Weekdays`, `Weekends`) and **Metric Toggle** (`Charging kW`, `Chargers in use`, `Utilization %`), broken down by charger tier (`50kW 快充`, `7kW 中速`, etc.).
       - Stage 2 hardware group cards let the user drill down into a specific `powerKw` / `chargerType` tier's 24-hour flow chart (`00:00`–`23:00`).
     - **One-Click CSV Export:**
       - Downloads the spot's 24-hour daily usage per hour data (`GET /api/v1/spots/{spotId}/usage/hourly-profile/export`).
     - Map timeline scrubber continues to support both `Daily` (`YYYYMMDD`) and `Hourly` (`YYYYMMDDHH`) resolution via `/spots/nearby` and `/spots/ha-nearby`.
3. **Fix Hourly Snapshot Matching Bug in Hardware Cards:**
   - `v002` compared `YYYYMMDD` against `YYYYMMDDHH` (`SpotDetailPanel.tsx:124`).
   - `v003` passes normalized HKT `hourBucket` (`YYYY-MM-DDTHH:00`) or `date` consistently between the map timeline scrubber and `SpotDetailPanel`, and displays exact scrape snapshots for that hour/day cleanly.
4. **Replace Raw Numeric `spotId` Input with Searchable Spot Picker:**
   - `SidebarNav`'s "Single Spot Lookup" used a raw `<input type="text" placeholder="e.g. 154">`.
   - `v003` uses `GET /api/v1/spots?q=...` (debounced autocomplete) so users can search by carpark name (e.g. `"兆康"`, `"韶關街"`, `"啟德"`) or address!
5. **Load HA Zones & Scrape Status from Backend:**
   - Fetch the 27 HA zones from `GET /api/v1/ha-zones` instead of hardcoding `haZones.ts`.
   - Display "Last Scraped: HH:mm (X spots)" badge in the top bar from `GET /api/v1/scrapes/latest`, and show scrape run history in a clean "Scraper Status" drawer instead of the old task-history table.
6. **Authentication Support (Conditional on Security Decision):**
   - Integrate `/auth/login`, `/auth/session`, `/auth/logout` with `axios` `withCredentials: true` (matching `domain`'s HttpOnly cookie auth) if login is enabled.

---

## 3. Target Frontend Structure (`frontend/user-web`)

```text
frontend/user-web/
├── .env.example                       # VITE_API_URL=http://localhost:8080/api/v1, VITE_MAPBOX_TOKEN=
├── package.json
├── vite.config.ts
└── src/
    ├── api/
    │   ├── client.ts                  # Axios instance (withCredentials, APIBaseResponse<T> unwrap)
    │   ├── spotsApi.ts
    │   ├── usageApi.ts
    │   ├── haZonesApi.ts
    │   ├── scrapesApi.ts
    │   └── authApi.ts                 # (if auth enabled)
    ├── components/
    │   ├── charts/
    │   │   ├── HourlyFlowChart.tsx    # 24h average daily flow chart + peak summary cards
    │   │   ├── HourlyTimelineChart.tsx# Continuous hourly/daily timeline chart
    │   │   └── UsageMetricSwitch.tsx
    │   ├── map/
    │   │   └── Heatmap3D.tsx
    │   └── ui/
    │       ├── SidebarNav.tsx         # Scraper status/trigger, Geo search, HA scan, Spot search autocomplete
    │       ├── SpotDetailPanel.tsx    # Tabs: 24h Flow Profile | Timeline | Hardware Breakdown
    │       ├── ScrapeHistoryModal.tsx # Recent 15-min scrape runs + status
    │       └── TimeScrubberBar.tsx    # Extracted from MapDashboard for cleaner maintainability
    ├── hooks/
    ├── pages/
    │   └── MapDashboard.tsx
    ├── types/
    │   └── api.ts
    └── utils/
```
