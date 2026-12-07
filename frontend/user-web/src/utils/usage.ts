import type {
  PeriodUsagePointDTO,
  SpotUsageSummaryDTO,
  UsageMetric,
} from '../types/api';

export function formatForInput(d: Date): string {
  const pad = (value: number) => value.toString().padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function localInputToIsoUtc(value: string): string {
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime())
    ? new Date().toISOString()
    : parsed.toISOString();
}

export function getPeriodUsage(
  spot: SpotUsageSummaryDTO,
  periodKey: string
): PeriodUsagePointDTO | null {
  return spot.periods.find((p) => p.periodKey === periodKey) ?? null;
}

export function formatPeriodKey(periodKey: string): string {
  if (periodKey === 'OVERALL') {
    return 'Avg Hours / Day (Full Range)';
  }
  if (/^\d{10}$/.test(periodKey)) {
    return `${periodKey.slice(6, 8)}/${periodKey.slice(4, 6)}/${periodKey.slice(0, 4)} ${periodKey.slice(8, 10)}:00`;
  }
  if (/^\d{8}$/.test(periodKey)) {
    return `${periodKey.slice(6, 8)}/${periodKey.slice(4, 6)}/${periodKey.slice(0, 4)}`;
  }
  return periodKey;
}

export function formatHktPeriodKeyFromInstant(isoInstant: string, hourly: boolean): string {
  const date = new Date(isoInstant);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  const formatter = new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Asia/Hong_Kong',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    hour12: false,
  });
  const parts = Object.fromEntries(
    formatter.formatToParts(date).map((part) => [part.type, part.value])
  );
  const ymd = `${parts.year}${parts.month}${parts.day}`;
  return hourly ? `${ymd}${parts.hour}` : ymd;
}

export function getMetricValue(
  metric: UsageMetric,
  values: {
    avgChargingKw: number;
    avgInUse: number;
    avgUsageRate: number;
    chargingHoursPerDay?: number;
  }
): number {
  switch (metric) {
    case 'chargingKw':
      return values.avgChargingKw;
    case 'inUse':
      return values.avgInUse;
    case 'usageRate':
      return Number((values.avgUsageRate * 100).toFixed(1));
    case 'chargingHoursPerDay':
      return values.chargingHoursPerDay ?? Number((values.avgInUse * 24).toFixed(2));
  }
}

export function getPeriodHeatmapValue(
  metric: UsageMetric,
  period: PeriodUsagePointDTO | null
): number {
  if (!period) return 0;
  return getMetricValue(metric, {
    avgChargingKw: period.totalChargingKw,
    avgInUse: period.avgInUse,
    avgUsageRate: period.avgUsageRate,
    chargingHoursPerDay: period.chargingHoursPerDay,
  });
}

export function formatHeatmapMetricValue(metric: UsageMetric, value: number): string {
  switch (metric) {
    case 'chargingKw':
      return `${value.toFixed(1)} kW`;
    case 'inUse':
      return `${value.toFixed(2)} in use`;
    case 'usageRate':
      return `${value.toFixed(1)}%`;
    case 'chargingHoursPerDay':
      return `${value.toFixed(1)} hrs/day`;
  }
}

export function formatTierLabel(
  chargerType: string | null,
  powerKw: number | null
): string {
  const safeType = chargerType?.trim() || 'Unknown';
  if (powerKw !== null && Number.isFinite(powerKw) && powerKw > 0) {
    return `${powerKw}kW ${safeType}`;
  }
  return safeType;
}
