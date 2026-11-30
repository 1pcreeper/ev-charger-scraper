import { useState } from 'react';
import { ChevronRight, Play, MapPin, Search, Hospital, Crosshair } from 'lucide-react';
import { useScraper } from '../../hooks/useScraper';
import type { SpotAvgUsageGeoRangeRequestDTOV1 } from '../../types/api';

interface SidebarNavProps {
  isOpen: boolean;
  onClose: () => void;
  onGeoFetch: (req: SpotAvgUsageGeoRangeRequestDTOV1, isHA: boolean) => void;
  onSingleSpotFetch: (spotId: number) => void;
  isMapPicking: boolean;
  setIsMapPicking: (val: boolean) => void;
  pickedCoords: { lat: number, long: number } | null;
}

export default function SidebarNav({ isOpen, onClose, onGeoFetch, onSingleSpotFetch, isMapPicking, setIsMapPicking, pickedCoords }: SidebarNavProps) {
  const [activeTab, setActiveTab] = useState<string>('geom');
  const { runScraper, scraping, message: scrapMsg, error: scrapErr } = useScraper();
  
  // Geom Form State
  const [radius, setRadius] = useState(5000);
  const yesterday = new Date(); yesterday.setDate(yesterday.getDate() - 1);
  const today = new Date();
  
  // Format for HTML datetime-local: YYYY-MM-DDThh:mm
  const formatForInput = (d: Date) => d.toISOString().slice(0, 16);
  const [startTime, setStartTime] = useState(formatForInput(yesterday));
  const [endTime, setEndTime] = useState(formatForInput(today));
  
  // Single Spot State
  const [spotIdStr, setSpotIdStr] = useState('');

  const handleRunScrap = async () => {
    await runScraper();
  };

  const handleGeoSubmit = (isHA: boolean) => {
    if (!pickedCoords) {
      alert("Please select a coordinate on the map first (Click 'Drop Pin')");
      return;
    }
    onGeoFetch({
      long: pickedCoords.long,
      lat: pickedCoords.lat,
      radiusMeters: radius,
      startTime: new Date(startTime).toISOString(),
      endTime: new Date(endTime).toISOString()
    }, isHA);
  };

  const handleSingleSpotSubmit = () => {
    if (!spotIdStr) return;
    onSingleSpotFetch(parseInt(spotIdStr, 10));
  };

  return (
    <div className={`fixed inset-y-0 left-0 w-80 bg-neutral-900/95 backdrop-blur-2xl border-r border-neutral-800 z-40 transform transition-transform duration-300 ease-in-out flex flex-col ${isOpen ? 'translate-x-0' : '-translate-x-full'}`}>
      
      {/* Header */}
      <div className="flex items-center justify-between p-5 border-b border-neutral-800">
        <h2 className="text-xl font-bold text-white tracking-wide">Command Center</h2>
        <button onClick={onClose} className="p-1 hover:bg-neutral-800 rounded text-neutral-400 hover:text-white transition">
          <ChevronRight size={24} />
        </button>
      </div>

      <div className="flex-1 overflow-y-auto p-4 space-y-4">
        
        {/* Accordion 1: Scrap EV-Boy */}
        <div className="bg-neutral-950 rounded-xl border border-neutral-800 overflow-hidden">
          <button 
            onClick={() => setActiveTab(activeTab === 'scrap' ? '' : 'scrap')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-neutral-900 transition"
          >
            <Play size={18} className="text-ev-yellow" />
            <span className="font-semibold text-white">Scrap EV-Boy Now</span>
          </button>
          {activeTab === 'scrap' && (
            <div className="p-4 border-t border-neutral-800 bg-neutral-900/50">
              <button 
                onClick={handleRunScrap}
                disabled={scraping}
                className="w-full bg-ev-yellow hover:bg-yellow-500 text-black font-bold py-2 rounded-lg transition disabled:opacity-50"
              >
                {scraping ? 'Running Selenium...' : 'Run Scraper Job'}
              </button>
              {scrapMsg && <p className="mt-2 text-xs text-ev-green">{scrapMsg}</p>}
              {scrapErr && <p className="mt-2 text-xs text-ev-red">{scrapErr}</p>}
            </div>
          )}
        </div>

        {/* Accordion 2: Find Average Usage by Geom */}
        <div className="bg-neutral-950 rounded-xl border border-neutral-800 overflow-hidden">
          <button 
            onClick={() => setActiveTab(activeTab === 'geom' ? '' : 'geom')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-neutral-900 transition"
          >
            <MapPin size={18} className="text-ev-green" />
            <span className="font-semibold text-white">Usage by Geo Range</span>
          </button>
          {activeTab === 'geom' && (
            <div className="p-4 border-t border-neutral-800 bg-neutral-900/50 space-y-4">
              <div className="p-3 bg-neutral-950 rounded-lg border border-neutral-800">
                <p className="text-xs text-neutral-400 mb-2 font-mono">
                  {pickedCoords ? `Lat: ${pickedCoords.lat.toFixed(4)}, Lng: ${pickedCoords.long.toFixed(4)}` : 'No coordinates selected'}
                </p>
                <button 
                  onClick={() => setIsMapPicking(!isMapPicking)}
                  className={`w-full flex justify-center items-center gap-2 py-1.5 rounded text-sm font-medium transition ${isMapPicking ? 'bg-ev-green text-black animate-pulse' : 'bg-neutral-800 hover:bg-neutral-700 text-white'}`}
                >
                  <Crosshair size={16} /> 
                  {isMapPicking ? 'Click Map to Drop Pin' : 'Drop Pin on Map'}
                </button>
              </div>

              <div className="flex gap-2">
                <div className="flex-1">
                  <label className="text-xs text-neutral-400 block mb-1">Start Time</label>
                  <input type="datetime-local" value={startTime} onChange={e => setStartTime(e.target.value)} className="w-full bg-neutral-950 border border-neutral-700 text-white p-1.5 rounded text-xs" />
                </div>
                <div className="flex-1">
                  <label className="text-xs text-neutral-400 block mb-1">End Time</label>
                  <input type="datetime-local" value={endTime} onChange={e => setEndTime(e.target.value)} className="w-full bg-neutral-950 border border-neutral-700 text-white p-1.5 rounded text-xs" />
                </div>
              </div>

              <div>
                <label className="text-xs text-neutral-400 flex justify-between mb-1">
                  <span>Radius Range (Meters)</span>
                  <input 
                    type="number" 
                    value={radius} 
                    onChange={e => setRadius(Number(e.target.value))}
                    className="w-20 bg-neutral-950 border border-neutral-700 text-white text-right px-1 rounded text-xs"
                    min="100" max="50000"
                  />
                </label>
                <input 
                  type="range" min="1000" max="50000" step="100"
                  value={radius} onChange={e => setRadius(Number(e.target.value))}
                  className="w-full accent-ev-green mt-1"
                />
              </div>

              <button 
                onClick={() => handleGeoSubmit(false)}
                className="w-full bg-ev-green hover:bg-emerald-400 text-black font-bold py-2 rounded-lg transition"
              >
                Fetch Area Spots
              </button>
            </div>
          )}
        </div>

        {/* Accordion 3: HA Nearby */}
        <div className="bg-neutral-950 rounded-xl border border-neutral-800 overflow-hidden">
          <button 
            onClick={() => setActiveTab(activeTab === 'ha' ? '' : 'ha')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-neutral-900 transition"
          >
            <Hospital size={18} className="text-blue-400" />
            <span className="font-semibold text-white">HA Nearby (27 Zones)</span>
          </button>
          {activeTab === 'ha' && (
            <div className="p-4 border-t border-neutral-800 bg-neutral-900/50 space-y-4">
               <p className="text-xs text-neutral-400">
                Uses the picked Geo coordinates and radius to fetch spots, then cross-references against the 27 hardcoded Housing Authority zones.
              </p>

              <div>
                <label className="text-xs text-neutral-400 flex justify-between mb-1">
                  <span>Radius Range (Meters)</span>
                  <input 
                    type="number" 
                    value={radius} 
                    onChange={e => setRadius(Number(e.target.value))}
                    className="w-20 bg-neutral-950 border border-neutral-700 text-white text-right px-1 rounded text-xs"
                    min="100" max="50000"
                  />
                </label>
                <input 
                  type="range" min="1000" max="50000" step="100"
                  value={radius} onChange={e => setRadius(Number(e.target.value))}
                  className="w-full accent-blue-500 mt-1"
                />
              </div>

              <button 
                onClick={() => handleGeoSubmit(true)}
                className="w-full bg-blue-500 hover:bg-blue-400 text-white font-bold py-2 rounded-lg transition shadow-[0_0_15px_rgba(59,130,246,0.3)]"
              >
                Scan for HA Nearby
              </button>
            </div>
          )}
        </div>

        {/* Accordion 4: Find Average Usage of Single Spot */}
        <div className="bg-neutral-950 rounded-xl border border-neutral-800 overflow-hidden">
          <button 
            onClick={() => setActiveTab(activeTab === 'single' ? '' : 'single')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-neutral-900 transition"
          >
            <Search size={18} className="text-purple-400" />
            <span className="font-semibold text-white">Single Spot Lookup</span>
          </button>
          {activeTab === 'single' && (
            <div className="p-4 border-t border-neutral-800 bg-neutral-900/50 space-y-3">
              <input 
                type="number" 
                placeholder="Enter Spot ID (e.g. 12)"
                value={spotIdStr}
                onChange={e => setSpotIdStr(e.target.value)}
                className="w-full bg-neutral-950 border border-neutral-700 text-white p-2 rounded focus:outline-none focus:border-purple-400"
              />
              <button 
                onClick={handleSingleSpotSubmit}
                className="w-full bg-purple-500 hover:bg-purple-400 text-white font-bold py-2 rounded-lg transition"
              >
                Fetch & Focus
              </button>
            </div>
          )}
        </div>

      </div>
    </div>
  );
}
