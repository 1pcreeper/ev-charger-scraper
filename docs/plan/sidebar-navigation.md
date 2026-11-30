# 🧭 Sidebar Navigation & Map Interactions Plan

> **Goal:** Create a versatile Left-Side Drawer (Sidebar) that acts as the main command center, housing forms to trigger specific backend endpoints.

## 1. UI/UX Layout
- **The Drawer:** A hidden-by-default sliding panel on the left (`-translate-x-full`). Toggled via a hamburger menu `≡` in the top left.
- **Glassmorphism Theme:** Matches the dark, frosted-glass aesthetic of the Time Scrubber and Spot Detail Panel.
- **Form State Management:** The sidebar will contain an accordion or tab system. When an option is clicked, it expands to show the required input fields.

## 2. Navigation Options & Mappings

### Option A: ⚡ Scrap EV-Boy Now
- **Endpoint:** `POST /scraper/ev-boy/once`
- **UI:** A simple confirmation button ("Run Scraper").
- **Action:** Triggers the backend Selenium process. Shows a loading spinner and a success toast when finished.

### Option B: 📍 Find Average Usage of Spot
- **Endpoint:** `POST /spot/ev-boy/avg`
- **UI Inputs:** 
  - `spotId` (Number input)
  - `startTime` (Date/Time picker)
  - `endTime` (Date/Time picker)
- **Action:** Fetches the single spot's data, flies the map camera to its coordinates, and automatically opens the 24H Recharts side-panel.

### Option C: 🌐 Find Average Usage of Spots by Geom
- **Endpoint:** `POST /spot/ev-boy/avg/geo-range`
- **UI Inputs:**
  - `longitude` & `latitude` (Number inputs, OR a "Drop Pin on Map" button).
  - `radiusMeters` (Slider: 1km to 50km).
  - `startTime` & `endTime`.
- **Action:** Fetches all spots within the radius. Updates the 3D Deck.gl columns.

### Option D: 🏥 HA Nearby (Hospital Authority? / Housing Authority?)
- **Endpoint:** Uses `POST /spot/ev-boy/avg/geo-range` (or a dedicated new endpoint).
- **Goal:** Compare the query against the "27 zones of spot". 
- **UI Inputs:** 
  - Target radius.
- **Action:** 
  - Adds a specific "Flag" UI (maybe an icon floating above the 3D column) for spots identified as "HA".
  - A summary card pops up detailing *which* nearby spots were found within the 27 zones.

## 3. Implementation Steps
1. **Component Scaffold:** Build `SidebarNav.tsx` and integrate it into `MapDashboard.tsx`.
2. **Global State Context:** Create a React Context or Zustand store to manage the form inputs so the Map can read the `lat/lng/radius` dynamically.
3. **Map Interactivity:** Implement a "Dropping Pin" mode in `Heatmap3D.tsx` where clicking the map updates the Latitude/Longitude form inputs in the sidebar.
4. **HA Nearby Logic:** Implement the parsing logic to flag the "27 zones" in the UI.

## 4. Open Questions for the Developer
1. **What does "HA" stand for?** (Housing Authority? Hospital Authority?) Are the "27 zones" already defined in the database, or do we need to hardcode a list of these zones in the frontend?
2. **Is there a new Endpoint for HA?** Right now, the backend has `POST /spot/ev-boy/avg/geo-range` which returns spots. Should the frontend handle filtering these spots into the "27 zones", or will the backend be updated to return a `zoneFlag` inside the DTO?
