import { useEffect, useState } from 'react';
import {
  ChevronRight,
  Crosshair,
  History,
  Hospital,
  MapPin,
  Play,
  Search,
} from 'lucide-react';
import { evBoyApi } from '../../api/evBoyApi';
import { extractErrorMessage } from '../../api/client';
import type { HaZoneDTO, SpotSummaryDTO } from '../../types/api';

interface SidebarNavProps {
  isOpen: boolean;
  isAdmin: boolean;
  haZones: HaZoneDTO[];
  onClose: () => void;
  onGeoFetch: (radiusMeters: number) => void;
  onHaFetch: (radiusMeters: number, zoneCode?: string) => void;
  onSelectSpotFromSearch: (spot: SpotSummaryDTO) => void;
  onOpenScrapeHistory: () => void;
  onScrapeCompleted: () => void;
  isMapPicking: boolean;
  setIsMapPicking: (val: boolean) => void;
  pickedCoords: { lat: number; lng: number } | null;
}

export default function SidebarNav({
  isOpen,
  isAdmin,
  haZones,
  onClose,
  onGeoFetch,
  onHaFetch,
  onSelectSpotFromSearch,
  onOpenScrapeHistory,
  onScrapeCompleted,
  isMapPicking,
  setIsMapPicking,
  pickedCoords,
}: SidebarNavProps) {
  const [activeTab, setActiveTab] = useState<string>('geom');
  const [geoRadius, setGeoRadius] = useState(2500);
  const [haRadius, setHaRadius] = useState(500);
  const [selectedZoneCode, setSelectedZoneCode] = useState('');

  // Scraper state
  const [scraping, setScraping] = useState(false);
  const [scrapMsg, setScrapMsg] = useState<string | null>(null);
  const [scrapErr, setScrapErr] = useState<string | null>(null);

  // Spot autocomplete state
  const [searchQuery, setSearchQuery] = useState('');
  const [searchResults, setSearchResults] = useState<SpotSummaryDTO[]>([]);
  const [searching, setSearching] = useState(false);

  useEffect(() => {
    const trimmed = searchQuery.trim();
    if (!trimmed) {
      setSearchResults([]);
      return;
    }
    const timer = setTimeout(async () => {
      setSearching(true);
      try {
        const page = await evBoyApi.searchSpots({ q: trimmed, page: 0, size: 10 });
        setSearchResults(page.content);
      } catch {
        setSearchResults([]);
      } finally {
        setSearching(false);
      }
    }, 250);
    return () => clearTimeout(timer);
  }, [searchQuery]);

  const handleRunScrap = async () => {
    setScraping(true);
    setScrapMsg(null);
    setScrapErr(null);
    try {
      const run = await evBoyApi.triggerScrape();
      setScrapMsg(`Scraped ${run.spotCount} spots (${run.chargerCount} chargers) in ${run.durationMs ?? 0}ms`);
      onScrapeCompleted();
    } catch (err) {
      setScrapErr(extractErrorMessage(err, 'Scrape failed'));
    } finally {
      setScraping(false);
    }
  };

  return (
    <div
      className={`fixed inset-y-0 left-0 w-80 bg-slate-900/75 backdrop-blur-xl border-r border-white/10 z-40 transform transition-transform duration-300 ease-in-out flex flex-col ${
        isOpen ? 'translate-x-0' : '-translate-x-full'
      }`}
    >
      <div className="flex items-center justify-between p-5 border-b border-white/10">
        <h2 className="text-xl font-bold text-white tracking-wide">Command Center</h2>
        <button
          onClick={onClose}
          className="p-1 hover:bg-white/10 rounded text-neutral-400 hover:text-white transition"
        >
          <ChevronRight size={24} />
        </button>
      </div>

      <div className="flex-1 overflow-y-auto p-4 space-y-4 custom-scrollbar">
        {/* Accordion 1: Scraper Control */}
        <div className="bg-slate-900/50 rounded-xl border border-white/10 overflow-hidden">
          <button
            onClick={() => setActiveTab(activeTab === 'scrap' ? '' : 'scrap')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-white/5 transition"
          >
            <Play size={18} className="text-amber-400" />
            <span className="font-semibold text-white">Scraper Control</span>
          </button>
          {activeTab === 'scrap' && (
            <div className="p-4 border-t border-white/10 bg-slate-950/30 space-y-3">
              {isAdmin && (
                <button
                  onClick={handleRunScrap}
                  disabled={scraping}
                  className="w-full bg-amber-400/20 text-amber-400 border border-amber-400/50 py-2 rounded-lg font-bold hover:bg-amber-400 hover:text-slate-900 transition flex justify-center items-center gap-2 disabled:opacity-50"
                >
                  {scraping ? 'Running Selenium...' : 'Scrape EV-Boy Now'}
                </button>
              )}
              <button
                onClick={onOpenScrapeHistory}
                className="w-full bg-slate-800 hover:bg-slate-700 text-white py-2 rounded-lg text-sm font-medium transition flex justify-center items-center gap-2"
              >
                <History size={16} /> View Scrape History
              </button>
              {scrapMsg && <p className="text-xs text-emerald-400">{scrapMsg}</p>}
              {scrapErr && <p className="text-xs text-red-400">{scrapErr}</p>}
            </div>
          )}
        </div>

        {/* Accordion 2: Usage by Geo Range */}
        <div className="bg-slate-900/50 rounded-xl border border-white/10 overflow-hidden">
          <button
            onClick={() => setActiveTab(activeTab === 'geom' ? '' : 'geom')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-white/5 transition"
          >
            <MapPin size={18} className="text-emerald-400" />
            <span className="font-semibold text-white">Usage by Geo Range</span>
          </button>
          {activeTab === 'geom' && (
            <div className="p-4 border-t border-white/10 bg-slate-950/30 space-y-4">
              <div className="p-3 bg-slate-950 rounded-lg border border-white/10">
                <p className="text-xs text-neutral-400 mb-2 font-mono">
                  {pickedCoords
                    ? `Lat: ${pickedCoords.lat.toFixed(4)}, Lng: ${pickedCoords.lng.toFixed(4)}`
                    : 'No coordinates selected'}
                </p>
                <button
                  onClick={() => setIsMapPicking(!isMapPicking)}
                  className={`w-full flex justify-center items-center gap-2 py-1.5 rounded text-sm font-medium transition ${
                    isMapPicking
                      ? 'bg-emerald-400 text-slate-900 animate-pulse'
                      : 'bg-slate-800 hover:bg-slate-700 text-white'
                  }`}
                >
                  <Crosshair size={16} />
                  {isMapPicking ? 'Click Map to Drop Pin' : 'Drop Pin on Map'}
                </button>
              </div>

              <div>
                <label className="text-xs text-neutral-400 flex justify-between mb-1">
                  <span>Radius (Meters)</span>
                  <input
                    type="number"
                    value={geoRadius}
                    onChange={(e) => setGeoRadius(Number(e.target.value))}
                    className="w-20 bg-slate-950 border border-white/10 text-white text-right px-1 rounded text-xs focus:border-emerald-400 focus:outline-none"
                    min="50"
                    max="50000"
                  />
                </label>
                <input
                  type="range"
                  min="100"
                  max="10000"
                  step="50"
                  value={geoRadius}
                  onChange={(e) => setGeoRadius(Number(e.target.value))}
                  className="w-full accent-emerald-400 mt-1"
                />
              </div>

              <button
                onClick={() => onGeoFetch(geoRadius)}
                className="w-full bg-emerald-400/20 text-emerald-400 border border-emerald-400/50 hover:bg-emerald-400 hover:text-slate-900 font-bold py-2 rounded-lg transition shadow-lg"
              >
                Fetch Area Spots
              </button>
            </div>
          )}
        </div>

        {/* Accordion 3: HA Nearby */}
        <div className="bg-slate-900/50 rounded-xl border border-white/10 overflow-hidden">
          <button
            onClick={() => setActiveTab(activeTab === 'ha' ? '' : 'ha')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-white/5 transition"
          >
            <Hospital size={18} className="text-blue-400" />
            <span className="font-semibold text-white">HA Nearby ({haZones.length} Zones)</span>
          </button>
          {activeTab === 'ha' && (
            <div className="p-4 border-t border-white/10 bg-slate-950/30 space-y-4">
              <div>
                <label className="text-xs text-neutral-400 block mb-1">Filter by HA Zone (optional)</label>
                <select
                  value={selectedZoneCode}
                  onChange={(e) => setSelectedZoneCode(e.target.value)}
                  className="w-full bg-slate-950 border border-white/10 text-white rounded-lg p-2 text-xs focus:border-blue-400 focus:outline-none"
                >
                  <option value="">All {haZones.length} HA Zones</option>
                  {haZones.map((zone) => (
                    <option key={zone.zoneCode} value={zone.zoneCode}>
                      [{zone.zoneCode}] {zone.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="text-xs text-neutral-400 flex justify-between mb-1">
                  <span>Radius (Meters)</span>
                  <input
                    type="number"
                    value={haRadius}
                    onChange={(e) => setHaRadius(Number(e.target.value))}
                    className="w-20 bg-slate-950 border border-white/10 text-white text-right px-1 rounded text-xs focus:border-blue-500 focus:outline-none"
                    min="50"
                    max="10000"
                  />
                </label>
                <input
                  type="range"
                  min="100"
                  max="5000"
                  step="50"
                  value={haRadius}
                  onChange={(e) => setHaRadius(Number(e.target.value))}
                  className="w-full accent-blue-500 mt-1"
                />
              </div>

              <button
                onClick={() => onHaFetch(haRadius, selectedZoneCode || undefined)}
                className="w-full bg-blue-500/20 text-blue-400 border border-blue-500/50 hover:bg-blue-500 hover:text-white font-bold py-2 rounded-lg transition shadow-lg"
              >
                Scan HA Nearby
              </button>
            </div>
          )}
        </div>

        {/* Accordion 4: Spot Search */}
        <div className="bg-slate-900/50 rounded-xl border border-white/10 overflow-hidden">
          <button
            onClick={() => setActiveTab(activeTab === 'single' ? '' : 'single')}
            className="w-full flex items-center gap-3 p-4 text-left hover:bg-white/5 transition"
          >
            <Search size={18} className="text-purple-400" />
            <span className="font-semibold text-white">Find Spot by Name</span>
          </button>
          {activeTab === 'single' && (
            <div className="p-4 border-t border-white/10 bg-slate-950/30 space-y-3">
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search carpark name or address..."
                className="w-full bg-slate-950 border border-white/10 text-white rounded-lg p-2 text-sm focus:border-purple-400 focus:outline-none placeholder-neutral-500"
              />
              {searching && <p className="text-xs text-neutral-400">Searching...</p>}
              {searchResults.length > 0 && (
                <div className="max-h-56 overflow-y-auto space-y-1.5 custom-scrollbar">
                  {searchResults.map((spot) => (
                    <button
                      key={spot.spotId}
                      type="button"
                      onClick={() => onSelectSpotFromSearch(spot)}
                      className="w-full text-left p-2.5 rounded-lg bg-slate-900 hover:bg-purple-500/20 border border-white/5 hover:border-purple-400/40 transition"
                    >
                      <p className="text-xs font-bold text-white truncate">{spot.spotName}</p>
                      <p className="text-[11px] text-neutral-400 truncate mt-0.5">
                        {spot.address || 'No address'} {spot.serviceProviderName ? `• ${spot.serviceProviderName}` : ''}
                      </p>
                    </button>
                  ))}
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
