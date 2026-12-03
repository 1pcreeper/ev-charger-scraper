import { useMemo, useState } from 'react';
import DeckGL from '@deck.gl/react';
import { ColumnLayer, ScatterplotLayer, TextLayer } from '@deck.gl/layers';
import { HexagonLayer } from '@deck.gl/aggregation-layers';
import Map from 'react-map-gl/mapbox';
import { Eye, EyeOff } from 'lucide-react';
import type { MapViewState, PickingInfo } from '@deck.gl/core';
import type { SpotAvgUsageDTOV1 } from '../../types/api';
import { HA_ZONES } from '../../config/haZones';
import type { HAZone } from '../../config/haZones';
import { getDailyUsage } from '../../utils/usage';
import UsageMetricSwitch from '../ui/UsageMetricSwitch';
import type { UsageMetric } from '../ui/UsageMetricSwitch';
import 'mapbox-gl/dist/mapbox-gl.css';

const MAPBOX_ACCESS_TOKEN = import.meta.env.VITE_MAPBOX_TOKEN || '';

const INITIAL_VIEW_STATE: MapViewState = {
  longitude: 114.1694,
  latitude: 22.3193,
  zoom: 11,
  pitch: 60,
  bearing: 0
};

interface Heatmap3DProps {
  data: SpotAvgUsageDTOV1[];
  selectedTime: string;
  onSpotSelect: (spot: SpotAvgUsageDTOV1 | null) => void;
  onMapClick: (lat: number, long: number) => void;
  showHA: boolean;
  haSpotIds: number[];
  pickedCoords: {lat: number, long: number} | null;
}

