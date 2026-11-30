# ⚡ Async Backend & UI Optimization Plan

> **Goal:** Support dynamic Time of Day ranges, implement Async Task queues for heavy DB calculations (storing to JSONB), and refine UI inputs.

## 1. Database & Async Task Architecture (Backend)
Calculating large geo-radius usage over hundreds of spots and thousands of snapshots synchronously will cause the FastAPI endpoint to time out.
**Solution: Asynchronous Task Polling Pattern**

### Database Schema Updates
Add a new SQLAlchemy model `EvBoyTask`:
- `id`: UUID / Integer (Primary Key)
- `status`: Enum (PENDING, PROCESSING, DONE, FAILED)
- `task_type`: String (e.g., "GEO_RANGE_USAGE")
- `request_params`: JSONB (Stores the original request payload)
- `result_data`: JSONB (Stores the `SpotAvgUsagesGeoRangeResponseDTOV1` payload when done)
- `created_at` / `updated_at`: Timestamps

### FastAPI Flow
1. **POST** `/spot/ev-boy/avg/geo-range/async` (New Endpoint):
   - Accepts the `radiusMeters`, `lat`, `long`, `startTime`, `endTime`.
   - Creates an `EvBoyTask` row in `PENDING` state.
   - Spins up a background task (`fastapi.BackgroundTasks` or `asyncio.create_task`) to run the calculation.
   - Returns `{ taskId: "uuid", status: "PENDING" }` immediately to the frontend.
2. **Background Thread**:
   - Updates status to `PROCESSING`.
   - Executes the heavy `find_by_geom_range` and snapshot aggregations.
   - Converts the result to JSON and updates the `EvBoyTask.result_data` (JSONB field).
   - Sets status to `DONE`.
3. **GET** `/spot/ev-boy/task/{task_id}`:
   - Frontend polls this endpoint every 2 seconds.
   - If `DONE`, it returns the JSONB result to the frontend.

## 2. Frontend UI Refinements

### A. Dynamic "Time of Day" Scrubber
- Add `startTime` and `endTime` date/time pickers in the SidebarNav for the Geo-Range searches.
- Modify the Time Scrubber component in `MapDashboard`. Instead of hardcoding `00:00` to `23:00`, it will extract the keys from the fetched `avgUsageByDaily` JSON payload, sort them, and make the slider length dynamic based on the actual fetched time bounds.

### B. Radius Slider & Number Input (Meters)
- Update `SidebarNav.tsx`: Change the radius display from `(radius/1000) km` back to `meters` as requested.
- Add a `<input type="number">` right next to the range slider so users can precisely type `2500` instead of dragging.
- Duplicate this Radius control into the "HA Nearby" accordion so it behaves identically to the standard Geo-Range search.

### C. IndexedDB & Task Resumption
- When the frontend gets the completed JSONB from the polling endpoint, it stores it in `IndexedDB`.
- If the user leaves the page while a task is `PROCESSING`, we can store the `taskId` in `localStorage`. On reload, the frontend can check `localStorage` and resume polling the backend for that task!

## Next Steps
1. Write the SQLAlchemy migration for `EvBoyTask`.
2. Refactor `SpotService` to support the background background task execution.
3. Update `SidebarNav.tsx` and `MapDashboard.tsx` to handle polling, dynamic timelines, and explicit meter inputs.
