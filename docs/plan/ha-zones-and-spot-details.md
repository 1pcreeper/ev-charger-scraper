# 🏥 HA Zones & ⚡ Spot Charger Details Drill-Down Plan

> **Goal:** Automate the 27 HA Zones search without map pins, and upgrade the Right Side Menu (Spot Detail Panel) to show live charging counts separated by kW, with a clickable drill-down chart.

## 1. HA Nearby (Multi-Zone Geo Search)
**Current State:** Requires a dropped pin and searches one radius.
**New Flow:**
- The frontend will pass the hardcoded list of 27 HA Zones and the `radius` to the backend.
- We will create a new Async Backend Task type: `HA_ZONES_USAGE`.
- The backend will loop through all 27 zones, perform the `ST_DWithin` database query for each, and merge the results into one giant list (preventing duplicates).
- Each spot in the result will include a new field: `linkedZoneId` (e.g., "001_HA_屯門_兆康苑停車場") so the frontend knows exactly which HA zone it belongs to.
- The UI map will automatically highlight all these spots in Blue, without the user ever clicking the map.

## 2. Spot Details Panel (Charger-Level Drilldown)
**Current State:** The backend only returns an aggregated `avgUsageByDaily` percentage for the whole Spot. The frontend shows a single 24H line chart.
**New Flow:**
To show individual chargers categorized by Power (kW) and whether they are currently charging, we need new data.

### A. New Backend Endpoint
`POST /spot/ev-boy/spot-detail` (Synchronous, since it's just one spot, it will be fast).
**Request:** `spotId`, `startTime`, `endTime`.
**Response:**
Returns a detailed breakdown of every charger at that spot, including its snapshots:
```json
{
  "spotId": 1,
  "chargers": [
    {
      "chargerId": 101,
      "webId": "A1",
      "powerKw": 50,
      "chargerType": "CCS2",
      "history": [
         { "time": "2026-11-30T10:00:00", "isAvailable": false, "isCharging": true },
         { "time": "2026-11-30T10:15:00", "isAvailable": true, "isCharging": false }
      ]
    }
  ]
}
```

### B. Frontend UI Flow
1. **Summary View (Time-synced):** When a spot is clicked, the panel opens. It looks at the currently selected `Time of Day` from the bottom scrubber.
   - It groups chargers by `powerKw` (e.g., "50kW Chargers", "120kW Chargers").
   - It calculates how many are *currently charging* at that specific time (e.g., "50kW: 2/4 Charging").
2. **Drill-down View:** If the user clicks on the "50kW" row, the panel transforms to show the Recharts Line Chart.
   - The chart will plot the timeline from `startTime` to `endTime`, specifically tracking the usage/availability of the 50kW chargers.
   - A "Back" button allows them to return to the Summary View.

## 3. Implementation Steps
1. **Backend DTOs:** Add `SpotChargerDetailResponseDTO` and `MultiZoneGeoRequestDTO`.
2. **Backend Logic:** Refactor `SpotService` to add `execute_ha_zones_task` and `get_spot_charger_details`.
3. **Frontend API & Hook:** Add `useSpotDetail.ts`.
4. **Frontend Components:** Rewrite `SpotDetailPanel.tsx` to handle the two-step drill-down view.
5. **Frontend Sidebar:** Remove map-pin requirement for "HA Nearby" and send the 27 zones array directly.
