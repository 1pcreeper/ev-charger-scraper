import { useState, useCallback } from 'react';
import { apiClient } from '../api/client';
import type { APIBaseResponse } from '../api/client';
import type { SpotAvgUsageGeoRangeRequestDTOV1, SpotAvgUsagesGeoRangeResponseDTOV1, SpotAvgUsageDTOV1 } from '../types/api';

export function useGeoRangeSpots() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [data, setData] = useState<SpotAvgUsageDTOV1[]>([]);

  const fetchSpots = useCallback(async (requestData: SpotAvgUsageGeoRangeRequestDTOV1) => {
    setLoading(true);
    setError(null);
    try {
      const response = await apiClient.post<APIBaseResponse<SpotAvgUsagesGeoRangeResponseDTOV1>>(
        '/spot/ev-boy/geo-range', 
        requestData
      );
      
      if (response.data.success) {
        const spots = response.data.data.spots || [];
        setData(spots);
        return { success: true, data: spots };
      } else {
        setError(response.data.message || 'API returned failure');
        return { success: false, error: response.data.message || 'API returned failure' };
      }
    } catch (err: any) {
      const errorMsg = err.response?.data?.message || err.message || 'Network error occurred';
      setError(errorMsg);
      return { success: false, error: errorMsg };
    } finally {
      setLoading(false);
    }
  }, []);

  return { data, setData, loading, error, setError, fetchSpots };
}
