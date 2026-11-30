import { useState } from 'react';
import Heatmap3D from '../components/map/Heatmap3D';
import SpotDetailPanel from '../components/ui/SpotDetailPanel';
import DashboardModal from '../components/ui/DashboardModal';
import { useGeoRangeSpots } from '../hooks/useGeoRangeSpots';
import type { SpotAvgUsageDTOV1 } from '../types/api';
import { Activity, LayoutDashboard, AlertCircle, X } from 'lucide-react';
import { saveHistory } from '../utils/db';

export default function MapDashboard() {
  const { data, setData, loading, error, setError, fetchSpots } = useGeoRangeSpots();
  const [timeIndex, setTimeIndex] = useState(12);
  const [selectedSpot, setSelectedSpot] = useState<SpotAvgUsageDTOV1 | null>(null);
  
  // Dashboard Modal State
  const [isDashboardOpen, setIsDashboardOpen] = useState(true); // Open by default initially

  // Handler for Live Fetch
  const handleFetchLive = async () => {
    const yesterday = new Date();
    yesterday.setDate(yesterday.getDate() - 1);
    const today = new Date();
    
    const result = await fetchSpots({
      long: 114.1694,
      lat: 22.3193,
      radiusMeters: 50000,
      startTime: yesterday.toISOString(),
      endTime: today.toISOString()
    });

    if (result.success && result.data) {
      // Save successfully fetched data to IndexedDB
      await saveHistory('latest-geo', result.data);
    }
  };

  // Handler for Loading Cached History
  const handleLoadHistory = (cachedData: any[]) => {
    setData(cachedData);
    setError(null);
  };

  const hours = Array.from({ length: 24 }, (_, i) => `${i.toString().padStart(2, '0')}:00`);
  const selectedTime = hours[timeIndex];

  return (
    <div className="h-screen w-screen overflow-hidden bg-neutral-950 flex flex-col font-sans">
      {/* Top Nav */}
      <header className="absolute top-0 z-10 w-full p-4 flex justify-between items-center pointer-events-none">
        <div className="flex items-center gap-4 pointer-events-auto">
          {/* Dashboard Button */}
          <button 
            onClick={() => setIsDashboardOpen(true)}
            className="flex items-center justify-center p-3 bg-neutral-900/90 hover:bg-neutral-800 border border-neutral-700 backdrop-blur-md rounded-xl text-white shadow-lg transition-all hover:scale-105 active:scale-95"
            title="Open Data Dashboard"
          >
            <LayoutDashboard size={24} className="text-ev-green" />
          </button>
          
          <h1 className="text-2xl font-bold text-white drop-shadow-md flex items-center gap-2">
            EV-Boy Heatmap
          </h1>
        </div>
        
        <div className="flex gap-4 pointer-events-auto">
          {loading && (
            <span className="flex items-center gap-2 bg-neutral-900/80 px-4 py-2 rounded-full border border-neutral-700 text-ev-green text-sm font-medium shadow-lg backdrop-blur animate-pulse">
              <Activity size={16} /> Syncing...
            </span>
          )}
        </div>
      </header>

      {/* Error Toast */}
      {error && (
        <div className="absolute top-20 right-4 z-50 bg-red-500/90 backdrop-blur-md text-white px-4 py-3 rounded-lg shadow-2xl flex items-center gap-3 animate-in slide-in-from-top-4 border border-red-400">
          <AlertCircle size={20} />
          <div>
            <h4 className="font-bold text-sm">Connection Failed</h4>
            <p className="text-xs opacity-90">{error}</p>
          </div>
          <button onClick={() => setError(null)} className="ml-2 hover:bg-red-600 p-1 rounded transition">
            <X size={16} />
          </button>
        </div>
      )}

      {/* 3D Map */}
      <div className="flex-1 relative">
        <Heatmap3D 
          data={data} 
          selectedTime={selectedTime} 
          onSpotSelect={setSelectedSpot} 
        />
      </div>

      {/* Spot Detail Side Panel */}
      <SpotDetailPanel 
        spot={selectedSpot} 
        onClose={() => setSelectedSpot(null)} 
      />

      {/* Dashboard Selection Modal */}
      <DashboardModal 
        isOpen={isDashboardOpen} 
        onClose={() => setIsDashboardOpen(false)} 
        onFetchLive={handleFetchLive}
        onLoadHistory={handleLoadHistory}
      />

      {/* Time Scrubber */}
      <div className={`absolute bottom-10 left-1/2 -translate-x-1/2 w-full max-w-md bg-neutral-900/80 backdrop-blur-xl border border-neutral-700/50 p-5 rounded-2xl z-10 shadow-2xl text-white transition-opacity ${selectedSpot || isDashboardOpen ? 'opacity-0 pointer-events-none' : 'opacity-100'}`}>
        <div className="flex justify-between items-center mb-3">
          <span className="text-sm font-medium text-neutral-400 tracking-wide uppercase">Time of Day</span>
          <span className="text-2xl font-bold text-ev-green tracking-tight">{selectedTime}</span>
        </div>
        <input 
          type="range" 
          min={0} 
          max={23} 
          value={timeIndex} 
          onChange={(e) => setTimeIndex(Number(e.target.value))}
          className="w-full h-1.5 bg-neutral-800 rounded-lg appearance-none cursor-pointer accent-ev-green outline-none"
        />
        <div className="flex justify-between mt-2 text-[10px] font-bold text-neutral-500 tracking-widest">
          <span>00:00</span>
          <span>12:00</span>
          <span>23:00</span>
        </div>
      </div>
    </div>
  );
}
