import { API_BASE_URL, apiClient } from './client';
import type {
  APIBaseResponse,
  DayTypeFilter,
  GeoUsageOverviewResponseDTO,
  HaZoneDTO,
  PaginationBaseResponse,
  ScrapeRunDTO,
  SpotChargersHistoryResponseDTO,
  SpotDetailResponseDTO,
  SpotHourlyProfileResponseDTO,
  SpotSummaryDTO,
  SpotUsageTimelineResponseDTO,
  TimeGranularity,
} from '../types/api';

export const evBoyApi = {
  async searchSpots(params: {
    q?: string;
    regionCode?: number;
    page?: number;
    size?: number;
  }): Promise<PaginationBaseResponse<SpotSummaryDTO>> {
    const res = await apiClient.get<APIBaseResponse<PaginationBaseResponse<SpotSummaryDTO>>>(
      '/spots',
      { params }
    );
    return res.data.data;
  },

  async getSpotDetail(spotId: number): Promise<SpotDetailResponseDTO> {
    const res = await apiClient.get<APIBaseResponse<SpotDetailResponseDTO>>(
      `/spots/${spotId}`
    );
    return res.data.data;
  },

  async findNearbySpots(params: {
    lat: number;
    lng: number;
    radiusMeters: number;
    start: string;
    end: string;
    granularity: TimeGranularity;
  }): Promise<GeoUsageOverviewResponseDTO> {
    const res = await apiClient.get<APIBaseResponse<GeoUsageOverviewResponseDTO>>(
      '/spots/nearby',
      { params }
    );
    return res.data.data;
  },

  async findHaNearbySpots(params: {
    radiusMeters: number;
    zoneCode?: string;
    start: string;
    end: string;
    granularity: TimeGranularity;
  }): Promise<GeoUsageOverviewResponseDTO> {
    const res = await apiClient.get<APIBaseResponse<GeoUsageOverviewResponseDTO>>(
      '/spots/ha-nearby',
      { params }
    );
    return res.data.data;
  },

  async getSpotTimeline(
    spotId: number,
    params: { start: string; end: string; granularity: TimeGranularity }
  ): Promise<SpotUsageTimelineResponseDTO> {
    const res = await apiClient.get<APIBaseResponse<SpotUsageTimelineResponseDTO>>(
      `/spots/${spotId}/usage/timeline`,
      { params }
    );
    return res.data.data;
  },

  async getSpotHourlyProfile(
    spotId: number,
    params: { start: string; end: string; dayFilter: DayTypeFilter }
  ): Promise<SpotHourlyProfileResponseDTO> {
    const res = await apiClient.get<APIBaseResponse<SpotHourlyProfileResponseDTO>>(
      `/spots/${spotId}/usage/hourly-profile`,
      { params }
    );
    return res.data.data;
  },

  getHourlyProfileExportUrl(
    spotId: number,
    params: { start: string; end: string; dayFilter: DayTypeFilter }
  ): string {
    const qs = new URLSearchParams({
      start: params.start,
      end: params.end,
      dayFilter: params.dayFilter,
    });
    return `${API_BASE_URL}/spots/${spotId}/usage/hourly-profile/export?${qs.toString()}`;
  },

  async getSpotChargersHistory(
    spotId: number,
    params: { start: string; end: string }
  ): Promise<SpotChargersHistoryResponseDTO> {
    const res = await apiClient.get<APIBaseResponse<SpotChargersHistoryResponseDTO>>(
      `/spots/${spotId}/chargers/history`,
      { params }
    );
    return res.data.data;
  },

  async getHaZones(): Promise<HaZoneDTO[]> {
    const res = await apiClient.get<APIBaseResponse<HaZoneDTO[]>>('/ha-zones');
    return res.data.data;
  },

  async getLatestScrape(): Promise<ScrapeRunDTO | null> {
    try {
      const res = await apiClient.get<APIBaseResponse<ScrapeRunDTO>>('/scrapes/latest');
      return res.data.data;
    } catch {
      return null;
    }
  },

  async getScrapeHistory(page = 0, size = 20): Promise<PaginationBaseResponse<ScrapeRunDTO>> {
    const res = await apiClient.get<APIBaseResponse<PaginationBaseResponse<ScrapeRunDTO>>>(
      '/scrapes',
      { params: { page, size } }
    );
    return res.data.data;
  },

  async triggerScrape(): Promise<ScrapeRunDTO> {
    const res = await apiClient.post<APIBaseResponse<ScrapeRunDTO>>('/scrapes/trigger');
    return res.data.data;
  },
};
