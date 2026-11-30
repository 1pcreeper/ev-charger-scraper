import { useState, useCallback } from 'react';
import { apiClient } from '../api/client';
import type { APIBaseResponse } from '../api/client';
import type { SpotAvgUsageRequestDTOV1, SpotChargerDetailResponseDTOV1 } from '../types/api';

export function useSpotDetail() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [detailData, setDetailData] = useState<SpotChargerDetailResponseDTOV1 | null>(null);

  const fetchSpotDetail = useCallback(async (requestData: SpotAvgUsageRequestDTOV1) => {
    setLoading(true);
    setError(null);
    try {
      const response = await apiClient.post<APIBaseResponse<SpotChargerDetailResponseDTOV1>>(
        '/spot/ev-boy/spot-detail', 
        requestData
      );
      if (response.data.success) {
        setDetailData(response.data.data);
      } else {
        setError(response.data.message || 'API returned failure');
      }
    } catch (err: any) {
      setError(err.response?.data?.message || err.message || 'Network error occurred');
    } finally {
      setLoading(false);
    }
  }, []);

  return { detailData, setDetailData, loading, error, fetchSpotDetail };
}
