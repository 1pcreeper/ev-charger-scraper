import { useState, useEffect } from 'react';
import { LineChart, Line, XAxis, YAxis, Tooltip as RechartsTooltip, ResponsiveContainer, CartesianGrid, Legend } from 'recharts';
import type { SpotAvgUsageDTOV1, SpotChargerDetailDTO } from '../../types/api';
import { X, Zap, RotateCw } from 'lucide-react';
import { useSpotDetail } from '../../hooks/useSpotDetail';
import { formatUsageDate, getDailyUsage } from '../../utils/usage';
import UsageMetricSwitch from './UsageMetricSwitch';
import type { UsageMetric } from './UsageMetricSwitch';

const CHARGER_TYPE_COLORS = ['#34d399', '#60a5fa', '#fbbf24', '#f87171', '#a78bfa'];

const hasPowerData = (charger: SpotChargerDetailDTO) =>
  Number.isFinite(charger.powerKw) && charger.powerKw > 0;

const getChargerType = (charger: SpotChargerDetailDTO) =>
  charger.chargerType?.trim() || 'Unknown';

const getChargerGroupKey = (charger: SpotChargerDetailDTO) =>
  hasPowerData(charger)
    ? `power:${charger.powerKw}`
    : `type:${getChargerType(charger)}`;

const getChargerGroupLabel = (charger: SpotChargerDetailDTO) =>
  hasPowerData(charger)
    ? `${charger.powerKw} kW Charger`
    : `${getChargerType(charger)} Charger`;

