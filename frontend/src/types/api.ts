export interface SpotAvgUsageDTOV1 {
  spotId: number;
  spotName: string;
  long: number;
  lat: number;
  avgUsageByDaily: Record<string, number>;
}

export interface SpotAvgUsagesGeoRangeResponseDTOV1 {
  searchLong: number;
  searchLat: number;
  spots: SpotAvgUsageDTOV1[];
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
