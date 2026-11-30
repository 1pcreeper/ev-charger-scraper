import { useState, useCallback } from 'react';
import { apiClient } from '../api/client';
import type { APIBaseResponse } from '../api/client';
import type { SpotAvgUsageGeoRangeRequestDTOV1, SpotAvgUsagesGeoRangeResponseDTOV1, SpotAvgUsageDTOV1 } from '../types/api';

export function useGeoRangeSpots() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [data, setData] = useState<SpotAvgUsageDTOV1[]>([]);
  const [taskStatus, setTaskStatus] = useState<string | null>(null);

  const fetchSpots = useCallback(async (requestData: SpotAvgUsageGeoRangeRequestDTOV1) => {
    setLoading(true);
    setError(null);
    setTaskStatus('Submitting Task...');
    try {
      // 1. Submit Async Task
      const submitResponse = await apiClient.post<APIBaseResponse<{taskId: string, status: string}>>(
        '/spot/ev-boy/avg/geo-range/async', 
        requestData
      );
      
      if (!submitResponse.data.success) {
        throw new Error(submitResponse.data.message || 'Failed to submit task');
      }

      const taskId = submitResponse.data.data.taskId;
      
      // 2. Poll for Status
      let isDone = false;
      let finalData: SpotAvgUsageDTOV1[] | null = null;
      while (!isDone) {
        await new Promise(resolve => setTimeout(resolve, 2000)); // Poll every 2 seconds
        
        const statusResponse = await apiClient.get<APIBaseResponse<{taskId: string, status: string, data: SpotAvgUsagesGeoRangeResponseDTOV1 | null}>>(
          `/spot/ev-boy/task/${taskId}`
        );
        
        if (!statusResponse.data.success) {
          throw new Error(statusResponse.data.message || 'Failed to check task status');
        }

        const taskInfo = statusResponse.data.data;
        setTaskStatus(`Task Status: ${taskInfo.status}`);
        
        if (taskInfo.status === 'READY') {
          isDone = true;
          finalData = taskInfo.data?.spots || [];
        } else if (taskInfo.status === 'FAILED') {
          throw new Error('Backend task failed to calculate geo range.');
        } else if (taskInfo.status === 'NOT_FOUND') {
          throw new Error('Task was not found on the server.');
        }
      }

      if (finalData) {
        setData(finalData);
        setTaskStatus(null);
        return { success: true, data: finalData };
      }
      return { success: false, error: 'Empty result from completed task' };
    } catch (err: any) {
      const errorMsg = err.response?.data?.message || err.message || 'Network error occurred';
      setError(errorMsg);
      setTaskStatus(null);
      return { success: false, error: errorMsg };
    } finally {
      setLoading(false);
    }
  }, []);

  return { data, setData, loading, error, setError, fetchSpots, taskStatus };
}