interface ChargerGroup {
  total: number;
  charging: number;
  chargers: SpotChargerDetailDTO[];
  label: string;
  powerKw: number | null;
}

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
  const [selectedGroupKey, setSelectedGroupKey] = useState<string | null>(null);
  const [dailyMetric, setDailyMetric] = useState<UsageMetric>('chargingKw');
  const [groupMetric, setGroupMetric] = useState<UsageMetric>('chargingKw');

  useEffect(() => {
    if (spot) {
      setSelectedGroupKey(null);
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
      <div className="fixed inset-0 z-[100] flex items-center justify-center bg-black/60 backdrop-blur-sm">
        <div className="bg-slate-900 border border-white/10 rounded-2xl px-10 py-8 shadow-2xl flex flex-col items-center text-white">
          <RotateCw size={36} className="animate-spin text-emerald-400" />
          <p className="mt-4 text-sm font-medium text-neutral-300">Loading charger details...</p>
        </div>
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
  const isHourly = /^\d{10}$/.test(selectedTime);
  const chargerTypes = Array.from(new Set(
    Object.keys(spot.avgUsageByDaily).flatMap(date =>
      Object.keys(getDailyUsage(spot, date)?.chargerTypes ?? {})
    )
  )).sort();
  const dailyChargingData = Object.keys(spot.avgUsageByDaily).sort().map(date => {
    const dailyUsage = getDailyUsage(spot, date);
    const row: Record<string, string | number> = { date: formatUsageDate(date) };
    chargerTypes.forEach(type => {
      const typeUsage = dailyUsage?.chargerTypes[type];
      row[type] = dailyMetric === 'chargingKw'
        ? typeUsage?.chargingKw ?? 0
        : typeUsage?.avgInUse ?? 0;
    });
    return row;
  });

  // --- Stage 1: Summary Calculation ---
  const chargerGroups: Record<string, ChargerGroup> = {};
  
  if (detailData) {
    detailData.chargers.forEach(c => {
      const groupKey = getChargerGroupKey(c);
      if (!chargerGroups[groupKey]) {
        chargerGroups[groupKey] = {
          total: 0,
          charging: 0,
          chargers: [],
          label: getChargerGroupLabel(c),
          powerKw: hasPowerData(c) ? c.powerKw : null
        };
      }
      chargerGroups[groupKey].total += 1;
      chargerGroups[groupKey].chargers.push(c);
      
      const snapshot = c.history.find(h =>
        h.time.slice(0, 10).replaceAll('-', '') === selectedTime.replaceAll('-', '')
      );

      if (snapshot && !snapshot.isAvailable) {
        chargerGroups[groupKey].charging += 1;
      }
    });
  }

  // --- Stage 2: Drill-down Chart Calculation ---
  let chartData: { time: string; inUse: number; chargingKw: number }[] = [];
  if (selectedGroupKey !== null && detailData) {
    const chargersForGroup = chargerGroups[selectedGroupKey]?.chargers ?? [];
    const dailyTotals: Record<string, { snapshots: number; inUse: number; chargingKw: number }> = {};

    chargersForGroup.forEach(charger => {
      charger.history.forEach(snapshot => {
        const date = snapshot.time.slice(0, 10).replaceAll('-', '');
        if (!dailyTotals[date]) {
          dailyTotals[date] = { snapshots: 0, inUse: 0, chargingKw: 0 };
        }
        dailyTotals[date].snapshots += 1;
        if (!snapshot.isAvailable) {
          dailyTotals[date].inUse += 1;
          dailyTotals[date].chargingKw += snapshot.chargingKw ?? 0;
        }
      });
    });

    chartData = Object.entries(dailyTotals)
      .sort(([dateA], [dateB]) => dateA.localeCompare(dateB))
      .map(([date, totals]) => ({
        time: formatUsageDate(date),
        inUse: Number(((totals.inUse / totals.snapshots) * chargersForGroup.length).toFixed(2)),
        chargingKw: Number((totals.chargingKw / totals.snapshots).toFixed(2))
      }));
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
        {selectedGroupKey === null ? (
          /* STAGE 1: Summary List */
          <div className="p-6">
            <div className="mb-8">
              <div className="flex flex-wrap justify-between items-start gap-3 mb-4">
                <div>
                  <h3 className="text-xs font-bold text-neutral-500 uppercase tracking-widest">
                    {isHourly ? 'Hourly' : 'Daily'} Charging by Charger Type
                  </h3>
                  <p className="text-xs text-neutral-400 mt-2">
                    Average charging power and in-use charger count by power and type
                  </p>
                </div>
                <UsageMetricSwitch value={dailyMetric} onChange={setDailyMetric} />
              </div>
              {selectedDailyUsage ? (
                <>
                  <div className="flex flex-wrap gap-4 mb-4 text-sm">
                    <span className="text-neutral-400">
                      {formatUsageDate(selectedTime)}:
                      <strong className="text-white ml-2">
                        {dailyMetric === 'chargingKw'
                          ? `${selectedDailyUsage.totalChargingKw.toFixed(1)} kW`
                          : `${selectedDailyUsage.avgInUse.toFixed(1)} chargers in use`}
                      </strong>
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
                            <YAxis
                              stroke="#9ca3af"
                              fontSize={12}
                              unit={dailyMetric === 'chargingKw' ? ' kW' : ''}
                              tickLine={false}
                            />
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
                          const averageInUse = typeUsage?.avgInUse ?? 0;
                          return (
                            <div key={type} className="bg-slate-800/40 border border-white/10 rounded-lg p-4">
                              <p className="font-bold" style={{ color: CHARGER_TYPE_COLORS[index % CHARGER_TYPE_COLORS.length] }}>{type}</p>
                              <p className="text-xl font-black text-white mt-2">
                                {dailyMetric === 'chargingKw'
                                  ? `${(typeUsage?.chargingKw ?? 0).toFixed(1)} kW`
                                  : `${averageInUse.toFixed(1)} in use`}
                              </p>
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
            
            {Object.keys(chargerGroups).length === 0 ? (
               <p className="text-neutral-500 italic text-sm">No charger hardware data available.</p>
            ) : (
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {Object.entries(chargerGroups)
                  .sort(([, groupA], [, groupB]) =>
                    (groupB.powerKw ?? -1) - (groupA.powerKw ?? -1) ||
                    groupA.label.localeCompare(groupB.label)
                  )
                  .map(([groupKey, group]) => {
                    const percent = (group.charging / group.total) * 100;
                    const groupTypes = Array.from(new Set(group.chargers.map(getChargerType))).sort();
                    
                    return (
                      <div 
                        key={groupKey}
                        onClick={() => setSelectedGroupKey(groupKey)}
                        className="group bg-slate-800/40 border border-white/10 hover:border-emerald-400 rounded-xl p-5 cursor-pointer transition-all hover:-translate-y-1 hover:shadow-lg text-white"
                      >
                        <div className="flex justify-between items-center mb-2">
                          <div className="flex items-center gap-2">
                            <div className="bg-slate-900/50 p-2 rounded-lg group-hover:bg-emerald-400/20 transition-colors">
                              <Zap size={18} className="text-emerald-400" />
                            </div>
                            <div>
                              <span className="font-bold text-lg">{group.label}</span>
                              <p className="text-xs text-neutral-400 mt-1">Type: {groupTypes.join(' / ')}</p>
                            </div>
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
                        <p className="text-xs text-neutral-400 mt-2 text-right">Click to view daily usage</p>
                      </div>
                    );
                })}
              </div>
            )}
          </div>
        ) : (
          /* STAGE 2: Drill-down Flowchart */
          <div className="h-full flex flex-col">
            <div className="flex flex-wrap justify-between items-start gap-3 mb-4">
              <div>
                <h3 className="text-xs font-bold text-neutral-500 uppercase tracking-widest">
                  {chargerGroups[selectedGroupKey]?.label} Daily Usage
                </h3>
                <p className="text-xs text-neutral-400 mt-2">Daily average for this hardware group</p>
              </div>
              <UsageMetricSwitch value={groupMetric} onChange={setGroupMetric} />
            </div>
            <div className="flex-1 min-h-[300px] w-full -ml-4">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={chartData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#ffffff10" vertical={false} />
                  <XAxis dataKey="time" stroke="#9ca3af" fontSize={12} tickMargin={10} minTickGap={20} axisLine={{stroke: '#ffffff10'}} tickLine={false} />
                  <YAxis
                    stroke="#9ca3af"
                    fontSize={12}
                    unit={groupMetric === 'chargingKw' ? ' kW' : ''}
                    axisLine={{stroke: '#ffffff10'}}
                    tickLine={false}
                  />
                  <RechartsTooltip 
                    contentStyle={{ backgroundColor: 'rgba(15, 23, 42, 0.9)', borderColor: 'rgba(255, 255, 255, 0.1)', borderRadius: '12px', backdropFilter: 'blur(16px)' }}
                    itemStyle={{ color: '#34d399' }}
                  />
                  <Line 
                    type="monotone"
                    dataKey={groupMetric}
                    name={groupMetric === 'chargingKw' ? 'Avg. charging kW' : 'Avg. chargers in use'}
                    stroke="#34d399" 
                    strokeWidth={3}
                    dot={true}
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
