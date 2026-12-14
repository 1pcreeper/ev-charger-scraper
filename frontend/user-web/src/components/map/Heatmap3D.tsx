import { useEffect, useMemo, useState } from 'react';
import DeckGL from '@deck.gl/react';
import { ColumnLayer, ScatterplotLayer, TextLayer } from '@deck.gl/layers';
import { HexagonLayer } from '@deck.gl/aggregation-layers';
import Map from 'react-map-gl/mapbox';
import { Eye, EyeOff } from 'lucide-react';
import type { MapViewState, PickingInfo } from '@deck.gl/core';
import type { HaZoneDTO, SpotUsageSummaryDTO, UsageMetric } from '../../types/api';
import {
  formatHeatmapMetricValue,
  getPeriodHeatmapValue,
  getPeriodUsage,
} from '../../utils/usage';
import UsageMetricSwitch from '../ui/UsageMetricSwitch';
import MapLegend, { type RankedSpotItem } from './MapLegend';
import 'mapbox-gl/dist/mapbox-gl.css';

const MAPBOX_ACCESS_TOKEN = import.meta.env.VITE_MAPBOX_TOKEN || '';

const INITIAL_VIEW_STATE: MapViewState = {
  longitude: 114.1694,
  latitude: 22.3193,
  zoom: 11,
  pitch: 55,
  bearing: 0,
};

export interface MapFocusTarget {
  latitude: number;
  longitude: number;
  zoom?: number;
  pitch?: number;
  radiusMeters?: number;
  zoneCode?: string;
  instant?: boolean;
  key: string | number;
}

interface Heatmap3DProps {
  data: SpotUsageSummaryDTO[];
  haZones: HaZoneDTO[];
  selectedPeriodKey: string;
  heatmapMetric: UsageMetric;
  onHeatmapMetricChange: (metric: UsageMetric) => void;
  onSpotSelect: (spot: SpotUsageSummaryDTO | null) => void;
  onMapClick: (lat: number, lng: number) => void;
  showHA: boolean;
  pickedCoords: { lat: number; lng: number } | null;
  hideLegend?: boolean;
  focusTarget?: MapFocusTarget | null;
  captureMode?: boolean;
  initialShowSpotPins?: boolean;
}

