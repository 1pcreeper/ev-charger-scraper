# 🚗 EV-Boy Data Collector — Frontend Architecture & UI/UX Plan

> **Status:** Draft / Ideation
> **Stack:** React 18, TypeScript, Vite, React Router DOM, PWA (vite-plugin-pwa)
> **Target Visualization:** 3D Heatmap & Geospatial Data

## 1. Core Objectives
The backend (FastAPI) collects EV charger states sequentially. The goal of this frontend is to visualize this "big data" to show charging station utilization, power draw, and availability patterns over time. The key feature is a **3D Heatmap** to make dense data immediately intuitive.

## 2. API Integration Points (Based on FastAPI backend)
From analyzing the existing `SpotController` and `PowerController`:
- `POST /spot/ev-boy/geo-range`: **Primary Heatmap Feed**. We will send `long`, `lat`, `radiusMeters`, and time bounds to get a list of spots and their average usages (`avgUsageByDaily`).
- `POST /spot/ev-boy/avg`: **Detail View**. When clicking a specific charging spot on the map, we fetch detailed historical usage.
- `POST /power/ev-boy/spot`: **Power Analytics**. Use this to show power usage trends (e.g., peak load times).

## 3. UI/UX Design & 3D Heatmap Concepts

### A. The 3D Heatmap (The "Wow" Factor)
Instead of a flat 2D density map, a 3D visualization uses the Z-axis (height) and color to represent different metrics:
- **X/Y Axes:** Geographic coordinates (Longitude / Latitude).
- **Z-Axis (Height):** Average Utilization / Power Usage (`avgUsageByDaily`). Higher bars = more heavily used chargers.
- **Color Scale:** Green (Available/Low Usage) 🟩 → Yellow (Moderate) 🟨 → Red (High/Peak Load) 🟥.
- **Time Slider:** A crucial UX element. A playback slider at the bottom of the screen to scrub through `startTime` to `endTime`, watching the 3D bars grow and shrink based on the time of day.

**Library Recommendations:**
- **Deck.gl + Mapbox GL JS:** (Highly Recommended) Uber's `deck.gl` is built for exactly this — rendering massive 3D geospatial datasets with WebGL. The `HexagonLayer` or `ColumnLayer` will map our `SpotAvgUsageGeoRangeResponseDTOV1` perfectly into 3D columns.

### B. Application Layout (PWA Mobile-First + Desktop Dashboard)
1. **Main Map View (Full Screen):** 
   - The 3D map takes up the entire background.
   - Floating glassmorphism search bar (by region/district).
2. **Bottom Sheet (Mobile) / Side Panel (Desktop):**
   - **Spot Details:** Clicking a 3D column slides up a panel showing `spotName`, exact `avgUsageByDaily` charts (using Recharts or Chart.js), and historical trends.
3. **Time Control Overlay:**
   - Play/Pause button and a draggable timeline slider to scrub through the collected interval data.
4. **Data Controls Overlay:**
   - Toggles to switch the Z-axis metric: "Usage %" vs "Power Draw".

## 4. Technical Stack & Project Setup

```bash
# Proposed initialization
npm create vite@latest ev-charger-frontend -- --template react-ts
npm install react-router-dom
npm install @deck.gl/react @deck.gl/layers @deck.gl/geo-layers mapbox-gl
npm install recharts tailwindcss # For UI and standard charts
npm install vite-plugin-pwa # For Progressive Web App capabilities
```

### Routing Structure (`ReactRouterDOM`)
- `/` - **Live Map:** The default 3D heatmap view.
- `/analytics` - **Dashboard:** Traditional 2D charts and data tables for power usage and business reporting.
- `/settings` - **Config:** Scraper manual triggers (calling `/scraper/ev-boy/once`) and data sync settings.

## 5. Next Steps
1. Approve this layout and stack (specifically `deck.gl` for the 3D map).
2. I can run the `vite` initialization and set up the boilerplate in `code/v002/ev-charger-frontend`.
3. Scaffold the API client to bind to the existing FastAPI DTOs.
