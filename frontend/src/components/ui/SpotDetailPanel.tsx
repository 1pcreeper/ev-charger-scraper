import { useState, useEffect } from 'react';
import { LineChart, Line, XAxis, YAxis, Tooltip as RechartsTooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import type { SpotAvgUsageDTOV1, SpotChargerDetailDTO } from '../../types/api';
import { X, MapPin, Zap, ArrowLeft, RotateCw } from 'lucide-react';
import { useSpotDetail } from '../../hooks/useSpotDetail';

interface SpotDetailPanelProps {
  spot: SpotAvgUsageDTOV1 | null;
  onClose: () => void;
  selectedTime: string; // The active time from the slider (e.g. 14:00)
  startTime: string;
  endTime: string;
}

export default function SpotDetailPanel({ spot, onClose, selectedTime, startTime, endTime }: SpotDetailPanelProps) {
  const { detailData, fetchSpotDetail, loading, error } = useSpotDetail();
  
  // Drill-down state
  const [selectedKw, setSelectedKw] = useState<number | null>(null);

  useEffect(() => {
    if (spot) {
      setSelectedKw(null);
      fetchSpotDetail({
        spotId: spot.spotId,
        startTime,
        endTime
      });
    }
  }, [spot, startTime, endTime, fetchSpotDetail]);

  if (!spot) return null;

  // Render Loading / Error
  if (loading) {
    return (
      <div className="absolute top-0 right-0 h-full w-full max-w-sm bg-neutral-900/95 backdrop-blur-xl border-l border-neutral-800 p-6 z-20 text-white flex items-center justify-center">
        <RotateCw size={32} className="animate-spin text-ev-green" />
      </div>
    );
  }
  
  if (error) {
    return (
      <div className="absolute top-0 right-0 h-full w-full max-w-sm bg-neutral-900/95 backdrop-blur-xl border-l border-neutral-800 p-6 z-20 text-red-400">
         <button onClick={onClose} className="absolute top-4 right-4 p-2 hover:bg-neutral-800 rounded-full"><X size={20} /></button>
         <p>Error: {error}</p>
      </div>
    );
  }

  // --- Stage 1: Summary Calculation ---
  // Group chargers by kW
  const kwGroups: Record<number, { total: number, charging: number, chargers: SpotChargerDetailDTO[] }> = {};
  
  if (detailData) {
    detailData.chargers.forEach(c => {
      if (!kwGroups[c.powerKw]) {
        kwGroups[c.powerKw] = { total: 0, charging: 0, chargers: [] };
      }
      kwGroups[c.powerKw].total += 1;
      kwGroups[c.powerKw].chargers.push(c);
      
      // Find the exact snapshot for the currently selected time scrubber value
      // The API history array should have ISO strings, so we match just the time part HH:mm
      const snapshot = c.history.find(h => {
         const t = new Date(h.time);
         const timeStr = `${t.getHours().toString().padStart(2, '0')}:${t.getMinutes().toString().padStart(2, '0')}`;
         return timeStr === selectedTime;
      });

      if (snapshot && !snapshot.isAvailable) {
        kwGroups[c.powerKw].charging += 1;
      }
    });
  }

  // --- Stage 2: Drill-down Chart Calculation ---
  let chartData: any[] = [];
  if (selectedKw !== null && detailData) {
    const chargersForKw = detailData.chargers.filter(c => c.powerKw === selectedKw);
    
    // We assume all chargers share the same timeline array of times.
    // If one has it, we map the X-axis over it.
    if (chargersForKw.length > 0) {
       chartData = chargersForKw[0].history.map((_, index) => {
         const d: any = { time: new Date(chargersForKw[0].history[index].time).toLocaleTimeString([], {hour: '2-digit', minute:'2-digit'}) };
         let totalUsed = 0;
         chargersForKw.forEach(c => {
            const snap = c.history[index];
            if (snap && !snap.isAvailable) totalUsed++;
         });
         d.utilization = (totalUsed / chargersForKw.length) * 100;
         return d;
       });
    }
  }

  return (
    <div className="absolute top-0 right-0 h-full w-full max-w-sm bg-neutral-900/95 backdrop-blur-xl border-l border-neutral-800 p-6 z-20 text-white shadow-2xl flex flex-col transition-transform animate-in slide-in-from-right">
      <button 
        onClick={onClose}
        className="absolute top-4 right-4 p-2 hover:bg-neutral-800 rounded-full transition-colors"
      >
        <X size={20} className="text-neutral-400" />
      </button>

      <div className="mt-4 mb-6">
        {selectedKw !== null && (
          <button onClick={() => setSelectedKw(null)} className="text-ev-green text-sm flex items-center gap-1 mb-2 hover:underline">
            <ArrowLeft size={16}/> Back to Summary
          </button>
        )}
        <h2 className="text-2xl font-bold mb-1 text-white truncate pr-6">{spot.spotName}</h2>
        <p className="text-sm text-neutral-400 flex items-center gap-1">
          <MapPin size={14} /> ID: {spot.spotId}
        </p>
      </div>

      <div className="flex-1 overflow-y-auto">
        {selectedKw === null ? (
          /* STAGE 1: Summary List */
          <div className="space-y-4">
            <h3 className="text-xs font-bold text-neutral-500 uppercase tracking-widest mb-4">
              Live Hardware Status @ {selectedTime}
            </h3>
            
            {Object.keys(kwGroups).length === 0 ? (
               <p className="text-neutral-500 italic text-sm">No charger hardware data available.</p>
            ) : (
              Object.entries(kwGroups).map(([kw, group]) => {
                const kwNum = Number(kw);
                const percent = group.total > 0 ? (group.charging / group.total) * 100 : 0;
                
                return (
                  <div 
                    key={kw} 
                    onClick={() => setSelectedKw(kwNum)}
                    className="group bg-neutral-950 border border-neutral-800 hover:border-ev-green rounded-xl p-4 cursor-pointer transition-all hover:-translate-y-1 hover:shadow-lg"
                  >
                    <div className="flex justify-between items-center mb-2">
                      <div className="flex items-center gap-2">
                        <div className="bg-neutral-800 p-2 rounded-lg group-hover:bg-ev-green/20 transition-colors">
                          <Zap size={18} className="text-ev-green" />
                        </div>
                        <span className="font-bold text-lg">{kwNum} kW</span>
                      </div>
                      <span className="text-sm font-medium bg-neutral-900 px-2 py-1 rounded border border-neutral-800">
                        <span className={group.charging === group.total ? 'text-red-400' : 'text-ev-green'}>{group.charging}</span> / {group.total} in use
                      </span>
                    </div>
                    
                    {/* Mini Progress Bar */}
                    <div className="w-full bg-neutral-800 h-1.5 rounded-full overflow-hidden mt-3">
                      <div 
                        className={`h-full transition-all duration-500 ${percent > 80 ? 'bg-red-500' : percent > 40 ? 'bg-ev-yellow' : 'bg-ev-green'}`}
                        style={{ width: `${percent}%` }}
                      />
                    </div>
                  </div>
                );
              })
            )}
          </div>
        ) : (
          /* STAGE 2: Drill-down Flowchart */
          <div className="h-full flex flex-col">
            <h3 className="text-xs font-bold text-neutral-500 uppercase tracking-widest mb-4">
              {selectedKw}kW Timeline Utilization
            </h3>
            <div className="flex-1 min-h-[300px] w-full -ml-4">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={chartData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#333" vertical={false} />
                  <XAxis dataKey="time" stroke="#666" fontSize={12} tickMargin={10} minTickGap={20} />
                  <YAxis stroke="#666" fontSize={12} unit="%" />
                  <RechartsTooltip 
                    contentStyle={{ backgroundColor: '#171717', border: '1px solid #333', borderRadius: '8px' }}
                    itemStyle={{ color: '#10b981' }}
                  />
                  <Line 
                    type="stepAfter" 
                    dataKey="utilization" 
                    name="Usage %"
                    stroke="#10b981" 
                    strokeWidth={3}
                    dot={false}
                    activeDot={{ r: 6, fill: '#10b981', stroke: '#000', strokeWidth: 2 }}
                  />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
