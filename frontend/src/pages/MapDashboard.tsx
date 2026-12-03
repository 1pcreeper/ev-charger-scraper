import { useState, useMemo, useEffect } from 'react';
import Heatmap3D from '../components/map/Heatmap3D';
import SpotDetailPanel from '../components/ui/SpotDetailPanel';
import DashboardModal from '../components/ui/DashboardModal';
import SidebarNav from '../components/ui/SidebarNav';
import { useGeoRangeSpots } from '../hooks/useGeoRangeSpots';
import { useSingleSpot } from '../hooks/useSingleSpot';
import type { SpotAvgUsageDTOV1 } from '../types/api';
import { Activity, LayoutDashboard, AlertCircle, X, Menu, Calendar, MapPin, ChevronLeft, ChevronRight } from 'lucide-react';
import { saveHistory } from '../utils/db';
const formatForInput = (d: Date) => {
  const pad = (value: number) => value.toString().padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

export default function MapDashboard() {
  const { data, setData, loading, error, setError, fetchSpots, taskStatus, checkActiveTask } = useGeoRangeSpots();
  const { fetchSingleSpot, loading: loadingSingle, error: errorSingle, setError: setErrorSingle } = useSingleSpot();
  
  useEffect(() => {
    checkActiveTask();
  }, [checkActiveTask]);
  
  const [timeIndex, setTimeIndex] = useState(0);
  const [selectedSpot, setSelectedSpot] = useState<SpotAvgUsageDTOV1 | null>(null);
  
  // Date Time Pickers
  const yesterday = new Date(); yesterday.setDate(yesterday.getDate() - 1);
  const [startTime, setStartTime] = useState(formatForInput(yesterday));
  const [endTime, setEndTime] = useState(formatForInput(new Date()));

  // Modals / Drawers
  const [isDashboardOpen, setIsDashboardOpen] = useState(true);
  const [isSidebarOpen, setIsSidebarOpen] = useState(false);

  // Sync states so they don't overlap visually
  useEffect(() => {
    if (isSidebarOpen) {
       setIsDashboardOpen(false);
    }
  }, [isSidebarOpen]);
  
  useEffect(() => {
    if (isDashboardOpen) {
       setIsSidebarOpen(false);
    }
  }, [isDashboardOpen]);

    // Map Picking State
    const [isMapPicking, setIsMapPicking] = useState(false);
    const [pickedCoords, setPickedCoords] = useState<{lat: number, long: number} | null>(null);

  // HA State
  const [showHA, setShowHA] = useState(false);

  const handleGeoFetch = async (radiusMeters: number, isHA: boolean) => {
    if (!isHA && !pickedCoords) {
      alert("Please select a coordinate on the map first (Click 'Drop Pin')");
      return;
    }

    setShowHA(isHA); // Toggle HA UI badging
    setIsSidebarOpen(false); // Close sidebar to see map
    
    // For HA, we don't need pickedCoords, so just pass zeros to bypass type issues 
    // (the hook ignores them when isHA=true)
    const result = await fetchSpots({
      long: pickedCoords?.long ?? 0,
      lat: pickedCoords?.lat ?? 0,
      radiusMeters,
      startTime,
      endTime
    }, isHA);

    if (result.success && result.data) {
      await saveHistory('latest-geo', result.data);
    }
  };

  const handleSingleSpotFetch = async (spotId: number) => {
    const spot = await fetchSingleSpot({
      spotId,
      startTime,
      endTime
    });
    if (spot) {
      setShowHA(false);
      setData([spot]);
      setSelectedSpot(spot);
      setIsSidebarOpen(false);
    }
  };

  const handleMapClick = (lat: number, long: number) => {
    if (isMapPicking) {
      setPickedCoords({ lat, long });
      setIsMapPicking(false);
      setIsSidebarOpen(true);
    }
  };

  const haSpots = showHA
    ? data.filter(spot => 'linkedZoneId' in spot)
    : [];

  const availableTimes = useMemo(() => {
    const dates = new Set<string>();
    data.forEach(spot => {
      Object.keys(spot.avgUsageByDaily).forEach(date => dates.add(date));
    });
    return dates.size > 0
      ? Array.from(dates).sort()
      : [startTime.slice(0, 10)];
  }, [data, startTime]);

  const currentTimeIndex = Math.min(timeIndex, availableTimes.length - 1);
  const selectedTime = availableTimes[currentTimeIndex];
  const moveTimeline = (direction: number) => {
    setTimeIndex(Math.min(
      Math.max(currentTimeIndex + direction, 0),
      availableTimes.length - 1
    ));
  };

  const formatSelectedTime = (isoOrTime: string) => {
    try {
      if (/^\d{8}$/.test(isoOrTime)) {
        return `${isoOrTime.slice(6, 8)}/${isoOrTime.slice(4, 6)}/${isoOrTime.slice(0, 4)}`;
      }
      if (isoOrTime.includes('T')) {
        const d = new Date(isoOrTime);
        return `${d.getDate().toString().padStart(2, '0')}/${(d.getMonth()+1).toString().padStart(2, '0')} ${d.getHours().toString().padStart(2, '0')}:${d.getMinutes().toString().padStart(2, '0')}`;
      }
      return isoOrTime;
    } catch { return isoOrTime; }
  }

  return (
    <div className="h-screen w-screen overflow-hidden bg-slate-950 flex flex-col font-sans">
      
      {/* Top Nav */}
      <header className="absolute top-0 z-10 w-full p-4 flex justify-between items-center pointer-events-none">
        <div className="flex items-center gap-4 pointer-events-auto">
          <button onClick={() => setIsSidebarOpen(!isSidebarOpen)} className="flex items-center justify-center p-3 bg-slate-900/60 hover:bg-white/10 border border-white/10 backdrop-blur-xl rounded-xl text-white shadow-lg transition-all active:scale-95">
            <Menu size={24} />
          </button>
          <button onClick={() => { setIsDashboardOpen(true); setIsSidebarOpen(false); }} className="flex items-center justify-center p-3 bg-slate-900/60 hover:bg-white/10 border border-white/10 backdrop-blur-xl rounded-xl text-white shadow-lg transition-all active:scale-95" title="Open Data Dashboard">
            <LayoutDashboard size={24} className="text-emerald-400" />
          </button>
          <button 
             onClick={() => setIsMapPicking(!isMapPicking)}
             className={`flex items-center justify-center p-3 backdrop-blur-xl rounded-xl text-white shadow-lg transition-all active:scale-95 border ${isMapPicking ? 'bg-emerald-400 text-slate-900 border-emerald-400' : 'bg-slate-900/60 hover:bg-white/10 border-white/10'}`} 
             title="Pick Custom Origin"
          >
             <MapPin size={24} />
          </button>
          <h1 className="text-2xl font-bold text-white drop-shadow-md hidden sm:flex items-center gap-2">EV-Boy Heatmap</h1>
        </div>
        
        <div className="flex gap-4 pointer-events-auto">
          {(loading || loadingSingle) && (
            <span className="flex items-center gap-2 bg-slate-900/80 px-4 py-2 rounded-full border border-white/10 text-emerald-400 text-sm font-medium shadow-lg backdrop-blur animate-pulse">
              <Activity size={16} /> {taskStatus || 'Syncing...'}
            </span>
          )}
        </div>
      </header>

      {/* HA Stats */}
      {showHA && !loading && (
        <div className="absolute top-24 left-1/2 -translate-x-1/2 z-20 bg-blue-950/90 backdrop-blur border border-blue-400 text-white px-5 py-3 rounded-xl shadow-lg pointer-events-none text-center">
          <p className="font-bold text-sm">HA zone locations: <span className="text-blue-300">blue rings and labels</span></p>
          <p className="text-xs text-blue-200 mt-1">{haSpots.length} linked charger spots • Hover a charger to see its name</p>
        </div>
      )}

      {/* Loading Overlay */}
      {taskStatus && (
        <div className="fixed inset-0 bg-slate-950/80 backdrop-blur-xl z-[100] flex flex-col items-center justify-center text-emerald-400 animate-in fade-in duration-300">
          <Activity size={64} className="animate-spin mb-6" />
          <h2 className="text-3xl font-black tracking-widest uppercase mb-2">Processing Data</h2>
          <p className="text-neutral-400 text-lg font-mono animate-pulse">{taskStatus}</p>
        </div>
      )}

      {/* Errors */}
      {(error || errorSingle) && (
        <div className="absolute top-20 right-4 z-50 bg-slate-900/60 backdrop-blur-xl border border-red-500/50 text-white px-4 py-3 rounded-lg shadow-2xl flex items-center gap-3">
          <AlertCircle size={20} className="text-red-400" />
          <div>
            <h4 className="font-bold text-sm text-red-400">Error</h4>
            <p className="text-xs opacity-90">{error || errorSingle}</p>
          </div>
          <button onClick={() => { setError(null); setErrorSingle(null); }} className="ml-2 hover:bg-white/10 p-1 rounded transition">
            <X size={16} />
          </button>
        </div>
      )}

      {/* 3D Map */}
      <div className={`flex-1 relative transition-all ${isMapPicking ? 'cursor-crosshair' : ''}`}>
        {isMapPicking && (
          <div className="absolute top-20 left-1/2 -translate-x-1/2 z-10 bg-emerald-400 text-black font-bold px-6 py-2 rounded-full shadow-xl animate-pulse pointer-events-none mt-4">
            📍 Click anywhere on the map to drop a pin
          </div>
        )}
        <Heatmap3D 
          data={data} 
          selectedTime={selectedTime} 
          onSpotSelect={setSelectedSpot}
          onMapClick={handleMapClick}
          showHA={showHA}
          haSpotIds={showHA ? haSpots.map(s => s.spotId) : []}
          pickedCoords={pickedCoords}
        />
      </div>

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
        selectedTime={selectedTime}
        startTime={startTime}
        endTime={endTime}
      />

      <DashboardModal
        isOpen={isDashboardOpen}
        onClose={() => setIsDashboardOpen(false)}
        onOpenSidebar={() => { setIsDashboardOpen(false); setIsSidebarOpen(true); }}
        onLoadHistory={(cachedData) => {
          setData(cachedData);
          setShowHA(cachedData.some(spot => 'linkedZoneId' in spot));
          setError(null);
        }}
      />

      {/* Time Scrubber overlay */}
      <div className={`absolute bottom-6 left-1/2 -translate-x-1/2 w-full max-w-xl bg-slate-900/90 backdrop-blur-xl border border-white/10 p-5 rounded-2xl z-30 shadow-2xl text-white transition-opacity ${selectedSpot || (isDashboardOpen && !isSidebarOpen) ? 'opacity-0 pointer-events-none' : 'opacity-100 pointer-events-auto'}`}>

        {/* Date Time Configuration */}
        <div className="flex gap-4 mb-5 pb-5 border-b border-white/10">
          <div className="flex-1 flex flex-col">
            <label className="text-xs text-neutral-400 font-bold mb-1.5 flex items-center gap-1 uppercase tracking-wider"><Calendar size={12}/> Start Time</label>
            <input type="datetime-local" value={startTime} onChange={e => setStartTime(e.target.value)} className="w-full bg-slate-900/50 border border-white/10 text-white p-2 rounded-lg text-sm focus:border-emerald-400 focus:outline-none transition-colors" />
          </div>
          <div className="flex-1 flex flex-col">
            <label className="text-xs text-neutral-400 font-bold mb-1.5 flex items-center gap-1 uppercase tracking-wider"><Calendar size={12}/> End Time</label>
            <input type="datetime-local" value={endTime} onChange={e => setEndTime(e.target.value)} className="w-full bg-slate-900/50 border border-white/10 text-white p-2 rounded-lg text-sm focus:border-emerald-400 focus:outline-none transition-colors" />
          </div>
        </div>

        <div className="flex justify-between items-center mb-4">
          <span className="text-xs font-bold text-neutral-400 tracking-widest uppercase">Data Timeline (By Day)</span>
          <span className="text-2xl font-black text-emerald-400 tracking-tight">{formatSelectedTime(selectedTime)}</span>
        </div>
        <div
          className="flex items-center gap-3"
          onPointerDown={(event) => event.stopPropagation()}
        >
          <button
            type="button"
            aria-label="Previous day"
            disabled={currentTimeIndex === 0}
            onClick={() => moveTimeline(-1)}
            className="p-2 rounded-lg bg-slate-800 text-white hover:bg-slate-700 disabled:opacity-30 disabled:cursor-not-allowed"
          >
            <ChevronLeft size={20} />
          </button>
          <input
            type="range"
            aria-label="Select data day"
            title={availableTimes.length > 1 ? 'Drag to select a day' : 'Only one day is available'}
            min={0}
            max={Math.max(0, availableTimes.length - 1)}
            step={1}
            value={currentTimeIndex}
            onChange={(event) => setTimeIndex(Number(event.target.value))}
            className="timeline-range w-full h-3 bg-slate-700 rounded-lg cursor-pointer outline-none"
          />
          <button
            type="button"
            aria-label="Next day"
            disabled={currentTimeIndex >= availableTimes.length - 1}
            onClick={() => moveTimeline(1)}
            className="p-2 rounded-lg bg-slate-800 text-white hover:bg-slate-700 disabled:opacity-30 disabled:cursor-not-allowed"
          >
            <ChevronRight size={20} />
          </button>
        </div>
        <div className="flex justify-between items-center mt-3 text-[10px] font-bold text-neutral-500 tracking-widest uppercase">
          <span>{formatSelectedTime(availableTimes[0])}</span>
          <span className="text-emerald-400 text-xs">
            {currentTimeIndex + 1} / {availableTimes.length}{availableTimes.length === 1 ? ' (Only available day)' : ''}
          </span>
          <span>{formatSelectedTime(availableTimes[availableTimes.length - 1])}</span>
        </div>
      </div>
    </div>
  );
}
