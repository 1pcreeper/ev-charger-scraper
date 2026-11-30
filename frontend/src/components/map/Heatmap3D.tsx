import { useMemo } from 'react';
import DeckGL from '@deck.gl/react';
import { ColumnLayer } from '@deck.gl/layers';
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
}

export default function Heatmap3D({ data, selectedTime, onSpotSelect }: Heatmap3DProps) {
  const layers = useMemo(() => [
    new ColumnLayer<SpotAvgUsageDTOV1>({
      id: 'ev-spots-column-layer',
      data,
      diskResolution: 12,
      radius: 100,
      extruded: true,
      pickable: true,
      elevationScale: 50,
      getPosition: d => [d.long, d.lat],
      getFillColor: d => {
        const usage = d.avgUsageByDaily[selectedTime] || 0;
        if (usage > 0.8) return [239, 68, 68]; 
        if (usage > 0.4) return [245, 158, 11]; 
        return [16, 185, 129]; 
      },
      getElevation: d => {
        const usage = d.avgUsageByDaily[selectedTime] || 0;
        return usage * 100;
      },
      onClick: (info: PickingInfo<SpotAvgUsageDTOV1>) => {
        onSpotSelect(info.object || null);
      },
      transitions: {
        getElevation: 300,
        getFillColor: 300
      }
    })
  ], [data, selectedTime, onSpotSelect]);

  return (
    <div className="relative w-full h-full">
      <DeckGL
        initialViewState={INITIAL_VIEW_STATE}
        controller={true}
        layers={layers}
        getTooltip={({object}) => object && `${object.spotName}\nUsage: ${Math.round((object.avgUsageByDaily[selectedTime] || 0) * 100)}%`}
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