export default function Heatmap3D({
  data,
  haZones,
  selectedPeriodKey,
  heatmapMetric,
  onHeatmapMetricChange,
  onSpotSelect,
  onMapClick,
  showHA,
  pickedCoords,
  hideLegend = false,
  focusTarget = null,
  captureMode = false,
  initialShowSpotPins = true,
}: Heatmap3DProps) {
  const [hoveredSpot, setHoveredSpot] = useState<SpotUsageSummaryDTO | null>(null);
  const [showSpotPins, setShowSpotPins] = useState(initialShowSpotPins);
  const [viewState, setViewState] = useState<MapViewState>(INITIAL_VIEW_STATE);

  useEffect(() => {
    setShowSpotPins(initialShowSpotPins);
  }, [initialShowSpotPins]);

  useEffect(() => {
    if (!focusTarget) return;
    setViewState((prev) => ({
      ...prev,
      longitude: focusTarget.longitude,
      latitude: focusTarget.latitude,
      zoom: focusTarget.zoom ?? 14.9,
      pitch: focusTarget.pitch ?? 50,
      bearing: 0,
      transitionDuration: focusTarget.instant ? 0 : 800,
    }));
  }, [focusTarget]);

  const rankedSpots = useMemo<RankedSpotItem[]>(() => {
    return data
      .map((spot) => ({
        spot,
        value: getPeriodHeatmapValue(heatmapMetric, getPeriodUsage(spot, selectedPeriodKey)),
      }))
      .filter((entry) => entry.value > 0)
      .sort((a, b) => b.value - a.value)
      .slice(0, 10)
      .map((entry, idx) => ({
        rank: idx + 1,
        spot: entry.spot,
        value: entry.value,
      }));
  }, [data, selectedPeriodKey, heatmapMetric]);

  const top5Spots = useMemo(() => rankedSpots.slice(0, 5), [rankedSpots]);

  const layers = useMemo(() => {
    const updateHoveredSpot = (spot: SpotUsageSummaryDTO | null) => {
      setHoveredSpot((current) => (current?.spotId === spot?.spotId ? current : spot));
    };

    const getUsageMetric = (spot: SpotUsageSummaryDTO) =>
      getPeriodHeatmapValue(heatmapMetric, getPeriodUsage(spot, selectedPeriodKey));

    const layerList: any[] = [
      new HexagonLayer<SpotUsageSummaryDTO>({
        id: 'ev-spots-hexagon-layer',
        data,
        pickable: true,
        extruded: true,
        radius: captureMode ? 45 : 90,
        elevationRange: captureMode ? [0, 220] : [0, 1000],
        elevationScale: captureMode ? 1 : 2,
        getPosition: (d: SpotUsageSummaryDTO) => [d.longitude, d.latitude],
        getElevationWeight: getUsageMetric,
        elevationAggregation: 'SUM',
        getColorWeight: getUsageMetric,
        colorAggregation: 'SUM',
        updateTriggers: {
          getElevationWeight: [selectedPeriodKey, heatmapMetric],
          getColorWeight: [selectedPeriodKey, heatmapMetric],
        },
        colorRange: [
          [16, 185, 129],
          [245, 158, 11],
          [239, 68, 68],
        ],
        onHover: (info: PickingInfo) => {
          const spot = info.object?.points?.[0]?.source as SpotUsageSummaryDTO | undefined;
          updateHoveredSpot(spot ?? null);
          return true;
        },
        onClick: (info: PickingInfo) => {
          const spot = info.object?.points?.[0]?.source as SpotUsageSummaryDTO | undefined;
          if (spot?.spotId) {
            onSpotSelect(spot);
          } else {
            onSpotSelect(null);
          }
          return true;
        },
      }),
    ];

    if (showHA && haZones.length > 0) {
      const visibleZones = focusTarget?.zoneCode
        ? haZones.filter((z) => z.zoneCode === focusTarget.zoneCode)
        : haZones;

      if (focusTarget?.radiusMeters && visibleZones.length > 0) {
        layerList.push(
          new ScatterplotLayer<HaZoneDTO>({
            id: 'ha-zone-radius-ring',
            data: visibleZones,
            pickable: false,
            filled: true,
            stroked: true,
            radiusUnits: 'meters',
            getPosition: (zone) => [zone.longitude, zone.latitude],
            getRadius: focusTarget.radiusMeters,
            getFillColor: [59, 130, 246, 22],
            getLineColor: [96, 165, 250, 180],
            lineWidthMinPixels: 2,
          })
        );
      }

      layerList.push(
        new ScatterplotLayer<HaZoneDTO>({
          id: 'ha-zone-markers',
          data: visibleZones,
          pickable: true,
          filled: true,
          stroked: true,
          radiusUnits: 'pixels',
          parameters: { depthCompare: 'always', depthWriteEnabled: false },
          getPosition: (zone) => [zone.longitude, zone.latitude],
          getRadius: 12,
          getFillColor: [30, 64, 175, 235],
          getLineColor: [147, 197, 253],
          lineWidthMinPixels: 3,
        }),
        new TextLayer<HaZoneDTO>({
          id: 'ha-zone-labels',
          data: visibleZones,
          pickable: false,
          characterSet: 'auto',
          parameters: { depthCompare: 'always', depthWriteEnabled: false },
          getPosition: (zone) => [zone.longitude, zone.latitude],
          getText: (zone) => `[${zone.zoneCode}] ${zone.name}`,
          getSize: 13,
          sizeUnits: 'pixels',
          getColor: [219, 234, 254],
          getTextAnchor: 'start',
          getAlignmentBaseline: 'center',
          getPixelOffset: [17, 0],
          background: true,
          getBackgroundColor: [15, 23, 42, 230],
          backgroundPadding: [6, 4, 6, 4],
        })
      );
    }

    if (pickedCoords) {
      layerList.push(
        new ColumnLayer({
          id: 'picked-pin',
          data: [pickedCoords],
          radius: 150,
          extruded: true,
          elevationScale: 100,
          getPosition: (d: { lat: number; lng: number }) => [d.lng, d.lat],
          getFillColor: [245, 158, 11],
          getElevation: () => 10,
        })
      );
    }

    layerList.push(
      new ScatterplotLayer<SpotUsageSummaryDTO>({
        id: 'ev-spots-scatter-layer',
        visible: showSpotPins,
        data,
        pickable: true,
        opacity: 0.95,
        stroked: true,
        filled: true,
        radiusUnits: 'pixels',
        getRadius: 9,
        radiusMinPixels: 7,
        radiusMaxPixels: 18,
        lineWidthMinPixels: 2,
        parameters: { depthCompare: 'always', depthWriteEnabled: false },
        getPosition: (d) => [d.longitude, d.latitude],
        getFillColor: (d) => {
          if (showHA && d.linkedZoneCode) return [96, 165, 250];
          const period = getPeriodUsage(d, selectedPeriodKey);
          if (!period) return [100, 116, 139];
          if (period.avgUsageRate > 0.8) return [239, 68, 68];
          if (period.avgUsageRate > 0.4) return [245, 158, 11];
          return [16, 185, 129];
        },
        getLineColor: [255, 255, 255],
        updateTriggers: {
          getFillColor: [selectedPeriodKey, showHA],
        },
        onHover: (info: PickingInfo) => {
          updateHoveredSpot((info.object as SpotUsageSummaryDTO | undefined) ?? null);
        },
        onClick: (info: PickingInfo) => {
          if (info.object) {
            onSpotSelect(info.object as SpotUsageSummaryDTO);
          } else {
            onSpotSelect(null);
          }
          return true;
        },
      }),
      new TextLayer<RankedSpotItem>({
        id: 'top-10-spot-labels',
        visible: rankedSpots.length > 0,
        data: rankedSpots,
        pickable: false,
        characterSet: 'auto',
        parameters: { depthCompare: 'always', depthWriteEnabled: false },
        getPosition: (item) => [item.spot.longitude, item.spot.latitude],
        getText: (item) =>
          `#${item.rank} ${item.spot.spotName} • ${formatHeatmapMetricValue(heatmapMetric, item.value)}`,
        getSize: 12,
        sizeUnits: 'pixels',
        getColor: [248, 250, 252],
        getTextAnchor: 'start',
        getAlignmentBaseline: 'center',
        getPixelOffset: [14, 0],
        background: true,
        getBackgroundColor: [15, 23, 42, 225],
        backgroundPadding: [6, 3, 6, 3],
        updateTriggers: {
          getText: [heatmapMetric, selectedPeriodKey],
        },
      }),
      new TextLayer<SpotUsageSummaryDTO>({
        id: 'charger-spot-name-label',
        visible: Boolean(hoveredSpot),
        data: hoveredSpot ? [hoveredSpot] : [],
        pickable: false,
        characterSet: 'auto',
        parameters: { depthCompare: 'always', depthWriteEnabled: false },
        getPosition: (spot) => [spot.longitude, spot.latitude],
        getText: (spot) => {
          const val = getPeriodHeatmapValue(heatmapMetric, getPeriodUsage(spot, selectedPeriodKey));
          return val > 0
            ? `${spot.spotName} (${formatHeatmapMetricValue(heatmapMetric, val)})`
            : spot.spotName;
        },
        getSize: 15,
        sizeUnits: 'pixels',
        getColor: [255, 255, 255],
        getTextAnchor: 'middle',
        getAlignmentBaseline: 'bottom',
        getPixelOffset: [0, -18],
        background: true,
        getBackgroundColor: [2, 6, 23, 245],
        backgroundPadding: [10, 7, 10, 7],
        updateTriggers: {
          getText: [heatmapMetric, selectedPeriodKey],
        },
      })
    );

    return layerList;
  }, [
    data,
    haZones,
    rankedSpots,
    selectedPeriodKey,
    onSpotSelect,
    showHA,
    pickedCoords,
    hoveredSpot,
    heatmapMetric,
    showSpotPins,
    focusTarget,
    captureMode,
  ]);

  return (
    <div className="relative w-full h-full">
      {!captureMode && (
        <div className="absolute top-20 right-4 z-20 flex flex-col items-end gap-2">
          <span className="text-[10px] font-bold text-neutral-300 tracking-widest uppercase">
            Heatmap metric
          </span>
          <UsageMetricSwitch
            value={heatmapMetric}
            onChange={onHeatmapMetricChange}
            includeHoursPerDay
          />
          <button
            type="button"
            aria-pressed={showSpotPins}
            onClick={() => {
              setShowSpotPins((current) => !current);
            }}
            className="flex items-center gap-2 px-3 py-2 rounded-lg bg-slate-950/80 border border-white/10 text-xs font-bold text-white hover:bg-slate-800 transition-colors"
          >
            {showSpotPins ? <EyeOff size={15} /> : <Eye size={15} />}
            {showSpotPins ? 'Hide Spot Pins' : 'Show Spot Pins'}
          </button>
        </div>
      )}

      {!hideLegend && (
        <div className={`absolute ${captureMode ? 'bottom-4' : 'bottom-52 md:bottom-5'} left-4 z-30`}>
          <MapLegend
            showHA={showHA}
            heatmapMetric={heatmapMetric}
            top5Spots={top5Spots}
            onSpotSelect={(spot) => onSpotSelect(spot)}
          />
        </div>
      )}

      <DeckGL
        viewState={viewState}
        onViewStateChange={({ viewState: next }) => setViewState(next as MapViewState)}
        controller={true}
        layers={layers}
        onClick={(info) => {
          if (info.coordinate) {
            onMapClick(info.coordinate[1], info.coordinate[0]);
          }
        }}
        getTooltip={({ object }) => {
          if (!object) return null;
          if (object.points && object.points.length > 0) {
            const count = object.points.length;
            const metricValue = object.elevationValue ?? object.colorValue ?? 0;
            return `Hexagon Area\n${count} Spots\n${formatHeatmapMetricValue(heatmapMetric, metricValue)}`;
          }
          if (!object.spotId && object.zoneCode) {
            return `HA Zone [${object.zoneCode}]\n${object.name}`;
          }
          const spot = object as SpotUsageSummaryDTO;
          const period = getPeriodUsage(spot, selectedPeriodKey);
          const usage = period ? `${Math.round(period.avgUsageRate * 100)}%` : 'No data';
          const charging = period ? `${period.totalChargingKw.toFixed(1)} kW` : 'No data';
          const hrsDay = period
            ? `${period.hoursPerBayPerDay.toFixed(1)} hrs/day (Total: ${period.chargingHoursPerDay.toFixed(1)} bay-hrs)`
            : 'No data';
          const inUse = period
            ? `${period.avgInUse.toFixed(2)} / ${spot.totalChargers} chargers`
            : 'No data';
          const zoneText = spot.linkedZoneName ? `\nZone: ${spot.linkedZoneName}` : '';
          return `[${spot.spotId}] ${spot.spotName}\nHours/Day: ${hrsDay}\nCharging: ${charging}\nIn use: ${inUse}\nUtilization: ${usage}${zoneText}`;
        }}
      >
        {MAPBOX_ACCESS_TOKEN ? (
          <Map mapStyle="mapbox://styles/mapbox/dark-v11" mapboxAccessToken={MAPBOX_ACCESS_TOKEN} />
        ) : (
          <div className="absolute inset-0 flex items-center justify-center bg-neutral-900 -z-10">
            <p className="text-neutral-500">Mapbox Token Missing. Base map disabled.</p>
          </div>
        )}
      </DeckGL>
    </div>
  );
}
