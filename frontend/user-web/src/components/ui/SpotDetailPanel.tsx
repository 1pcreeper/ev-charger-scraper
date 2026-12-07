import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip as RechartsTooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { ArrowLeft, Download, RotateCw, X, Zap } from 'lucide-react';
import { evBoyApi } from '../../api/evBoyApi';
import { extractErrorMessage } from '../../api/client';
import type {
  ChargerHardwareDTO,
  ChargerHistoryDTO,
  DayTypeFilter,
  SpotDetailResponseDTO,
  SpotHourlyProfileResponseDTO,
  SpotUsageSummaryDTO,
  UsageMetric,
} from '../../types/api';
import {
  formatHktPeriodKeyFromInstant,
  formatPeriodKey,
  formatTierLabel,
  getMetricValue,
  getPeriodUsage,
  localInputToIsoUtc,
} from '../../utils/usage';
import UsageMetricSwitch from './UsageMetricSwitch';

const CHARGER_TIER_COLORS = ['#34d399', '#60a5fa', '#fbbf24', '#f87171', '#a78bfa'];

interface ChargerGroup {
  key: string;
  label: string;
  powerKw: number | null;
  total: number;
  inUseCount: number;
  chargers: ChargerHistoryDTO[];
}

interface SpotDetailPanelProps {
  spot: SpotUsageSummaryDTO | null;
  onClose: () => void;
  selectedPeriodKey: string;
  startTime: string;
  endTime: string;
}

