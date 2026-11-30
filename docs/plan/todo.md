# 📋 Frontend Implementation Todo List

> **Project:** EV-Boy Data Collector - Frontend
> **Stack:** React 18, TypeScript, Vite, Deck.gl, Tailwind CSS, PWA

## Phase 1: Foundation (Current)
- [x] Analyze Backend endpoints and architecture.
- [x] Draft UI/UX concepts and 3D map strategy.
- [ ] Scaffold Vite React + TS app in `frontend/`.
- [ ] Install core dependencies (Deck.gl, React Router, Tailwind, Recharts).
- [ ] Configure Tailwind CSS & Vite PWA plugin.

## Phase 2: API & State Management
- [x] Define TypeScript Interfaces matching Backend DTOs (`SpotAvgUsageGeoRangeResponseDTOV1`, etc.).
- [x] Create Axios/Fetch API client (`src/api/client.ts`).
- [x] Implement data fetching hooks (e.g., `useGeoRangeSpots`, `useSpotDetails`).

## Phase 3: The 3D Heatmap (Deck.gl)
- [x] Setup base Mapbox / React-Map-GL component.
- [x] Implement `ColumnLayer` or `HexagonLayer` for rendering EV spots.
- [x] Map Z-axis (height) to `avgUsageByDaily` and color scale to utilization percentage.

## Phase 4: UI Overlays & Controls
- [x] Build Time Slider component (play/pause, scrub through times).
- [x] Build Glassmorphism Search/Filter Bar.
- [x] Build Spot Detail Bottom Sheet / Side Panel (showing Recharts trend lines).

## Phase 5: Polish & PWA
- [x] Make layout mobile-responsive (edge-to-edge).
- [x] Generate PWA icons and manifest.
- [x] Test offline fallbacks / caching for static assets.
