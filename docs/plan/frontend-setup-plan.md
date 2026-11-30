# 🛠️ Frontend Setup & Directory Plan

## 1. Tech Stack Details
- **Build Tool:** Vite (Super fast HMR).
- **Framework:** React 18 + TypeScript.
- **Styling:** Tailwind CSS (v4 or v3 via PostCSS) + Lucide React (Icons).
- **Maps / 3D:** `deck.gl` (Data visualization) + `react-map-gl` (Mapbox base map wrapper).
- **Charts:** `recharts` (for 2D historical data lines in detail panels).
- **Routing:** `react-router-dom` v6.
- **PWA:** `vite-plugin-pwa`.

## 2. Proposed Directory Structure (`frontend/src/`)
```text
src/
├── api/             # API client, Axios instance, fetchers
├── assets/          # Images, PWA icons, global CSS
├── components/
│   ├── map/         # Deck.gl layers, Mapbox base, Map controls
│   ├── ui/          # Reusable Tailwind components (buttons, sliders, bottom sheets)
│   └── charts/      # Recharts wrappers for spot details
├── hooks/           # Custom React hooks (useSpotData, useTimeSlider)
├── layouts/         # MainAppLayout (Full screen map with overlays)
├── pages/           # Route components (MapDashboard, Settings)
├── types/           # TS Interfaces (mirrored from FastAPI DTOs)
└── utils/           # Formatters, color scales, geo-math
```

## 3. Mapbox Token Requirement
To render the base map under our 3D columns, we will need a free Mapbox Access Token. 
- *Action item:* Create an `.env` file in the frontend with `VITE_MAPBOX_TOKEN=your_token_here`.
