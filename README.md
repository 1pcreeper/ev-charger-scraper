# EV-Boy Data Collector (v003)

Redesigned EV-Boy charging analytics platform built on the `1pcreeper/domain` architecture.

## Components

1. **`backend/domain-service`** (Java 23, Spring Boot 3.5.7, PostgreSQL + PostGIS, Liquibase, OpenFeign, Caffeine)
   - Owns `evboy_db`, authentication (JWT + HttpOnly cookies), 15-minute scraping orchestration (`EvBoyScrapeRunner` + `EvBoyScrapeSchedulerWorker`), batch ingestion, hourly rollups (`ev_boy_spot_hourly_stats`), and REST APIs (`/api/v1/...`).
2. **`backend/scraper-service`** (Python, Flask, Selenium)
   - Stateless scraping proxy (`GET /health`, `POST /api/v1/scrape/ev-boy`) running headless Chrome with an isolated temp profile. Does not connect to PostgreSQL directly.
3. **`frontend/user-web`** (React 19, Vite, TypeScript, Deck.gl, Mapbox, Recharts, Tailwind CSS)
   - Login-gated 3D utilization heatmap, HA Zone spatial scanner, searchable carpark lookup, and 24-hour daily usage per hour flow charts with CSV export.

## Quick Start

### 1. Start PostgreSQL + PostGIS (`evboy_db`)
```bash
docker compose up -d
```

### 2. Start `backend/scraper-service`
```bash
cd backend/scraper-service
python -m venv .venv
.venv\Scripts\activate  # or source .venv/bin/activate
pip install -r requirements.txt
python wsgi.py
```

### 3. Start `backend/domain-service`
Copy `.env.dev` (or configure env vars from `.env.example`) and run:
```bash
cd backend/domain-service
./mvnw spring-boot:run
```
Predefined local dev accounts (from `.env.dev`):
- `root` / `root` (`ADMIN`)
- `icharge_admin` / `IchargeAdmin1` (`ADMIN`, `USER`)
- `icharge_staff` / `IchargeStaff1` (`USER`)
- `icharge_boss` / `IchargeBoss1` (`USER`)

### 4. Start `frontend/user-web`
```bash
cd frontend/user-web
npm install
npm run dev
```
