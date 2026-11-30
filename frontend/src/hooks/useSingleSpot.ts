import { useState } from 'react';
import { apiClient } from '../api/client';
import type { APIBaseResponse } from '../api/client';
import type { SpotAvgUsageRequestDTOV1, SpotAvgUsageResponseDTOV1, SpotAvgUsageDTOV1 } from '../types/api';

export function useSingleSpot() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fetchSingleSpot = async (requestData: SpotAvgUsageRequestDTOV1): Promise<SpotAvgUsageDTOV1 | null> => {
    setLoading(true);
    setError(null);
    try {
      const response = await apiClient.post<APIBaseResponse<SpotAvgUsageResponseDTOV1>>(
        '/spot/ev-boy/avg', 
        requestData
      );
      if (response.data.success) {
        return response.data.data.spot;
      } else {
        setError(response.data.message || 'API returned failure');
        return null;
      }
    } catch (err: any) {
      setError(err.response?.data?.message || err.message || 'Network error');
      return null;
    } finally {
      setLoading(false);
    }
  };

  return { fetchSingleSpot, loading, error, setError };
}
