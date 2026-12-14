import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Activity,
  AlertCircle,
  Calendar,
  ChevronLeft,
  ChevronRight,
  LogOut,
  MapPin,
  Menu,
  X,
} from 'lucide-react';
import Heatmap3D, { type MapFocusTarget } from '../components/map/Heatmap3D';
import SidebarNav from '../components/ui/SidebarNav';
import SpotDetailPanel from '../components/ui/SpotDetailPanel';
import ScrapeHistoryModal from '../components/ui/ScrapeHistoryModal';
import { evBoyApi } from '../api/evBoyApi';
import { extractErrorMessage } from '../api/client';
import type {
  HaZoneDTO,
  ScrapeRunDTO,
  SpotSummaryDTO,
  SpotUsageSummaryDTO,
  TimeGranularity,
  UsageMetric,
  UserPrincipalResponse,
} from '../types/api';
import {
  formatForInput,
  formatPeriodKey,
  localInputToIsoUtc,
} from '../utils/usage';

interface MapDashboardProps {
  principal: UserPrincipalResponse;
  onLogout: () => void;
}

export default function MapDashboard({ principal, onLogout }: MapDashboardProps) {
  const isAdmin = principal.roles.includes('ADMIN');

  const urlConfig = useMemo(() => {
    const params = new URLSearchParams(window.location.search);
    const zone = params.get('zone')?.trim() || undefined;
    const capture = params.get('capture') === '1' || params.get('capture') === 'true';
    const rawRadius = Number(params.get('radius'));
    const radius = Number.isFinite(rawRadius) && rawRadius > 0 ? rawRadius : 1000;
    const rawZoom = Number(params.get('zoom'));
    const zoom = Number.isFinite(rawZoom) && rawZoom > 0 ? rawZoom : 15.0;
    const rawGran = params.get('granularity')?.toUpperCase();
    const granularityParam: TimeGranularity =
      rawGran === 'DAY' || rawGran === 'HOUR' || rawGran === 'OVERALL'
        ? rawGran
        : zone || capture
        ? 'OVERALL'
        : 'DAY';
    const rawMetric = params.get('metric');
    const metricParam: UsageMetric =
      rawMetric === 'chargingKw' ||
      rawMetric === 'usageRate' ||
      rawMetric === 'chargingHoursPerDay'
        ? rawMetric
        : granularityParam === 'OVERALL'
        ? 'chargingHoursPerDay'
        : 'chargingKw';
    const startParam = params.get('start') || undefined;
    const endParam = params.get('end') || undefined;
    const rawPins = params.get('pins');
    const showSpotPins =
      rawPins !== null ? rawPins !== '0' && rawPins !== 'false' : !capture;
    return {
      zone,
      capture,
      radius,
      zoom,
      granularity: granularityParam,
      metric: metricParam,
      start: startParam,
      end: endParam,
      showSpotPins,
    };
  }, []);

  const [spots, setSpots] = useState<SpotUsageSummaryDTO[]>([]);
  const [haZones, setHaZones] = useState<HaZoneDTO[]>([]);
  const [latestScrape, setLatestScrape] = useState<ScrapeRunDTO | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [granularity, setGranularity] = useState<TimeGranularity>(urlConfig.granularity);
  const [heatmapMetric, setHeatmapMetric] = useState<UsageMetric>(urlConfig.metric);
  const [timeIndex, setTimeIndex] = useState(0);
  const [selectedSpot, setSelectedSpot] = useState<SpotUsageSummaryDTO | null>(null);
  const [showHA, setShowHA] = useState(Boolean(urlConfig.zone));
  const [focusTarget, setFocusTarget] = useState<MapFocusTarget | null>(null);
  const autoTriggeredZoneRef = useRef(false);

  const defaultStartDate = useMemo(() => {
    const d = new Date();
    d.setDate(d.getDate() - (urlConfig.capture || urlConfig.zone ? 7 : 1));
    return d;
  }, [urlConfig.capture, urlConfig.zone]);
  const [startTime, setStartTime] = useState(() => urlConfig.start ?? formatForInput(defaultStartDate));
  const [endTime, setEndTime] = useState(() => urlConfig.end ?? formatForInput(new Date()));

  const [isSidebarOpen, setIsSidebarOpen] = useState(!urlConfig.capture && !urlConfig.zone);
  const [isScrapeModalOpen, setIsScrapeModalOpen] = useState(false);
  const [isMapPicking, setIsMapPicking] = useState(false);
  const [pickedCoords, setPickedCoords] = useState<{ lat: number; lng: number } | null>(
    urlConfig.capture || urlConfig.zone
      ? null
      : {
          lat: 22.3193,
          lng: 114.1694,
        }
  );

  const [lastQuery, setLastQuery] = useState<
    | { kind: 'geo'; lat: number; lng: number; radiusMeters: number }
    | { kind: 'ha'; radiusMeters: number; zoneCode?: string }
    | null
  >(null);

  const refreshMetadata = useCallback(async () => {
    try {
      const [zones, latest] = await Promise.all([
        evBoyApi.getHaZones(),
        evBoyApi.getLatestScrape(),
      ]);
      setHaZones(zones);
      setLatestScrape(latest);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load initial metadata'));
    }
  }, []);

  useEffect(() => {
    void refreshMetadata();
  }, [refreshMetadata]);

  const executeGeoFetch = useCallback(
    async (
      lat: number,
      lng: number,
      radiusMeters: number,
      nextGranularity: TimeGranularity
    ) => {
      setLoading(true);
      setError(null);
      try {
        const res = await evBoyApi.findNearbySpots({
          lat,
          lng,
          radiusMeters,
          start: localInputToIsoUtc(startTime),
          end: localInputToIsoUtc(endTime),
          granularity: nextGranularity,
        });
        setSpots(res.spots);
        setShowHA(false);
        setTimeIndex(0);
        setSelectedSpot(null);
        setLastQuery({ kind: 'geo', lat, lng, radiusMeters });
      } catch (err) {
        setError(extractErrorMessage(err, 'Failed to fetch area spots'));
      } finally {
        setLoading(false);
      }
    },
    [startTime, endTime]
  );

  const executeHaFetch = useCallback(
    async (
      radiusMeters: number,
      zoneCode: string | undefined,
      nextGranularity: TimeGranularity,
      zonesList: HaZoneDTO[] = haZones
    ) => {
      setLoading(true);
      setError(null);
      try {
        if (zoneCode) {
          const targetZone = zonesList.find((z) => z.zoneCode === zoneCode);
          if (targetZone) {
            setFocusTarget({
              latitude: targetZone.latitude,
              longitude: targetZone.longitude,
              zoom: urlConfig.zoom,
              pitch: 42,
              radiusMeters,
              zoneCode,
              instant: urlConfig.capture,
              key: `${zoneCode}-${radiusMeters}-${Date.now()}`,
            });
          }
        }
        const res = await evBoyApi.findHaNearbySpots({
          radiusMeters,
          zoneCode,
          start: localInputToIsoUtc(startTime),
          end: localInputToIsoUtc(endTime),
          granularity: nextGranularity,
        });
        setSpots(res.spots);
        setShowHA(true);
        setTimeIndex(0);
        setSelectedSpot(null);
        setLastQuery({ kind: 'ha', radiusMeters, zoneCode });
      } catch (err) {
        setError(extractErrorMessage(err, 'Failed to fetch HA nearby spots'));
      } finally {
        setLoading(false);
      }
    },
    [startTime, endTime, haZones, urlConfig.zoom, urlConfig.capture]
  );

  useEffect(() => {
    if (!urlConfig.zone || haZones.length === 0 || autoTriggeredZoneRef.current) {
      return;
    }
    autoTriggeredZoneRef.current = true;
    void executeHaFetch(urlConfig.radius, urlConfig.zone, urlConfig.granularity, haZones);
  }, [urlConfig.zone, urlConfig.radius, urlConfig.granularity, haZones, executeHaFetch]);

  const handleGeoFetch = (radiusMeters: number) => {
    if (!pickedCoords) {
      setError('Please select a coordinate on the map first (Drop Pin).');
      return;
    }
    setIsSidebarOpen(false);
    void executeGeoFetch(pickedCoords.lat, pickedCoords.lng, radiusMeters, granularity);
  };

  const handleHaFetch = (radiusMeters: number, zoneCode?: string) => {
    setIsSidebarOpen(false);
    void executeHaFetch(radiusMeters, zoneCode, granularity);
  };

  const handleSelectSpotFromSearch = async (summary: SpotSummaryDTO) => {
    setIsSidebarOpen(false);
    setPickedCoords({ lat: summary.latitude, lng: summary.longitude });
    await executeGeoFetch(summary.latitude, summary.longitude, 500, granularity);
    setSelectedSpot({
      spotId: summary.spotId,
      spotName: summary.spotName,
      regionCode: summary.regionCode,
      serviceProviderName: summary.serviceProviderName,
      address: summary.address,
      latitude: summary.latitude,
      longitude: summary.longitude,
      distanceMeters: 0,
      linkedZoneCode: null,
      linkedZoneName: null,
      totalChargers: 0,
      periods: [],
    });
  };

  const handleGranularityChange = (next: TimeGranularity) => {
    if (next === granularity) return;
    setGranularity(next);
    if (next === 'OVERALL') {
      setHeatmapMetric('chargingHoursPerDay');
    } else if (heatmapMetric === 'chargingHoursPerDay') {
      setHeatmapMetric('chargingKw');
    }
    if (lastQuery?.kind === 'geo') {
      void executeGeoFetch(lastQuery.lat, lastQuery.lng, lastQuery.radiusMeters, next);
    } else if (lastQuery?.kind === 'ha') {
      void executeHaFetch(lastQuery.radiusMeters, lastQuery.zoneCode, next);
    }
  };

  const handleMapClick = (lat: number, lng: number) => {
    if (isMapPicking) {
      setPickedCoords({ lat, lng });
      setIsMapPicking(false);
      setIsSidebarOpen(true);
    }
  };

  const availablePeriods = useMemo(() => {
    if (granularity === 'OVERALL') {
      return ['OVERALL'];
    }
    const keys = new Set<string>();
    spots.forEach((spot) => spot.periods.forEach((p) => keys.add(p.periodKey)));
    if (keys.size > 0) {
      return Array.from(keys).sort();
    }
    const ymd = startTime.slice(0, 10).replaceAll('-', '');
    return [granularity === 'HOUR' ? `${ymd}${startTime.slice(11, 13)}` : ymd];
  }, [spots, startTime, granularity]);

  const currentTimeIndex = Math.min(timeIndex, availablePeriods.length - 1);
  const selectedPeriodKey = availablePeriods[currentTimeIndex];
  const activeZone = useMemo(
    () =>
      lastQuery?.kind === 'ha' && lastQuery.zoneCode
        ? haZones.find((z) => z.zoneCode === lastQuery.zoneCode) ?? null
        : null,
    [lastQuery, haZones]
  );
  const captureReady = Boolean(
    urlConfig.capture &&
      !loading &&
      haZones.length > 0 &&
      lastQuery?.kind === 'ha' &&
      (!urlConfig.zone || lastQuery.zoneCode === urlConfig.zone)
  );

  return (
    <div
      data-capture-ready={captureReady ? 'true' : 'false'}
      className="h-screen w-screen overflow-hidden bg-slate-950 flex flex-col font-sans"
    >
      {/* Top Bar */}
      <header className="absolute top-0 z-10 w-full p-4 flex justify-between items-center pointer-events-none">
        <div className="flex items-center gap-3 pointer-events-auto">
          {!urlConfig.capture && (
            <>
              <button
                onClick={() => setIsSidebarOpen(!isSidebarOpen)}
                className="p-3 bg-slate-900/70 hover:bg-white/10 border border-white/10 backdrop-blur-xl rounded-xl text-white shadow-lg transition"
              >
                <Menu size={22} />
              </button>
              <button
                onClick={() => setIsMapPicking(!isMapPicking)}
                className={`p-3 backdrop-blur-xl rounded-xl shadow-lg transition border ${
                  isMapPicking
                    ? 'bg-emerald-400 text-slate-950 border-emerald-400'
                    : 'bg-slate-900/70 hover:bg-white/10 text-white border-white/10'
                }`}
                title="Drop Pin"
              >
                <MapPin size={22} />
              </button>
            </>
          )}
          <h1 className="text-xl font-bold text-white drop-shadow-md hidden sm:block">
            EV-Boy Heatmap
          </h1>
          {latestScrape && (
            <span className="hidden md:inline-flex items-center gap-2 bg-slate-900/75 px-3 py-1.5 rounded-full border border-white/10 text-xs text-neutral-300 backdrop-blur">
              Last Scrape: {new Date(latestScrape.scrapedAt).toLocaleTimeString()} • {latestScrape.spotCount} spots
            </span>
          )}
        </div>

        <div className="flex items-center gap-3 pointer-events-auto">
          {loading && (
            <span className="flex items-center gap-2 bg-slate-900/80 px-4 py-2 rounded-full border border-white/10 text-emerald-400 text-xs font-medium backdrop-blur animate-pulse">
              <Activity size={14} /> Querying PostGIS...
            </span>
          )}
          {!urlConfig.capture && (
            <div className="flex items-center gap-2 bg-slate-900/75 px-3 py-1.5 rounded-xl border border-white/10 backdrop-blur text-xs text-white">
              <span className="text-neutral-300 font-medium">{principal.user.name}</span>
              <button
                onClick={onLogout}
                title="Sign Out"
                className="p-1 hover:bg-white/10 rounded text-neutral-400 hover:text-red-400 transition"
              >
                <LogOut size={15} />
              </button>
            </div>
          )}
        </div>
      </header>

      {/* HA Banner */}
      {showHA && !loading && (
        <div
          className={`absolute ${
            urlConfig.capture ? 'top-4' : 'top-20'
          } left-1/2 -translate-x-1/2 z-20 bg-blue-950/90 backdrop-blur border border-blue-400 text-white px-5 py-2.5 rounded-xl shadow-lg pointer-events-none text-center`}
        >
          <p className="font-bold text-xs">
            {activeZone
              ? `[${activeZone.zoneCode}] ${activeZone.name} • ${spots.length} nearby spots (${lastQuery?.kind === 'ha' ? lastQuery.radiusMeters : urlConfig.radius}m • Hours/Day)`
              : `HA Zones active: ${spots.length} linked EV-Boy spots found`}
          </p>
        </div>
      )}

      {/* Error Toast */}
      {error && (
        <div className="absolute top-20 right-4 z-50 bg-slate-900/90 backdrop-blur-xl border border-red-500/50 text-white px-4 py-3 rounded-xl shadow-2xl flex items-center gap-3">
          <AlertCircle size={18} className="text-red-400 shrink-0" />
          <p className="text-xs">{error}</p>
          <button onClick={() => setError(null)} className="p-1 hover:bg-white/10 rounded">
            <X size={14} />
          </button>
        </div>
      )}

      {/* Map */}
      <div className={`flex-1 relative ${isMapPicking ? 'cursor-crosshair' : ''}`}>
        {isMapPicking && (
          <div className="absolute top-20 left-1/2 -translate-x-1/2 z-20 bg-emerald-400 text-slate-950 font-bold px-5 py-2 rounded-full shadow-xl animate-pulse pointer-events-none text-xs">
            Click anywhere on the map to drop a search pin
          </div>
        )}
        <Heatmap3D
          data={spots}
          haZones={haZones}
          selectedPeriodKey={selectedPeriodKey}
          heatmapMetric={heatmapMetric}
          onHeatmapMetricChange={setHeatmapMetric}
          onSpotSelect={setSelectedSpot}
          onMapClick={handleMapClick}
          showHA={showHA}
          pickedCoords={pickedCoords}
          hideLegend={Boolean(selectedSpot || isScrapeModalOpen || isSidebarOpen)}
          focusTarget={focusTarget}
          captureMode={urlConfig.capture}
          initialShowSpotPins={urlConfig.showSpotPins}
        />
      </div>

      <SidebarNav
        isOpen={isSidebarOpen}
        isAdmin={isAdmin}
        haZones={haZones}
        onClose={() => setIsSidebarOpen(false)}
        onGeoFetch={handleGeoFetch}
        onHaFetch={handleHaFetch}
        onSelectSpotFromSearch={handleSelectSpotFromSearch}
        onOpenScrapeHistory={() => setIsScrapeModalOpen(true)}
        onScrapeCompleted={() => void refreshMetadata()}
        isMapPicking={isMapPicking}
        setIsMapPicking={setIsMapPicking}
        pickedCoords={pickedCoords}
      />

      <SpotDetailPanel
        spot={selectedSpot}
        onClose={() => setSelectedSpot(null)}
        selectedPeriodKey={selectedPeriodKey}
        startTime={startTime}
        endTime={endTime}
      />

      <ScrapeHistoryModal
        isOpen={isScrapeModalOpen}
        onClose={() => setIsScrapeModalOpen(false)}
      />

      {/* Timeline Scrubber */}
      {!urlConfig.capture && (
      <div
        className={`absolute bottom-5 left-1/2 -translate-x-1/2 md:left-[calc(50%+8.5rem)] w-[calc(100%-2rem)] md:w-[calc(100%-20rem)] max-w-2xl bg-slate-900/90 backdrop-blur-xl border border-white/10 p-4 rounded-2xl z-30 shadow-2xl text-white transition-opacity ${
          selectedSpot || isScrapeModalOpen ? 'opacity-0 pointer-events-none' : 'opacity-100 pointer-events-auto'
        }`}
      >
        <div className="flex gap-3 mb-3 pb-3 border-b border-white/10">
          <div className="flex-1 flex flex-col">
            <label className="text-xs text-neutral-400 font-bold mb-1 flex items-center gap-1 uppercase tracking-wider">
              <Calendar size={12} /> Start Time
            </label>
            <input
              type="datetime-local"
              value={startTime}
              onChange={(e) => setStartTime(e.target.value)}
              className="w-full bg-slate-950/60 border border-white/10 text-white p-1.5 rounded-lg text-xs focus:border-emerald-400 focus:outline-none"
            />
          </div>
          <div className="flex-1 flex flex-col">
            <label className="text-xs text-neutral-400 font-bold mb-1 flex items-center gap-1 uppercase tracking-wider">
              <Calendar size={12} /> End Time
            </label>
            <input
              type="datetime-local"
              value={endTime}
              onChange={(e) => setEndTime(e.target.value)}
              className="w-full bg-slate-950/60 border border-white/10 text-white p-1.5 rounded-lg text-xs focus:border-emerald-400 focus:outline-none"
            />
          </div>
        </div>

        <div className="flex flex-wrap justify-between items-center gap-3 mb-2">
          <span className="text-xs font-bold text-neutral-400 tracking-widest uppercase">
            Timeline
          </span>
          <div className="flex rounded-lg bg-slate-950/70 p-1 border border-white/10">
            {([
              { key: 'DAY', label: 'Daily' },
              { key: 'HOUR', label: 'Hourly' },
              { key: 'OVERALL', label: 'Hours / Day' },
            ] as { key: TimeGranularity; label: string }[]).map((item) => (
              <button
                key={item.key}
                type="button"
                disabled={loading}
                onClick={() => handleGranularityChange(item.key)}
                className={`px-3 py-1.5 rounded-md text-xs font-bold transition-colors disabled:opacity-50 ${
                  granularity === item.key
                    ? 'bg-emerald-400 text-slate-950'
                    : 'text-neutral-400 hover:text-white'
                }`}
              >
                {item.label}
              </button>
            ))}
          </div>
          <span className="text-base font-black text-emerald-400">
            {formatPeriodKey(selectedPeriodKey)}
          </span>
        </div>

        {granularity !== 'OVERALL' && (
          <>
            <div className="flex items-center gap-3">
              <button
                type="button"
                disabled={currentTimeIndex === 0}
                onClick={() => setTimeIndex((idx) => Math.max(0, idx - 1))}
                className="p-1.5 rounded-lg bg-slate-800 text-white hover:bg-slate-700 disabled:opacity-30"
              >
                <ChevronLeft size={16} />
              </button>
              <input
                type="range"
                min={0}
                max={Math.max(0, availablePeriods.length - 1)}
                step={1}
                value={currentTimeIndex}
                onChange={(e) => setTimeIndex(Number(e.target.value))}
                className="timeline-range w-full h-3 bg-slate-700 rounded-lg cursor-pointer outline-none"
              />
              <button
                type="button"
                disabled={currentTimeIndex >= availablePeriods.length - 1}
                onClick={() =>
                  setTimeIndex((idx) => Math.min(availablePeriods.length - 1, idx + 1))
                }
                className="p-1.5 rounded-lg bg-slate-800 text-white hover:bg-slate-700 disabled:opacity-30"
              >
                <ChevronRight size={16} />
              </button>
            </div>
            <div className="flex justify-between items-center mt-1.5 text-[10px] font-bold text-neutral-500 uppercase">
              <span>{formatPeriodKey(availablePeriods[0])}</span>
              <span className="text-emerald-400 text-xs">
                {currentTimeIndex + 1} / {availablePeriods.length}
              </span>
              <span>{formatPeriodKey(availablePeriods[availablePeriods.length - 1])}</span>
            </div>
          </>
        )}
      </div>
      )}
    </div>
  );
}
