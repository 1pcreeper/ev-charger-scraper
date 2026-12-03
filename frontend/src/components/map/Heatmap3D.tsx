import { useMemo } from 'react';
import DeckGL from '@deck.gl/react';
import { ColumnLayer, ScatterplotLayer } from '@deck.gl/layers';
import { HexagonLayer } from '@deck.gl/aggregation-layers';
import Map from 'react-map-gl/mapbox';
import type { MapViewState, PickingInfo } from '@deck.gl/core';
import type { SpotAvgUsageDTOV1 } from '../../types/api';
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
  haSpotIds: number[];
  pickedCoords: {lat: number, long: number} | null;
}

export default function Heatmap3D({ data, selectedTime, onSpotSelect, onMapClick, haSpotIds, pickedCoords }: Heatmap3DProps) {
  const layers = useMemo(() => {
    const l = [
      new HexagonLayer<SpotAvgUsageDTOV1>({
        id: 'ev-spots-hexagon-layer',
        data,
        pickable: true,
        extruded: true,
        radius: 200,
        elevationScale: 400,
        getPosition: (d: SpotAvgUsageDTOV1) => [d.long, d.lat],
        getElevationWeight: (d: SpotAvgUsageDTOV1) => d.avgUsageByDaily[selectedTime] || 0.1,
        elevationAggregation: 'MEAN',
        getColorWeight: (d: SpotAvgUsageDTOV1) => d.avgUsageByDaily[selectedTime] || 0.1,
        colorAggregation: 'MEAN',
        colorRange: [
          [16, 185, 129],  // Emerald-500 (Low usage)
          [245, 158, 11],  // Amber-500 (Medium usage)
          [239, 68, 68]    // Red-500 (High usage)
        ],
          onClick: (info: PickingInfo) => {
            if (info.object && info.object.points && info.object.points.length > 0) {
              const spot = info.object.points[0].source as SpotAvgUsageDTOV1;
              if (spot.spotId) onSpotSelect(spot);
            } else {
               onSpotSelect(null);
            }
            return true;
          }
      }),
      new ScatterplotLayer<SpotAvgUsageDTOV1>({
        id: 'ev-spots-scatter-layer',
        data,
        pickable: true,
        opacity: 0.8,
        stroked: true,
        filled: true,
        radiusScale: 10,
        radiusMinPixels: 3,
        radiusMaxPixels: 15,
        lineWidthMinPixels: 2,
        getPosition: (d: SpotAvgUsageDTOV1) => [d.long, d.lat],
        getFillColor: (d: SpotAvgUsageDTOV1) => {
          if (haSpotIds.includes(d.spotId)) return [59, 130, 246];
          const usage = d.avgUsageByDaily[selectedTime] || 0;
          if (usage > 0.8) return [239, 68, 68];
          if (usage > 0.4) return [245, 158, 11];
          return [16, 185, 129];
        },
        getLineColor: [255, 255, 255],
          onClick: (info: PickingInfo) => {
            if (info.object) {
              onSpotSelect(info.object as SpotAvgUsageDTOV1);
            } else {
              onSpotSelect(null);
            }
            return true;
          }
      })
    ];

    // If we have a picked coordinate, add a marker layer for it
    if (pickedCoords) {
      l.push(new ColumnLayer({
        id: 'picked-pin',
        data: [pickedCoords],
        radius: 150,
        extruded: true,
        elevationScale: 100,
        getPosition: d => [d.long, d.lat],
        getFillColor: [245, 158, 11], // yellow
        getElevation: () => 10,
      }) as any);
    }

    return l;
  }, [data, selectedTime, onSpotSelect, haSpotIds, pickedCoords]);

  return (
    <div className="relative w-full h-full">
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
          // Deck.gl aggregation layer object:
          if (object.points && object.points.length > 0) {
            const count = object.points.length;
            const avg = Math.round((object.colorValue || 0) * 100);
            return `Hexagon Area\\n${count} Chargers\\nAvg Usage: ${avg}%`;
          }
          // Normal scatterplot object:
          const usage = Math.round((object.avgUsageByDaily?.[selectedTime] || 0) * 100);
          const zoneText = object.linkedZoneName ? `\\nZone: ${object.linkedZoneName}` : '';
          return `[${object.spotId}] ${object.spotName}\\nUsage: ${usage}%${zoneText}`;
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
