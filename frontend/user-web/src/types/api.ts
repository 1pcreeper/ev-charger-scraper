export type TimeGranularity = 'DAY' | 'HOUR' | 'OVERALL';
export type DayTypeFilter = 'ALL' | 'WEEKDAY' | 'WEEKEND';
export type UsageMetric = 'chargingKw' | 'inUse' | 'usageRate' | 'chargingHoursPerDay';

export interface APIBaseResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

export interface PaginationBaseResponse<T> {
  content: T[];
  pageNumber: number;
  pageSize: number;
  totalPages: number;
  totalElements: number;
}

export interface UserResponse {
  id: number;
  name: string;
  active: boolean;
}

export interface UserPrincipalResponse {
  user: UserResponse;
  roles: string[];
}

export interface ChargerTierUsageDTO {
  tierLabel: string;
  chargerType: string;
  powerKw: number | null;
  avgUsageRate: number;
  avgInUse: number;
  avgChargingKw: number;
  chargingHoursPerDay: number;
  hoursPerBayPerDay: number;
  totalSamples: number;
  inUseSamples: number;
}

export interface PeriodUsagePointDTO {
  periodKey: string;
  avgUsageRate: number;
  avgInUse: number;
  totalChargingKw: number;
  chargingHoursPerDay: number;
  hoursPerBayPerDay: number;
  chargerTiers: ChargerTierUsageDTO[];
}

export interface SpotUsageSummaryDTO {
  spotId: number;
  spotName: string;
  regionCode: number | null;
  serviceProviderName: string | null;
  address: string | null;
  latitude: number;
  longitude: number;
  distanceMeters: number | null;
  linkedZoneCode: string | null;
  linkedZoneName: string | null;
  totalChargers: number;
  periods: PeriodUsagePointDTO[];
}

export interface GeoUsageOverviewResponseDTO {
  searchLat: number | null;
  searchLng: number | null;
  radiusMeters: number;
  start: string;
  end: string;
  granularity: TimeGranularity;
  timezone: string;
  spots: SpotUsageSummaryDTO[];
}

export interface SpotSummaryDTO {
  spotId: number;
  spotName: string;
  regionCode: number | null;
  serviceProviderName: string | null;
  latitude: number;
  longitude: number;
  address: string | null;
  parkingInstructions: string | null;
  plugTypes: string[];
  chargerTypesSummary: string | null;
  isFreeParkingWhenCharging: boolean | null;
  isPaidChargeExist: boolean | null;
  isFreeChargeExist: boolean | null;
  freeOrPaidDescription: string | null;
  paidFeeDescription: string | null;
  lastSeenAt: string | null;
  active: boolean;
}

export interface ChargerHardwareDTO {
  chargerId: number;
  externalChargerId: string | null;
  parkingLot: string | null;
  chargerType: string | null;
  chargerTypeWithPower: string | null;
  powerKw: number | null;
  chargingFee: number | null;
  chargingFeeUnit: string | null;
  active: boolean;
}

export interface SpotDetailResponseDTO {
  spot: SpotSummaryDTO;
  chargers: ChargerHardwareDTO[];
}

export interface HourlyFlowBucketDTO {
  hour: number;
  hourLabel: string;
  avgUsageRate: number;
  avgInUse: number;
  avgChargingKw: number;
  sampleScrapes: number;
  tiers: ChargerTierUsageDTO[];
}

export interface SpotHourlyProfileResponseDTO {
  spotId: number;
  spotName: string;
  start: string;
  end: string;
  dayFilter: DayTypeFilter;
  timezone: string;
  peakHour: number | null;
  peakHourLabel: string | null;
  peakAvgChargingKw: number;
  peakAvgInUse: number;
  hourlyFlow: HourlyFlowBucketDTO[];
}

export interface SpotUsageTimelineResponseDTO {
  spotId: number;
  spotName: string;
  start: string;
  end: string;
  granularity: TimeGranularity;
  timezone: string;
  periods: PeriodUsagePointDTO[];
}

export interface ChargerSnapshotPointDTO {
  scrapedAt: string;
  available: boolean;
  inUse: boolean;
  fakeAvailableStatus: boolean;
  actualChargingStatus: string | null;
  chargingFee: number | null;
  chargingFeeUnit: string | null;
}

export interface ChargerHistoryDTO {
  charger: ChargerHardwareDTO;
  snapshots: ChargerSnapshotPointDTO[];
}

export interface SpotChargersHistoryResponseDTO {
  spotId: number;
  start: string;
  end: string;
  chargers: ChargerHistoryDTO[];
}

export interface HaZoneDTO {
  id: number;
  zoneCode: string;
  name: string;
  latitude: number;
  longitude: number;
  active: boolean;
}

export interface ScrapeRunDTO {
  id: number;
  scrapedAt: string;
  completedAt: string | null;
  status: 'RUNNING' | 'READY' | 'FAILED';
  triggerSource: 'STARTUP' | 'SCHEDULED' | 'MANUAL';
  spotCount: number;
  chargerCount: number;
  durationMs: number | null;
  errorMessage: string | null;
}
