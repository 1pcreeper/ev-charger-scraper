import { useState, useEffect } from 'react';
import { LineChart, Line, XAxis, YAxis, Tooltip as RechartsTooltip, ResponsiveContainer, CartesianGrid, Legend } from 'recharts';
import type { SpotAvgUsageDTOV1, SpotChargerDetailDTO } from '../../types/api';
import { X, Zap, RotateCw } from 'lucide-react';
import { useSpotDetail } from '../../hooks/useSpotDetail';
import { formatUsageDate, getDailyUsage } from '../../utils/usage';

const CHARGER_TYPE_COLORS = ['#34d399', '#60a5fa', '#fbbf24', '#f87171', '#a78bfa'];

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
      <div className="absolute top-0 right-0 h-full w-full max-w-sm bg-slate-900/60 backdrop-blur-xl border-l border-white/10 p-6 z-20 text-white flex items-center justify-center">
        <RotateCw size={32} className="animate-spin text-emerald-400" />
      </div>
    );
  }
  
  if (error) {
    return (
      <div className="absolute top-0 right-0 h-full w-full max-w-sm bg-slate-900/60 backdrop-blur-xl border-l border-white/10 p-6 z-20 text-red-400">
         <button onClick={onClose} className="absolute top-4 right-4 p-2 hover:bg-white/10 rounded-full transition-colors"><X size={20} /></button>
         <p>Error: {error}</p>
      </div>
    );
  }

  const selectedDailyUsage = getDailyUsage(spot, selectedTime);
  const chargerTypes = Array.from(new Set(
    Object.keys(spot.avgUsageByDaily).flatMap(date =>
      Object.keys(getDailyUsage(spot, date)?.chargerTypes ?? {})
    )
  )).sort();
  const dailyChargingData = Object.keys(spot.avgUsageByDaily).sort().map(date => {
    const dailyUsage = getDailyUsage(spot, date);
    const row: Record<string, string | number> = { date: formatUsageDate(date) };
    chargerTypes.forEach(type => {
      row[type] = dailyUsage?.chargerTypes[type]?.chargingKw ?? 0;
    });
    return row;
  });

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
      // The API history array should have ISO strings, so we match just the time part YYYY-MM-DD
      const snapshot = c.history.find(h => {
         const t = new Date(h.time);
         const timeStr = `${t.getFullYear()}-${(t.getMonth()+1).toString().padStart(2, '0')}-${t.getDate().toString().padStart(2, '0')}`;
         return timeStr.replaceAll('-', '') === selectedTime.replaceAll('-', '');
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
         const t = new Date(chargersForKw[0].history[index].time);
         const timeStr = `${t.getFullYear()}-${(t.getMonth()+1).toString().padStart(2, '0')}-${t.getDate().toString().padStart(2, '0')}`;
         const d: any = { time: timeStr };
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
    <div className="fixed inset-0 z-[100] flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-in fade-in duration-200">
      <div className="bg-slate-900 border border-white/10 rounded-2xl w-full max-w-4xl shadow-2xl overflow-hidden flex flex-col max-h-[85vh]">
        
        <div className="p-6 border-b border-white/10 flex justify-between items-start bg-slate-900/50">
          <div>
            <h2 className="text-2xl font-bold text-white tracking-wide flex items-center gap-2">
              <Zap className="text-emerald-400" />
              {spot.spotName}
            </h2>
            <div className="flex gap-2 text-sm text-neutral-400 mt-2">
              <span>{spot.lat.toFixed(4)}, {spot.long.toFixed(4)}</span>
              <span>•</span>
              <span>ID: {spot.spotId}</span>
            </div>
          </div>
          <button onClick={onClose} className="p-2 text-neutral-400 hover:text-white hover:bg-white/10 rounded-full transition-colors">
            <X size={24} />
          </button>
        </div>

      <div className="flex-1 overflow-y-auto custom-scrollbar">
        {selectedKw === null ? (
          /* STAGE 1: Summary List */
          <div className="p-6">
            <div className="mb-8">
              <h3 className="text-xs font-bold text-neutral-500 uppercase tracking-widest mb-4">
                Daily Charging by Charger Type
              </h3>
              {selectedDailyUsage ? (
                <>
                  <div className="flex flex-wrap gap-4 mb-4 text-sm">
                    <span className="text-neutral-400">
                      {formatUsageDate(selectedTime)}:
                      <strong className="text-white ml-2">{selectedDailyUsage.totalChargingKw.toFixed(1)} kW</strong>
                    </span>
                    <span className="text-neutral-400">
                      Utilization:
                      <strong className="text-emerald-400 ml-2">{Math.round(selectedDailyUsage.avgUsage * 100)}%</strong>
                    </span>
                  </div>
                  {chargerTypes.length > 0 && (
                    <>
                      <div className="h-64 mb-4">
                        <ResponsiveContainer width="100%" height="100%">
                          <LineChart data={dailyChargingData}>
                            <CartesianGrid strokeDasharray="3 3" stroke="#ffffff10" vertical={false} />
                            <XAxis dataKey="date" stroke="#9ca3af" fontSize={12} tickLine={false} />
                            <YAxis stroke="#9ca3af" fontSize={12} unit=" kW" tickLine={false} />
                            <RechartsTooltip
                              contentStyle={{ backgroundColor: 'rgba(15, 23, 42, 0.9)', borderColor: 'rgba(255, 255, 255, 0.1)', borderRadius: '12px' }}
                            />
                            <Legend />
                            {chargerTypes.map((type, index) => (
                              <Line
                                key={type}
                                type="monotone"
                                dataKey={type}
                                name={type}
                                stroke={CHARGER_TYPE_COLORS[index % CHARGER_TYPE_COLORS.length]}
                                strokeWidth={2}
                                dot={true}
                              />
                            ))}
                          </LineChart>
                        </ResponsiveContainer>
                      </div>
                      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                        {chargerTypes.map((type, index) => {
                          const typeUsage = selectedDailyUsage.chargerTypes[type];
                          return (
                            <div key={type} className="bg-slate-800/40 border border-white/10 rounded-lg p-4">
                              <p className="font-bold" style={{ color: CHARGER_TYPE_COLORS[index % CHARGER_TYPE_COLORS.length] }}>{type}</p>
                              <p className="text-xl font-black text-white mt-2">{(typeUsage?.chargingKw ?? 0).toFixed(1)} kW</p>
                              <p className="text-xs text-neutral-400 mt-1">{Math.round((typeUsage?.avgUsage ?? 0) * 100)}% utilization</p>
                            </div>
                          );
                        })}
                      </div>
                    </>
                  )}
                </>
              ) : (
                <p className="text-neutral-500 italic text-sm mb-6">No charging data for the selected day.</p>
              )}
            </div>

            <h3 className="text-xs font-bold text-neutral-500 uppercase tracking-widest mb-4">
              Hardware Status Snapshot
            </h3>
            
            {Object.keys(kwGroups).length === 0 ? (
               <p className="text-neutral-500 italic text-sm">No charger hardware data available.</p>
            ) : (
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {Object.entries(kwGroups)
                  .sort(([kwA], [kwB]) => Number(kwB) - Number(kwA))
                  .map(([kw, group]) => {
                    const percent = (group.charging / group.total) * 100;
                    const kwNum = Number(kw);
                    
                    return (
                      <div 
                        key={kw} 
                        onClick={() => setSelectedKw(kwNum)}
                        className="group bg-slate-800/40 border border-white/10 hover:border-emerald-400 rounded-xl p-5 cursor-pointer transition-all hover:-translate-y-1 hover:shadow-lg text-white"
                      >
                        <div className="flex justify-between items-center mb-2">
                          <div className="flex items-center gap-2">
                            <div className="bg-slate-900/50 p-2 rounded-lg group-hover:bg-emerald-400/20 transition-colors">
                              <Zap size={18} className="text-emerald-400" />
                            </div>
                            <span className="font-bold text-lg">{kwNum} kW Charger</span>
                          </div>
                          <span className="text-sm font-medium bg-slate-900/50 px-3 py-1 rounded border border-white/5">
                            <span className={group.charging === group.total ? 'text-red-400' : 'text-emerald-400'}>{group.charging}</span> / {group.total} in use
                          </span>
                        </div>
                        
                        {/* Mini Progress Bar */}
                        <div className="w-full bg-slate-900/50 h-2 rounded-full overflow-hidden mt-4">
                          <div 
                            className={`h-full transition-all duration-500 ${percent > 80 ? 'bg-red-500' : percent > 40 ? 'bg-amber-500' : 'bg-emerald-400'}`}
                            style={{ width: `${percent}%` }}
                          />
                        </div>
                        <p className="text-xs text-neutral-400 mt-2 text-right">Click to view 24h timeline</p>
                      </div>
                    );
                })}
              </div>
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
                  <CartesianGrid strokeDasharray="3 3" stroke="#ffffff10" vertical={false} />
                  <XAxis dataKey="time" stroke="#9ca3af" fontSize={12} tickMargin={10} minTickGap={20} axisLine={{stroke: '#ffffff10'}} tickLine={false} />
                  <YAxis stroke="#9ca3af" fontSize={12} unit="%" axisLine={{stroke: '#ffffff10'}} tickLine={false} />
                  <RechartsTooltip 
                    contentStyle={{ backgroundColor: 'rgba(15, 23, 42, 0.9)', borderColor: 'rgba(255, 255, 255, 0.1)', borderRadius: '12px', backdropFilter: 'blur(16px)' }}
                    itemStyle={{ color: '#34d399' }}
                  />
                  <Line 
                    type="stepAfter" 
                    dataKey="utilization" 
                    name="Usage %"
                    stroke="#34d399" 
                    strokeWidth={3}
                    dot={false}
                    activeDot={{ r: 6, fill: '#34d399', stroke: '#0f172a', strokeWidth: 2 }}
                  />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </div>
        )}
        </div>
      </div>
    </div>
  );
}
