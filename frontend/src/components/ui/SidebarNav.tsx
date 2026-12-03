import { useState } from 'react';
import { ChevronRight, Play, MapPin, Search, Hospital, Crosshair } from 'lucide-react';
import { useScraper } from '../../hooks/useScraper';

interface SidebarNavProps {
  isOpen: boolean;
  onClose: () => void;
  onGeoFetch: (radiusMeters: number, isHA: boolean) => void;
  onSingleSpotFetch: (spotId: number) => void;
  isMapPicking: boolean;
  setIsMapPicking: (val: boolean) => void;
  pickedCoords: { lat: number, long: number } | null;
}

export default function SidebarNav({ isOpen, onClose, onGeoFetch, onSingleSpotFetch, isMapPicking, setIsMapPicking, pickedCoords }: SidebarNavProps) {
  const [activeTab, setActiveTab] = useState<string>('geom');
  const { runScraper, scraping, message: scrapMsg, error: scrapErr } = useScraper();
  
  // Geom Form State (Default 2500m)
  const [radius, setRadius] = useState(2500);
  
  // Single Spot State
  const [spotIdStr, setSpotIdStr] = useState('');

  const handleRunScrap = async () => {
    await runScraper();
  };

  const handleGeoSubmit = (isHA: boolean) => {
    onGeoFetch(radius, isHA);
  };

  const handleSingleSpotSubmit = () => {
    if (!spotIdStr) return;
    onSingleSpotFetch(parseInt(spotIdStr, 10));
  };

  return (
    <div className={`fixed inset-y-0 left-0 w-80 bg-slate-900/60 backdrop-blur-xl border-r border-white/10 z-40 transform transition-transform duration-300 ease-in-out flex flex-col ${isOpen ? 'translate-x-0' : '-translate-x-full'}`}>
      
      {/* Header */}
      <div className="flex items-center justify-between p-5 border-b border-white/10">
        <h2 className="text-xl font-bold text-white tracking-wide">Command Center</h2>
        <button onClick={onClose} className="p-1 hover:bg-white/10 rounded text-neutral-400 hover:text-white transition">
          <ChevronRight size={24} />
        </button>
      </div>

      <div className="flex-1 overflow-y-auto p-4 space-y-4">
        
        {/* Accordion 1: Scrap EV-Boy */}
        <div className="bg-slate-900/40 rounded-xl border border-white/10 overflow-hidden">
          <button 
            onClick={() => setActiveTab(activeTab === 'scrap' ? '' : 'scrap')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-white/5 transition"
          >
            <Play size={18} className="text-amber-400" />
            <span className="font-semibold text-white">Scrap EV-Boy Now</span>
          </button>
          {activeTab === 'scrap' && (
            <div className="p-4 border-t border-white/10 bg-slate-900/30">
              <button 
                onClick={handleRunScrap}
                disabled={scraping}
                className="w-full bg-amber-400/20 text-amber-400 border border-amber-400/50 py-2 rounded-lg font-bold hover:bg-amber-400 hover:text-slate-900 transition flex justify-center items-center gap-2 disabled:opacity-50 disabled:cursor-not-allowed"
              >
                {scraping ? 'Running Selenium...' : 'Run Scraper Job'}
              </button>
              {scrapMsg && <p className="mt-2 text-xs text-emerald-400">{scrapMsg}</p>}
              {scrapErr && <p className="mt-2 text-xs text-red-400">{scrapErr}</p>}
            </div>
          )}
        </div>

        {/* Accordion 2: Find Average Usage by Geom */}
        <div className="bg-slate-900/40 rounded-xl border border-white/10 overflow-hidden">
          <button 
            onClick={() => setActiveTab(activeTab === 'geom' ? '' : 'geom')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-white/5 transition"
          >
            <MapPin size={18} className="text-emerald-400" />
            <span className="font-semibold text-white">Usage by Geo Range</span>
          </button>
          {activeTab === 'geom' && (
            <div className="p-4 border-t border-white/10 bg-slate-900/30 space-y-4">
              <div className="p-3 bg-slate-950 rounded-lg border border-white/10">
                <p className="text-xs text-neutral-400 mb-2 font-mono">
                  {pickedCoords ? `Lat: ${pickedCoords.lat.toFixed(4)}, Lng: ${pickedCoords.long.toFixed(4)}` : 'No coordinates selected'}
                </p>
                <button 
                  onClick={() => setIsMapPicking(!isMapPicking)}
                  className={`w-full flex justify-center items-center gap-2 py-1.5 rounded text-sm font-medium transition ${isMapPicking ? 'bg-emerald-400 text-slate-900 animate-pulse' : 'bg-slate-800 hover:bg-slate-700 text-white'}`}
                >
                  <Crosshair size={16} /> 
                  {isMapPicking ? 'Click Map to Drop Pin' : 'Drop Pin on Map'}
                </button>
              </div>

              <div>
                <label className="text-xs text-neutral-400 flex justify-between mb-1">
                  <span>Radius Range (Meters)</span>
                  <input 
                    type="number" 
                    value={radius} 
                    onChange={e => setRadius(Number(e.target.value))}
                    className="w-20 bg-slate-950 border border-white/10 text-white text-right px-1 rounded text-xs focus:border-emerald-400 focus:outline-none"
                    min="0" max="5000"
                  />
                </label>
                <input 
                  type="range" min="0" max="5000" step="10"
                  value={radius} onChange={e => setRadius(Number(e.target.value))}
                  className="w-full accent-emerald-400 mt-1"
                />
              </div>

              <button 
                onClick={() => handleGeoSubmit(false)}
                className="w-full bg-emerald-400/20 text-emerald-400 border border-emerald-400/50 hover:bg-emerald-400 hover:text-slate-900 font-bold py-2 rounded-lg transition shadow-lg"
              >
                Fetch Area Spots
              </button>
            </div>
          )}
        </div>

        {/* Accordion 3: HA Nearby */}
        <div className="bg-slate-900/40 rounded-xl border border-white/10 overflow-hidden">
          <button 
            onClick={() => setActiveTab(activeTab === 'ha' ? '' : 'ha')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-white/5 transition"
          >
            <Hospital size={18} className="text-blue-400" />
            <span className="font-semibold text-white">HA Nearby (27 Zones)</span>
          </button>
          {activeTab === 'ha' && (
            <div className="p-4 border-t border-white/10 bg-slate-900/30 space-y-4">
               <p className="text-xs text-neutral-400">
                Scans all 27 Housing Authority zones simultaneously using their hardcoded coordinates to find nearby chargers within the specified radius.
              </p>

              <div>
                <label className="text-xs text-neutral-400 flex justify-between mb-1">
                  <span>Radius Range (Meters)</span>
                  <input 
                    type="number" 
                    value={radius} 
                    onChange={e => setRadius(Number(e.target.value))}
                    className="w-20 bg-slate-950 border border-white/10 text-white text-right px-1 rounded text-xs focus:border-blue-500 focus:outline-none"
                    min="0" max="5000"
                  />
                </label>
                <input 
                  type="range" min="0" max="5000" step="10"
                  value={radius} onChange={e => setRadius(Number(e.target.value))}
                  className="w-full accent-blue-500 mt-1"
                />
              </div>

              <button 
                onClick={() => handleGeoSubmit(true)}
                className="w-full bg-blue-500/20 text-blue-400 border border-blue-500/50 hover:bg-blue-500 hover:text-white font-bold py-2 rounded-lg transition shadow-lg"
              >
                Scan for HA Nearby
              </button>
            </div>
          )}
        </div>

        {/* Accordion 4: Find Average Usage of Single Spot */}
        <div className="bg-slate-900/40 rounded-xl border border-white/10 overflow-hidden">
          <button 
            onClick={() => setActiveTab(activeTab === 'single' ? '' : 'single')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-white/5 transition"
          >
            <Search size={18} className="text-purple-400" />
            <span className="font-semibold text-white">Single Spot Lookup</span>
          </button>
          {activeTab === 'single' && (
            <div className="p-4 border-t border-white/10 bg-slate-900/30 space-y-3">
              <label className="text-xs text-neutral-400 block">Enter Spot ID (EV-Boy ID)</label>
              <input 
                type="text" 
                value={spotIdStr}
                onChange={e => setSpotIdStr(e.target.value)}
                placeholder="e.g. 154"
                className="w-full bg-slate-950 border border-white/10 text-white rounded-lg p-2 focus:border-purple-400 focus:outline-none placeholder-neutral-600"
              />
              <button 
                onClick={handleSingleSpotSubmit}
                disabled={!spotIdStr}
                className="w-full bg-purple-400/20 text-purple-400 border border-purple-400/50 hover:bg-purple-400 hover:text-slate-900 font-bold py-2 rounded-lg transition disabled:opacity-50 mt-2"
              >
                Fetch Single Spot
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