export default function Heatmap3D({ data, selectedTime, onSpotSelect, onMapClick, showHA, haSpotIds, pickedCoords }: Heatmap3DProps) {
  const [hoveredSpot, setHoveredSpot] = useState<SpotAvgUsageDTOV1 | null>(null);
  const [heatmapMetric, setHeatmapMetric] = useState<UsageMetric>('chargingKw');
  const [showSpotPins, setShowSpotPins] = useState(true);

  const layers = useMemo(() => {
    const updateHoveredSpot = (spot: SpotAvgUsageDTOV1 | null) => {
      setHoveredSpot(current => current?.spotId === spot?.spotId ? current : spot);
    };
    const getUsageMetric = (spot: SpotAvgUsageDTOV1) => {
      const usage = getDailyUsage(spot, selectedTime);
      return heatmapMetric === 'chargingKw'
        ? usage?.totalChargingKw ?? 0
        : usage?.avgInUse ?? 0;
    };
    const l: any[] = [
      new HexagonLayer<SpotAvgUsageDTOV1>({
        id: 'ev-spots-hexagon-layer',
        data,
        pickable: true,
        extruded: true,
        radius: 90,
        elevationScale: 2,
        getPosition: (d: SpotAvgUsageDTOV1) => [d.long, d.lat],
        getElevationWeight: getUsageMetric,
        elevationAggregation: 'SUM',
        getColorWeight: getUsageMetric,
        colorAggregation: 'SUM',
        updateTriggers: {
          getElevationWeight: [selectedTime, heatmapMetric],
          getColorWeight: [selectedTime, heatmapMetric]
        },
        colorRange: [
          [16, 185, 129],
          [245, 158, 11],
          [239, 68, 68]
        ],
        onHover: (info: PickingInfo) => {
          const spot = info.object?.points?.[0]?.source as SpotAvgUsageDTOV1 | undefined;
          updateHoveredSpot(spot ?? null);
          return true;
        },
        onClick: (info: PickingInfo) => {
          if (info.object && info.object.points && info.object.points.length > 0) {
            const spot = info.object.points[0].source as SpotAvgUsageDTOV1;
            if (spot.spotId) onSpotSelect(spot);
          } else {
            onSpotSelect(null);
          }
          return true;
        }
      })
    ];

    if (showHA) {
      l.push(
        new ScatterplotLayer<HAZone>({
          id: 'ha-zone-markers',
          data: HA_ZONES,
          pickable: true,
          filled: true,
          stroked: true,
          radiusUnits: 'pixels',
          getPosition: (zone: HAZone) => [zone.long, zone.lat],
          getRadius: 11,
          getFillColor: [30, 64, 175, 220],
          getLineColor: [147, 197, 253],
          lineWidthMinPixels: 3
        }),
        new TextLayer<HAZone>({
          id: 'ha-zone-labels',
          data: HA_ZONES,
          pickable: false,
          characterSet: 'auto',
          getPosition: (zone: HAZone) => [zone.long, zone.lat],
          getText: (zone: HAZone) => zone.name,
          getSize: 13,
          sizeUnits: 'pixels',
          getColor: [219, 234, 254],
          getTextAnchor: 'start',
          getAlignmentBaseline: 'center',
          getPixelOffset: [17, 0],
          background: true,
          getBackgroundColor: [15, 23, 42, 220],
          backgroundPadding: [6, 4, 6, 4]
        })
      );
    }

    if (pickedCoords) {
      l.push(new ColumnLayer({
        id: 'picked-pin',
        data: [pickedCoords],
        radius: 150,
        extruded: true,
        elevationScale: 100,
        getPosition: d => [d.long, d.lat],
        getFillColor: [245, 158, 11],
        getElevation: () => 10,
      }));
    }

    l.push(new ScatterplotLayer<SpotAvgUsageDTOV1>({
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
      getPosition: (d: SpotAvgUsageDTOV1) => [d.long, d.lat],
      getFillColor: (d: SpotAvgUsageDTOV1) => {
        if (haSpotIds.includes(d.spotId)) return [96, 165, 250];
        const dailyUsage = getDailyUsage(d, selectedTime);
        if (!dailyUsage) return [100, 116, 139];
        if (dailyUsage.avgUsage > 0.8) return [239, 68, 68];
        if (dailyUsage.avgUsage > 0.4) return [245, 158, 11];
        return [16, 185, 129];
      },
      getLineColor: [255, 255, 255],
      updateTriggers: {
        getFillColor: [selectedTime, haSpotIds]
      },
      onHover: (info: PickingInfo) => {
        updateHoveredSpot((info.object as SpotAvgUsageDTOV1 | undefined) ?? null);
      },
      onClick: (info: PickingInfo) => {
        if (info.object) {
          onSpotSelect(info.object as SpotAvgUsageDTOV1);
        } else {
          onSpotSelect(null);
        }
        return true;
      }
    }));

    l.push(new TextLayer<SpotAvgUsageDTOV1>({
      id: 'charger-spot-name-label',
      visible: showSpotPins,
      data: hoveredSpot ? [hoveredSpot] : [],
      pickable: false,
      characterSet: 'auto',
      parameters: { depthCompare: 'always', depthWriteEnabled: false },
      getPosition: (spot: SpotAvgUsageDTOV1) => [spot.long, spot.lat],
      getText: (spot: SpotAvgUsageDTOV1) => spot.spotName,
      getSize: 16,
      sizeUnits: 'pixels',
      getColor: [255, 255, 255],
      getTextAnchor: 'middle',
      getAlignmentBaseline: 'bottom',
      getPixelOffset: [0, -18],
      background: true,
      getBackgroundColor: [2, 6, 23, 245],
      backgroundPadding: [10, 7, 10, 7]
    }));

    return l;
  }, [data, selectedTime, onSpotSelect, showHA, haSpotIds, pickedCoords, hoveredSpot, heatmapMetric, showSpotPins]);

  return (
    <div className="relative w-full h-full">
      <div className="absolute top-20 right-4 z-20 flex flex-col items-end gap-2">
        <span className="text-[10px] font-bold text-neutral-300 tracking-widest uppercase">Heatmap metric</span>
        <UsageMetricSwitch value={heatmapMetric} onChange={setHeatmapMetric} />
        <button
          type="button"
          aria-pressed={showSpotPins}
          onClick={() => {
            setShowSpotPins(current => !current);
            setHoveredSpot(null);
          }}
          className="flex items-center gap-2 px-3 py-2 rounded-lg bg-slate-950/80 border border-white/10 text-xs font-bold text-white hover:bg-slate-800 transition-colors"
        >
          {showSpotPins ? <EyeOff size={15} /> : <Eye size={15} />}
          {showSpotPins ? 'Hide Spot Pins' : 'Show Spot Pins'}
        </button>
      </div>
      <DeckGL
        initialViewState={INITIAL_VIEW_STATE}
        controller={true}
        layers={layers}
        onClick={(info) => {
          if (info.coordinate) {
            onMapClick(info.coordinate[1], info.coordinate[0]);
          }
        }}
        getTooltip={({object}) => {
          if (!object) return null;
          if (object.points && object.points.length > 0) {
            const count = object.points.length;
            const metricValue = object.elevationValue ?? object.colorValue ?? 0;
            const metricText = heatmapMetric === 'chargingKw'
              ? `Charging: ${metricValue.toFixed(1)} kW`
              : `Avg. chargers in use: ${metricValue.toFixed(2)}`;
            return `Hexagon Area\n${count} Spots\n${metricText}`;
          }
          if (!object.spotId && object.name) {
            return `HA Zone\n${object.name}\n${object.lat.toFixed(4)}, ${object.long.toFixed(4)}`;
          }
          const dailyUsage = getDailyUsage(object as SpotAvgUsageDTOV1, selectedTime);
          const usage = dailyUsage ? `${Math.round(dailyUsage.avgUsage * 100)}%` : 'No data';
          const charging = dailyUsage ? `${dailyUsage.totalChargingKw.toFixed(1)} kW` : 'No data';
          const inUse = dailyUsage?.avgInUse !== undefined
            ? `${dailyUsage.avgInUse.toFixed(2)} chargers`
            : 'No data';
          const zoneText = object.linkedZoneName ? `\nZone: ${object.linkedZoneName}` : '';
          return `[${object.spotId}] ${object.spotName}\nCharging: ${charging}\nIn use: ${inUse}\nUsage: ${usage}${zoneText}`;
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
