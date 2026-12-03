export interface ChargerTypeDailyUsage {
  avgUsage: number;
  chargingKw: number;
}

export interface DailyChargingUsage {
  avgUsage: number;
  totalChargingKw: number;
  chargerTypes: Record<string, ChargerTypeDailyUsage>;
}

export interface SpotAvgUsageDTOV1 {
  spotId: number;
  spotName: string;
  long: number;
  lat: number;
  avgUsageByDaily: Record<string, DailyChargingUsage>;
}

export interface ChargerHistorySnapshot {
  time: string;
  isAvailable: boolean;
  chargingStatus: string | null;
  chargingKw: number | null;
}

export interface SpotChargerDetailDTO {
  chargerId: number;
  webId: string;
  powerKw: number;
  chargerType: string | null;
  history: ChargerHistorySnapshot[];
}

export interface SpotChargerDetailResponseDTOV1 {
  spotId: number;
  chargers: SpotChargerDetailDTO[];
}

export interface SpotAvgUsageWithZoneDTOV1 extends SpotAvgUsageDTOV1 {
  linkedZoneId: string;
  linkedZoneName: string;
}

export interface SpotAvgUsagesMultiGeoResponseDTOV1 {
  spots: SpotAvgUsageWithZoneDTOV1[];
}

export interface SpotAvgUsageGeoRangeRequestDTOV1 {
  long: number;
  lat: number;
  radiusMeters: number;
  startTime: string; // ISO datetime
  endTime: string; // ISO datetime
}

export interface SpotAvgUsageRequestDTOV1 {
  spotId: number;
  startTime: string;
  endTime: string;
}

export interface SpotAvgUsageResponseDTOV1 {
  spot: SpotAvgUsageDTOV1;
}
