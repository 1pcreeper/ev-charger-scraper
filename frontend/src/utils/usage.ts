import type { DailyChargingUsage, SpotAvgUsageDTOV1 } from '../types/api';

export const getDailyUsage = (
  spot: SpotAvgUsageDTOV1,
  date: string
): DailyChargingUsage | null => {
  const daily: DailyChargingUsage | number | undefined = spot.avgUsageByDaily?.[date];
  if (typeof daily === 'number') {
    return { avgUsage: daily, avgInUse: 0, totalChargingKw: 0, chargerTypes: {} };
  }
  return daily ?? null;
};

export const formatUsageDate = (date: string) => {
  if (/^\d{10}$/.test(date)) {
    return `${date.slice(6, 8)}/${date.slice(4, 6)}/${date.slice(0, 4)} ${date.slice(8, 10)}:00`;
  }
  if (!/^\d{8}$/.test(date)) return date;
  return `${date.slice(6, 8)}/${date.slice(4, 6)}/${date.slice(0, 4)}`;
};
