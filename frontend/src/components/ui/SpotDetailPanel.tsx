import { LineChart, Line, XAxis, YAxis, Tooltip as RechartsTooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import type { SpotAvgUsageDTOV1 } from '../../types/api';
import { X, MapPin } from 'lucide-react';

interface SpotDetailPanelProps {
  spot: SpotAvgUsageDTOV1 | null;
  onClose: () => void;
}

export default function SpotDetailPanel({ spot, onClose }: SpotDetailPanelProps) {
  if (!spot) return null;

  // Convert the daily usage record to an array for Recharts
  const chartData = Object.entries(spot.avgUsageByDaily).map(([time, usage]) => ({
    time,
    usage: Math.round(usage * 100) // Convert to percentage
  })).sort((a, b) => a.time.localeCompare(b.time));

  return (
    <div className="absolute top-0 right-0 h-full w-full max-w-sm bg-neutral-900/95 backdrop-blur-xl border-l border-neutral-800 p-6 z-20 text-white shadow-2xl flex flex-col transition-transform animate-in slide-in-from-right">
      <button 
        onClick={onClose}
        className="absolute top-4 right-4 p-2 hover:bg-neutral-800 rounded-full transition-colors"
      >
        <X size={20} className="text-neutral-400" />
      </button>

      <div className="mt-4 mb-8">
        <h2 className="text-2xl font-bold mb-1 text-ev-green">{spot.spotName}</h2>
        <p className="text-sm text-neutral-400 flex items-center gap-1">
          <MapPin size={14} /> ID: {spot.spotId}
        </p>
      </div>

      <div className="flex-1">
        <h3 className="text-sm font-semibold text-neutral-300 mb-4 uppercase tracking-wider">24H Average Utilization</h3>
        <div className="h-64 w-full -ml-4">
          <ResponsiveContainer width="100%" height="100%">
            <LineChart data={chartData}>
              <CartesianGrid strokeDasharray="3 3" stroke="#333" vertical={false} />
              <XAxis dataKey="time" stroke="#666" fontSize={12} tickMargin={10} />
              <YAxis stroke="#666" fontSize={12} unit="%" />
              <RechartsTooltip 
                contentStyle={{ backgroundColor: '#171717', border: '1px solid #333', borderRadius: '8px' }}
                itemStyle={{ color: '#10b981' }}
              />
              <Line 
                type="monotone" 
                dataKey="usage" 
                stroke="#10b981" 
                strokeWidth={3}
                dot={false}
                activeDot={{ r: 6, fill: '#10b981', stroke: '#000', strokeWidth: 2 }}
              />
            </LineChart>
          </ResponsiveContainer>
        </div>
      </div>
    </div>
  );
}
