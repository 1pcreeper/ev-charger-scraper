import { useState, useMemo } from 'react';
import Heatmap3D from '../components/map/Heatmap3D';
import SpotDetailPanel from '../components/ui/SpotDetailPanel';
import DashboardModal from '../components/ui/DashboardModal';
import SidebarNav from '../components/ui/SidebarNav';
import { useGeoRangeSpots } from '../hooks/useGeoRangeSpots';
import { useSingleSpot } from '../hooks/useSingleSpot';
import type { SpotAvgUsageDTOV1, SpotAvgUsageGeoRangeRequestDTOV1 } from '../types/api';
import { Activity, LayoutDashboard, AlertCircle, X, Menu } from 'lucide-react';
import { saveHistory } from '../utils/db';
import { HA_ZONES, getDistance } from '../config/haZones';

export default function MapDashboard() {
  const { data, setData, loading, error, setError, fetchSpots, taskStatus } = useGeoRangeSpots();
  const { fetchSingleSpot, loading: loadingSingle, error: errorSingle, setError: setErrorSingle } = useSingleSpot();
  
  const [timeIndex, setTimeIndex] = useState(12);
  const [selectedSpot, setSelectedSpot] = useState<SpotAvgUsageDTOV1 | null>(null);
  
  // Modals / Drawers
  const [isDashboardOpen, setIsDashboardOpen] = useState(true);
  const [isSidebarOpen, setIsSidebarOpen] = useState(false);

  // Map Picking State
  const [isMapPicking, setIsMapPicking] = useState(false);
  const [pickedCoords, setPickedCoords] = useState<{lat: number, long: number} | null>(null);

  // HA State
  const [showHA, setShowHA] = useState(false);

  const handleGeoFetch = async (request: SpotAvgUsageGeoRangeRequestDTOV1, isHA: boolean) => {
    setShowHA(isHA); // Toggle HA UI badging
    setIsSidebarOpen(false); // Close sidebar to see map
    
    const result = await fetchSpots(request);
    if (result.success && result.data) {
      await saveHistory('latest-geo', result.data);
    }
  };

  const handleSingleSpotFetch = async (spotId: number) => {
    const yesterday = new Date();
    yesterday.setDate(yesterday.getDate() - 1);
    const today = new Date();

    const spot = await fetchSingleSpot({
      spotId,
      startTime: yesterday.toISOString(),
      endTime: today.toISOString()
    });

    if (spot) {
      // Force Map to focus on it (In a real app, pass state to DeckGL initialViewState)
      setData([spot]); 
      setSelectedSpot(spot);
      setIsSidebarOpen(false);
    }
  };

  // Map Click Handler for Dropping Pin
  const handleMapClick = (lat: number, long: number) => {
    if (isMapPicking) {
      setPickedCoords({ lat, long });
      setIsMapPicking(false);
      setIsSidebarOpen(true); // Pop sidebar back open automatically
    }
  };

  // Derive HA Spots for UI
  const haSpots = data.filter(spot => {
    if (!showHA) return false;
    // Check if this spot is within 500m of any of the 27 HA zones
    return HA_ZONES.some(zone => getDistance(spot.lat, spot.long, zone.lat, zone.long) < 500);
  });

  // Dynamically calculate available time keys from the data
  const availableTimes = useMemo(() => {
    if (!data || data.length === 0) {
      return Array.from({ length: 24 }, (_, i) => `${i.toString().padStart(2, '0')}:00`);
    }
    // Extract all keys from the first spot's avgUsageByDaily
    const keys = Object.keys(data[0].avgUsageByDaily).sort();
    return keys.length > 0 ? keys : Array.from({ length: 24 }, (_, i) => `${i.toString().padStart(2, '0')}:00`);
  }, [data]);

  // Ensure timeIndex doesn't exceed bounds when data changes
  const currentTimeIndex = Math.min(timeIndex, availableTimes.length - 1);
  const selectedTime = availableTimes[currentTimeIndex];

  return (
    <div className="h-screen w-screen overflow-hidden bg-neutral-950 flex flex-col font-sans">
      
      {/* Top Nav */}
      <header className="absolute top-0 z-10 w-full p-4 flex justify-between items-center pointer-events-none">
        <div className="flex items-center gap-4 pointer-events-auto">
          {/* Hamburger Menu (Sidebar) */}
          <button 
            onClick={() => setIsSidebarOpen(!isSidebarOpen)}
            className="flex items-center justify-center p-3 bg-neutral-900/90 hover:bg-neutral-800 border border-neutral-700 backdrop-blur-md rounded-xl text-white shadow-lg transition-all active:scale-95"
          >
            <Menu size={24} />
          </button>

          {/* Dashboard Button */}
          <button 
            onClick={() => setIsDashboardOpen(true)}
            className="flex items-center justify-center p-3 bg-neutral-900/90 hover:bg-neutral-800 border border-neutral-700 backdrop-blur-md rounded-xl text-white shadow-lg transition-all active:scale-95"
            title="Open Data Dashboard"
          >
            <LayoutDashboard size={24} className="text-ev-green" />
          </button>
          
          <h1 className="text-2xl font-bold text-white drop-shadow-md hidden sm:flex items-center gap-2">
            EV-Boy Map
          </h1>
        </div>
        
        <div className="flex gap-4 pointer-events-auto">
          {(loading || loadingSingle) && (
            <span className="flex items-center gap-2 bg-neutral-900/80 px-4 py-2 rounded-full border border-neutral-700 text-ev-green text-sm font-medium shadow-lg backdrop-blur animate-pulse">
              <Activity size={16} /> {taskStatus || 'Syncing...'}
            </span>
          )}
        </div>
      </header>

      {/* HA Stats Summary Overlay */}
      {showHA && !loading && haSpots.length > 0 && (
        <div className="absolute top-24 left-1/2 -translate-x-1/2 z-10 bg-blue-900/80 backdrop-blur border border-blue-500 text-white px-6 py-2 rounded-full shadow-lg animate-in slide-in-from-top-4">
          <p className="font-bold text-sm tracking-wide">
            🏥 Found <span className="text-blue-300">{haSpots.length}</span> EV spots near HA Zones
          </p>
        </div>
      )}

      {/* Errors */}
      {(error || errorSingle) && (
        <div className="absolute top-20 right-4 z-50 bg-red-500/90 backdrop-blur-md text-white px-4 py-3 rounded-lg shadow-2xl flex items-center gap-3">
          <AlertCircle size={20} />
          <div>
            <h4 className="font-bold text-sm">Error</h4>
            <p className="text-xs opacity-90">{error || errorSingle}</p>
          </div>
          <button onClick={() => { setError(null); setErrorSingle(null); }} className="ml-2 hover:bg-red-600 p-1 rounded transition">
            <X size={16} />
          </button>
        </div>
      )}

      {/* 3D Map */}
      <div className={`flex-1 relative transition-all ${isMapPicking ? 'cursor-crosshair' : ''}`}>
        {isMapPicking && (
          <div className="absolute top-20 left-1/2 -translate-x-1/2 z-10 bg-ev-yellow text-black font-bold px-6 py-2 rounded-full shadow-xl animate-pulse pointer-events-none">
            📍 Click anywhere on the map to drop a pin
          </div>
        )}
        <Heatmap3D 
          data={data} 
          selectedTime={selectedTime} 
          onSpotSelect={setSelectedSpot}
          onMapClick={handleMapClick}
          haSpotIds={showHA ? haSpots.map(s => s.spotId) : []}
          pickedCoords={pickedCoords}
        />
      </div>

      {/* Sidebars & Panels */}
      <SidebarNav 
        isOpen={isSidebarOpen} 
        onClose={() => setIsSidebarOpen(false)}
        onGeoFetch={handleGeoFetch}
        onSingleSpotFetch={handleSingleSpotFetch}
        isMapPicking={isMapPicking}
        setIsMapPicking={setIsMapPicking}
        pickedCoords={pickedCoords}
      />

      <SpotDetailPanel 
        spot={selectedSpot} 
        onClose={() => setSelectedSpot(null)} 
      />

      <DashboardModal 
        isOpen={isDashboardOpen} 
        onClose={() => setIsDashboardOpen(false)} 
        onFetchLive={() => {
          // Re-trigger the geo fetch with whatever is in the state (default HK)
          const yesterday = new Date(); yesterday.setDate(yesterday.getDate() - 1);
          fetchSpots({
            long: 114.1694, lat: 22.3193, radiusMeters: 50000,
            startTime: yesterday.toISOString(), endTime: new Date().toISOString()
          });
        }}
        onLoadHistory={(cachedData) => {
          setData(cachedData);
          setError(null);
        }}
      />

      {/* Time Scrubber */}
      <div className={`absolute bottom-10 left-1/2 -translate-x-1/2 w-full max-w-md bg-neutral-900/80 backdrop-blur-xl border border-neutral-700/50 p-5 rounded-2xl z-10 shadow-2xl text-white transition-opacity ${selectedSpot || isDashboardOpen ? 'opacity-0 pointer-events-none' : 'opacity-100'}`}>
        <div className="flex justify-between items-center mb-3">
          <span className="text-sm font-medium text-neutral-400 tracking-wide uppercase">Time of Day</span>
          <span className="text-2xl font-bold text-ev-green tracking-tight">{selectedTime}</span>
        </div>
        <input 
          type="range" min={0} max={availableTimes.length - 1} value={currentTimeIndex} 
          onChange={(e) => setTimeIndex(Number(e.target.value))}
          className="w-full h-1.5 bg-neutral-800 rounded-lg appearance-none cursor-pointer accent-ev-green outline-none"
        />
        <div className="flex justify-between mt-2 text-[10px] font-bold text-neutral-500 tracking-widest">
          <span>{availableTimes[0]}</span>
          <span>{availableTimes[Math.floor(availableTimes.length / 2)]}</span>
          <span>{availableTimes[availableTimes.length - 1]}</span>
        </div>
      </div>
    </div>
  );
}