export default function SpotDetailPanel({
  spot,
  onClose,
  selectedPeriodKey,
  startTime,
  endTime,
}: SpotDetailPanelProps) {
  const [detail, setDetail] = useState<SpotDetailResponseDTO | null>(null);
  const [hourlyProfile, setHourlyProfile] = useState<SpotHourlyProfileResponseDTO | null>(null);
  const [historyData, setHistoryData] = useState<ChargerHistoryDTO[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [dayFilter, setDayFilter] = useState<DayTypeFilter>('ALL');
  const [flowMetric, setFlowMetric] = useState<UsageMetric>('chargingKw');
  const [groupMetric, setGroupMetric] = useState<UsageMetric>('chargingKw');
  const [selectedGroupKey, setSelectedGroupKey] = useState<string | null>(null);

  const startIso = useMemo(() => localInputToIsoUtc(startTime), [startTime]);
  const endIso = useMemo(() => localInputToIsoUtc(endTime), [endTime]);

  const loadData = useCallback(async () => {
    if (!spot) return;
    setLoading(true);
    setError(null);
    try {
      const [spotDetail, profile, history] = await Promise.all([
        evBoyApi.getSpotDetail(spot.spotId),
        evBoyApi.getSpotHourlyProfile(spot.spotId, { start: startIso, end: endIso, dayFilter }),
        evBoyApi.getSpotChargersHistory(spot.spotId, { start: startIso, end: endIso }),
      ]);
      setDetail(spotDetail);
      setHourlyProfile(profile);
      setHistoryData(history.chargers);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load spot analytics'));
    } finally {
      setLoading(false);
    }
  }, [spot, startIso, endIso, dayFilter]);

  useEffect(() => {
    setSelectedGroupKey(null);
    if (spot) {
      void loadData();
    }
  }, [spot, loadData]);

  const tierLabels = useMemo(() => {
    if (!hourlyProfile) return [];
    const set = new Set<string>();
    hourlyProfile.hourlyFlow.forEach((bucket) => {
      bucket.tiers.forEach((t) => set.add(t.tierLabel));
    });
    return Array.from(set).sort();
  }, [hourlyProfile]);

  const flowChartData = useMemo(() => {
    if (!hourlyProfile) return [];
    return hourlyProfile.hourlyFlow.map((bucket) => {
      const row: Record<string, string | number> = {
        hour: bucket.hourLabel,
        Overall: getMetricValue(flowMetric, bucket),
      };
      tierLabels.forEach((label) => {
        const tier = bucket.tiers.find((t) => t.tierLabel === label);
        row[label] = tier ? getMetricValue(flowMetric, tier) : 0;
      });
      return row;
    });
  }, [hourlyProfile, tierLabels, flowMetric]);

  const chargerGroups = useMemo(() => {
    const groups: Record<string, ChargerGroup> = {};
    const isHourlyKey = /^\d{10}$/.test(selectedPeriodKey);

    historyData.forEach((entry) => {
      const c: ChargerHardwareDTO = entry.charger;
      const hasPower = c.powerKw !== null && c.powerKw > 0;
      const typeStr = c.chargerType?.trim() || 'Unknown';
      const key = hasPower ? `power:${c.powerKw}` : `type:${typeStr}`;
      const label = hasPower ? `${c.powerKw} kW ${typeStr}` : `${typeStr} Charger`;

      if (!groups[key]) {
        groups[key] = {
          key,
          label,
          powerKw: hasPower ? c.powerKw : null,
          total: 0,
          inUseCount: 0,
          chargers: [],
        };
      }
      groups[key].total += 1;
      groups[key].chargers.push(entry);

      const matchedSnap =
        entry.snapshots.find(
          (snap) => formatHktPeriodKeyFromInstant(snap.scrapedAt, isHourlyKey) === selectedPeriodKey
        ) ?? entry.snapshots[entry.snapshots.length - 1];

      if (matchedSnap?.inUse) {
        groups[key].inUseCount += 1;
      }
    });

    return Object.values(groups).sort(
      (a, b) => (b.powerKw ?? -1) - (a.powerKw ?? -1) || a.label.localeCompare(b.label)
    );
  }, [historyData, selectedPeriodKey]);

  const drilldownChartData = useMemo(() => {
    if (!selectedGroupKey || !hourlyProfile) return [];
    const group = chargerGroups.find((g) => g.key === selectedGroupKey);
    if (!group) return [];
    const matchingTierLabels = new Set(
      group.chargers.map((c) => formatTierLabel(c.charger.chargerType, c.charger.powerKw))
    );

    return hourlyProfile.hourlyFlow.map((bucket) => {
      const matchedTiers = bucket.tiers.filter((t) => matchingTierLabels.has(t.tierLabel));
      const totalSamples = matchedTiers.reduce((acc, t) => acc + t.totalSamples, 0);
      const inUseSamples = matchedTiers.reduce((acc, t) => acc + t.inUseSamples, 0);
      const avgInUse = matchedTiers.reduce((acc, t) => acc + t.avgInUse, 0);
      const avgChargingKw = matchedTiers.reduce((acc, t) => acc + t.avgChargingKw, 0);
      const avgUsageRate = totalSamples > 0 ? inUseSamples / totalSamples : 0;

      return {
        hour: bucket.hourLabel,
        value: getMetricValue(groupMetric, { avgChargingKw, avgInUse, avgUsageRate }),
      };
    });
  }, [selectedGroupKey, hourlyProfile, chargerGroups, groupMetric]);

  if (!spot) return null;

  const selectedPeriodUsage = getPeriodUsage(spot, selectedPeriodKey);
  const selectedGroup = chargerGroups.find((g) => g.key === selectedGroupKey) ?? null;
  const exportUrl = evBoyApi.getHourlyProfileExportUrl(spot.spotId, {
    start: startIso,
    end: endIso,
    dayFilter,
  });

  const metricUnit =
    flowMetric === 'chargingKw' ? ' kW' : flowMetric === 'usageRate' ? '%' : '';

  return (
    <div className="fixed inset-0 z-[100] flex items-center justify-center p-4 bg-black/65 backdrop-blur-sm">
      <div className="bg-slate-900 border border-white/10 rounded-2xl w-full max-w-5xl shadow-2xl overflow-hidden flex flex-col max-h-[88vh]">
        {/* Header */}
        <div className="p-6 border-b border-white/10 flex justify-between items-start bg-slate-900/70">
          <div>
            <div className="flex items-center gap-2.5 flex-wrap">
              <Zap className="text-emerald-400 shrink-0" />
              <h2 className="text-2xl font-bold text-white tracking-wide">{spot.spotName}</h2>
              {detail?.spot.serviceProviderName && (
                <span className="text-xs px-2.5 py-1 rounded-full bg-emerald-400/15 text-emerald-300 border border-emerald-400/30 font-semibold">
                  {detail.spot.serviceProviderName}
                </span>
              )}
            </div>
            <div className="flex flex-wrap gap-2 text-xs text-neutral-400 mt-2">
              <span>{spot.latitude.toFixed(5)}, {spot.longitude.toFixed(5)}</span>
              <span>•</span>
              <span>Spot ID: {spot.spotId}</span>
              {detail?.spot.address && (
                <>
                  <span>•</span>
                  <span>{detail.spot.address}</span>
                </>
              )}
              {detail?.spot.paidFeeDescription && (
                <>
                  <span>•</span>
                  <span className="text-amber-300">{detail.spot.paidFeeDescription}</span>
                </>
              )}
            </div>
            {detail?.spot.plugTypes && detail.spot.plugTypes.length > 0 && (
              <div className="flex flex-wrap gap-1.5 mt-2.5">
                {detail.spot.plugTypes.map((plug) => (
                  <span
                    key={plug}
                    className="text-[11px] font-mono px-2 py-0.5 rounded bg-slate-800 text-neutral-200 border border-white/10"
                  >
                    {plug}
                  </span>
                ))}
              </div>
            )}
          </div>
          <div className="flex items-center gap-2">
            <a
              href={exportUrl}
              className="flex items-center gap-1.5 px-3 py-2 rounded-lg bg-emerald-400/15 hover:bg-emerald-400 text-emerald-300 hover:text-slate-950 border border-emerald-400/30 text-xs font-bold transition"
            >
              <Download size={14} /> Export CSV
            </a>
            <button
              onClick={onClose}
              className="p-2 text-neutral-400 hover:text-white hover:bg-white/10 rounded-full transition-colors"
            >
              <X size={24} />
            </button>
          </div>
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto p-6 custom-scrollbar">
          {loading ? (
            <div className="h-72 flex flex-col items-center justify-center text-white">
              <RotateCw size={36} className="animate-spin text-emerald-400" />
              <p className="mt-4 text-sm text-neutral-300">Loading hourly flow analytics...</p>
            </div>
          ) : error ? (
            <div className="p-4 rounded-xl bg-red-500/10 border border-red-500/40 text-red-300 text-sm">
              {error}
            </div>
          ) : selectedGroup === null ? (
            <div className="space-y-8">
              {/* 24-Hour Daily Usage Per Hour Flow Chart (Option A) */}
              <div>
                <div className="flex flex-wrap justify-between items-start gap-4 mb-4">
                  <div>
                    <h3 className="text-xs font-bold text-neutral-400 uppercase tracking-widest">
                      Daily Usage Per Hour Flow Chart (00:00 – 23:00 HKT)
                    </h3>
                    <p className="text-xs text-neutral-400 mt-1">
                      24-hour average utilization profile across the selected date range
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <div className="flex rounded-lg bg-slate-950/70 p-1 border border-white/10">
                      {(['ALL', 'WEEKDAY', 'WEEKEND'] as DayTypeFilter[]).map((f) => (
                        <button
                          key={f}
                          type="button"
                          onClick={() => setDayFilter(f)}
                          className={`px-3 py-1.5 rounded-md text-xs font-bold transition-colors ${
                            dayFilter === f
                              ? 'bg-blue-500 text-white'
                              : 'text-neutral-400 hover:text-white'
                          }`}
                        >
                          {f === 'ALL' ? 'All Days' : f === 'WEEKDAY' ? 'Weekdays' : 'Weekends'}
                        </button>
                      ))}
                    </div>
                    <UsageMetricSwitch value={flowMetric} onChange={setFlowMetric} includeRate />
                  </div>
                </div>

                {/* KPI Row */}
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mb-5">
                  <div className="bg-slate-800/40 border border-white/10 rounded-xl p-3.5">
                    <p className="text-[11px] uppercase tracking-wider text-neutral-400">Peak Hour (HKT)</p>
                    <p className="text-xl font-black text-emerald-400 mt-1">
                      {hourlyProfile?.peakHourLabel ?? 'No data'}
                    </p>
                  </div>
                  <div className="bg-slate-800/40 border border-white/10 rounded-xl p-3.5">
                    <p className="text-[11px] uppercase tracking-wider text-neutral-400">Peak Avg Load</p>
                    <p className="text-xl font-black text-white mt-1">
                      {(hourlyProfile?.peakAvgChargingKw ?? 0).toFixed(1)} kW
                    </p>
                  </div>
                  <div className="bg-slate-800/40 border border-white/10 rounded-xl p-3.5">
                    <p className="text-[11px] uppercase tracking-wider text-neutral-400">Peak Avg In Use</p>
                    <p className="text-xl font-black text-white mt-1">
                      {(hourlyProfile?.peakAvgInUse ?? 0).toFixed(2)} bays
                    </p>
                  </div>
                  <div className="bg-slate-800/40 border border-white/10 rounded-xl p-3.5">
                    <p className="text-[11px] uppercase tracking-wider text-neutral-400">
                      Selected Slot ({formatPeriodKey(selectedPeriodKey)})
                    </p>
                    <p className="text-xl font-black text-amber-300 mt-1">
                      {selectedPeriodUsage
                        ? selectedPeriodKey === 'OVERALL'
                          ? `${selectedPeriodUsage.chargingHoursPerDay.toFixed(1)} hrs/day (${Math.round(selectedPeriodUsage.avgUsageRate * 100)}%)`
                          : `${Math.round(selectedPeriodUsage.avgUsageRate * 100)}% (${selectedPeriodUsage.totalChargingKw.toFixed(1)} kW)`
                        : 'No data'}
                    </p>
                  </div>
                </div>

                <div className="h-72 bg-slate-950/50 border border-white/10 rounded-xl p-4">
                  <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={flowChartData}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#ffffff10" vertical={false} />
                      <XAxis dataKey="hour" stroke="#9ca3af" fontSize={12} tickLine={false} />
                      <YAxis stroke="#9ca3af" fontSize={12} unit={metricUnit} tickLine={false} />
                      <RechartsTooltip
                        contentStyle={{
                          backgroundColor: 'rgba(15, 23, 42, 0.95)',
                          borderColor: 'rgba(255, 255, 255, 0.12)',
                          borderRadius: '12px',
                        }}
                      />
                      <Legend />
                      <Line
                        type="monotone"
                        dataKey="Overall"
                        name="Overall Spot"
                        stroke="#ffffff"
                        strokeWidth={2.5}
                        dot={false}
                      />
                      {tierLabels.map((label, idx) => (
                        <Line
                          key={label}
                          type="monotone"
                          dataKey={label}
                          name={label}
                          stroke={CHARGER_TIER_COLORS[idx % CHARGER_TIER_COLORS.length]}
                          strokeWidth={2}
                          dot={{ r: 2.5 }}
                        />
                      ))}
                    </LineChart>
                  </ResponsiveContainer>
                </div>
              </div>

              {/* Hardware Status Snapshot Cards */}
              <div>
                <h3 className="text-xs font-bold text-neutral-400 uppercase tracking-widest mb-4">
                  Hardware Tiers (Click a tier to inspect its 24h flow & bays)
                </h3>
                {chargerGroups.length === 0 ? (
                  <p className="text-neutral-500 italic text-sm">No charger hardware recorded yet.</p>
                ) : (
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                    {chargerGroups.map((group) => {
                      const pct = group.total > 0 ? (group.inUseCount / group.total) * 100 : 0;
                      return (
                        <div
                          key={group.key}
                          onClick={() => setSelectedGroupKey(group.key)}
                          className="group bg-slate-800/40 border border-white/10 hover:border-emerald-400 rounded-xl p-5 cursor-pointer transition-all hover:-translate-y-0.5 text-white"
                        >
                          <div className="flex justify-between items-center">
                            <div className="flex items-center gap-3">
                              <div className="bg-slate-900/60 p-2 rounded-lg group-hover:bg-emerald-400/20">
                                <Zap size={18} className="text-emerald-400" />
                              </div>
                              <div>
                                <span className="font-bold text-lg">{group.label}</span>
                                <p className="text-xs text-neutral-400 mt-0.5">
                                  {group.total} charger bays
                                </p>
                              </div>
                            </div>
                            <span className="text-sm font-medium bg-slate-900/60 px-3 py-1 rounded border border-white/5">
                              <span className={group.inUseCount === group.total ? 'text-red-400' : 'text-emerald-400'}>
                                {group.inUseCount}
                              </span>{' '}
                              / {group.total} in use
                            </span>
                          </div>
                          <div className="w-full bg-slate-900/70 h-2 rounded-full overflow-hidden mt-4">
                            <div
                              className={`h-full transition-all duration-500 ${
                                pct > 80 ? 'bg-red-500' : pct > 40 ? 'bg-amber-500' : 'bg-emerald-400'
                              }`}
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                          <p className="text-xs text-neutral-400 mt-2 text-right">
                            Click to view 24h tier flow
                          </p>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            </div>
          ) : (
            /* Stage 2: Tier Drilldown */
            <div className="space-y-6">
              <div className="flex flex-wrap justify-between items-center gap-3">
                <button
                  onClick={() => setSelectedGroupKey(null)}
                  className="flex items-center gap-2 text-sm font-bold text-neutral-300 hover:text-white bg-slate-800 px-3 py-1.5 rounded-lg"
                >
                  <ArrowLeft size={16} /> Back to Spot Overview
                </button>
                <UsageMetricSwitch value={groupMetric} onChange={setGroupMetric} includeRate />
              </div>

              <div>
                <h3 className="text-lg font-bold text-white">{selectedGroup.label} — 24h Hourly Flow</h3>
                <p className="text-xs text-neutral-400 mt-1">
                  Hourly average from {formatPeriodKey(selectedPeriodKey)} range ({dayFilter})
                </p>
              </div>

              <div className="h-72 bg-slate-950/50 border border-white/10 rounded-xl p-4">
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={drilldownChartData}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#ffffff10" vertical={false} />
                    <XAxis dataKey="hour" stroke="#9ca3af" fontSize={12} tickLine={false} />
                    <YAxis
                      stroke="#9ca3af"
                      fontSize={12}
                      unit={groupMetric === 'chargingKw' ? ' kW' : groupMetric === 'usageRate' ? '%' : ''}
                      tickLine={false}
                    />
                    <RechartsTooltip
                      contentStyle={{
                        backgroundColor: 'rgba(15, 23, 42, 0.95)',
                        borderColor: 'rgba(255, 255, 255, 0.12)',
                        borderRadius: '12px',
                      }}
                    />
                    <Line
                      type="monotone"
                      dataKey="value"
                      name={selectedGroup.label}
                      stroke="#34d399"
                      strokeWidth={3}
                      dot={{ r: 3 }}
                    />
                  </LineChart>
                </ResponsiveContainer>
              </div>

              <div>
                <h4 className="text-xs font-bold text-neutral-400 uppercase tracking-widest mb-3">
                  Charger Bays ({selectedGroup.chargers.length})
                </h4>
                <div className="overflow-x-auto border border-white/10 rounded-xl">
                  <table className="w-full text-left text-xs">
                    <thead className="bg-slate-950/70 text-neutral-400 uppercase">
                      <tr>
                        <th className="py-2.5 px-4">Bay</th>
                        <th className="py-2.5 px-4">EV-Boy ID</th>
                        <th className="py-2.5 px-4">Fee</th>
                        <th className="py-2.5 px-4">Latest Status</th>
                        <th className="py-2.5 px-4">Snapshots</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-white/5">
                      {selectedGroup.chargers.map((entry) => {
                        const latest = entry.snapshots[entry.snapshots.length - 1];
                        return (
                          <tr key={entry.charger.chargerId} className="hover:bg-white/5">
                            <td className="py-2.5 px-4 font-bold text-white">
                              {entry.charger.parkingLot || '-'}
                            </td>
                            <td className="py-2.5 px-4 font-mono text-neutral-300">
                              {entry.charger.externalChargerId || '-'}
                            </td>
                            <td className="py-2.5 px-4 text-neutral-300">
                              {entry.charger.chargingFee != null
                                ? `${entry.charger.chargingFee} / ${entry.charger.chargingFeeUnit || '-'}`
                                : '-'}
                            </td>
                            <td className="py-2.5 px-4">
                              {latest ? (
                                <span
                                  className={`px-2 py-0.5 rounded font-bold ${
                                    latest.inUse
                                      ? 'bg-amber-400/15 text-amber-300'
                                      : 'bg-emerald-400/15 text-emerald-300'
                                  }`}
                                >
                                  {latest.inUse ? 'In Use' : 'Available'}
                                  {latest.actualChargingStatus ? ` (${latest.actualChargingStatus})` : ''}
                                </span>
                              ) : (
                                <span className="text-neutral-500">No snapshots</span>
                              )}
                            </td>
                            <td className="py-2.5 px-4 text-neutral-400">{entry.snapshots.length}</td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
