import { useState } from 'react';
import { ChevronDown, ChevronUp, Trophy } from 'lucide-react';
import type { SpotUsageSummaryDTO, UsageMetric } from '../../types/api';
import { formatHeatmapMetricValue } from '../../utils/usage';

export interface RankedSpotItem {
  rank: number;
  spot: SpotUsageSummaryDTO;
  value: number;
}

interface MapLegendProps {
  showHA: boolean;
  heatmapMetric: UsageMetric;
  top5Spots: RankedSpotItem[];
  onSpotSelect: (spot: SpotUsageSummaryDTO) => void;
}

export default function MapLegend({
  showHA,
  heatmapMetric,
  top5Spots,
  onSpotSelect,
}: MapLegendProps) {
  const [collapsed, setCollapsed] = useState(false);

  const colorItems = [
    { color: 'bg-emerald-500', label: 'Low utilization (≤ 40%)' },
    { color: 'bg-amber-500', label: 'Moderate (40% – 80%)' },
    { color: 'bg-red-500', label: 'High utilization (> 80%)' },
    ...(showHA ? [{ color: 'bg-blue-400', label: 'HA Zone linked spot' }] : []),
    { color: 'bg-slate-500', label: 'No data in slot' },
  ];

  return (
    <div className="bg-slate-900/90 backdrop-blur-xl border border-white/10 rounded-2xl shadow-2xl text-white w-64 overflow-hidden">
      <button
        type="button"
        onClick={() => setCollapsed((c) => !c)}
        className="w-full px-4 py-2.5 flex items-center justify-between text-xs font-bold uppercase tracking-wider text-neutral-300 hover:bg-white/5 transition"
      >
        <span>Map Legend & Top 5</span>
        {collapsed ? <ChevronUp size={15} /> : <ChevronDown size={15} />}
      </button>

      {!collapsed && (
        <div className="px-4 pb-3.5 pt-1 space-y-3 border-t border-white/10">
          <div className="space-y-1.5">
            {colorItems.map((item) => (
              <div key={item.label} className="flex items-center gap-2 text-[11px] text-neutral-200">
                <span className={`w-2.5 h-2.5 rounded-full shrink-0 border border-white/60 ${item.color}`} />
                <span className="truncate">{item.label}</span>
              </div>
            ))}
          </div>

          <div className="pt-2 border-t border-white/10">
            <div className="flex items-center gap-1.5 text-[11px] font-bold uppercase tracking-wider text-amber-300 mb-1.5">
              <Trophy size={12} /> Top 5 Highest Spots
            </div>
            {top5Spots.length === 0 ? (
              <p className="text-[11px] text-neutral-500 italic">No active usage data yet</p>
            ) : (
              <div className="space-y-1">
                {top5Spots.map((item) => (
                  <button
                    key={item.spot.spotId}
                    type="button"
                    onClick={() => onSpotSelect(item.spot)}
                    className="w-full flex items-center justify-between gap-2 px-2 py-1 rounded-lg bg-slate-950/60 hover:bg-emerald-400/15 border border-white/5 hover:border-emerald-400/40 text-left transition"
                  >
                    <span className="text-[11px] text-neutral-100 truncate">
                      <span className="font-bold text-emerald-400 mr-1">#{item.rank}</span>
                      {item.spot.spotName}
                    </span>
                    <span className="text-[10px] font-mono text-amber-300 shrink-0">
                      {formatHeatmapMetricValue(heatmapMetric, item.value)}
                    </span>
                  </button>
                ))}
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
