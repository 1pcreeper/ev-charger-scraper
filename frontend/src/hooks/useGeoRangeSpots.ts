import { useState, useCallback } from 'react';
import { apiClient } from '../api/client';
import type { APIBaseResponse } from '../api/client';
import type { SpotAvgUsageGeoRangeRequestDTOV1, SpotAvgUsagesMultiGeoResponseDTOV1, SpotAvgUsageDTOV1 } from '../types/api';

import { HA_ZONES } from '../config/haZones';

export function useGeoRangeSpots() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [data, setData] = useState<SpotAvgUsageDTOV1[]>([]);
  const [taskStatus, setTaskStatus] = useState<string | null>(null);

  const fetchSpots = useCallback(async (requestData: SpotAvgUsageGeoRangeRequestDTOV1, isHA: boolean = false) => {
    setLoading(true);
    setError(null);
    setTaskStatus('Submitting Task...');
    try {
      if (isHA) {
        // Multi-zone Async query (No map pick needed)
        const submitResponse = await apiClient.post<APIBaseResponse<{taskId: string, status: string}>>(
          '/spot/ev-boy/ha-zones/async',
          {
            zones: HA_ZONES.map(z => ({id: z.id, lat: z.lat, long: z.long})),
            radiusMeters: requestData.radiusMeters,
            startTime: requestData.startTime,
            endTime: requestData.endTime
          }
        );
        if (!submitResponse.data.success) throw new Error(submitResponse.data.message || 'Failed to submit HA task');
        
        const taskId = submitResponse.data.data.taskId;
        let isDone = false;
        let finalData: SpotAvgUsageDTOV1[] = [];
        while (!isDone) {
          await new Promise(resolve => setTimeout(resolve, 2000));
          const statusResponse = await apiClient.get<APIBaseResponse<any>>(`/spot/ev-boy/task/${taskId}`);
          if (!statusResponse.data.success) throw new Error(statusResponse.data.message);
          
          const taskInfo = statusResponse.data.data;
          setTaskStatus(`Task Status: ${taskInfo.status}`);
          
          if (taskInfo.status === 'READY') {
            isDone = true;
            finalData = taskInfo.data?.spots || [];
          } else if (taskInfo.status === 'FAILED') {
            throw new Error('Backend task failed to calculate multi geo range.');
          }
        }
        
        setData(finalData);
        setTaskStatus(null);
        return { success: true, data: finalData };
      } else {
        // Normal Single Geo Range
        const submitResponse = await apiClient.post<APIBaseResponse<{taskId: string, status: string}>>(
          '/spot/ev-boy/avg/geo-range/async', 
          requestData
        );
        
        if (!submitResponse.data.success) throw new Error(submitResponse.data.message || 'Failed to submit task');

        const taskId = submitResponse.data.data.taskId;
        
        let isDone = false;
        let finalData: SpotAvgUsageDTOV1[] = [];
        while (!isDone) {
          await new Promise(resolve => setTimeout(resolve, 2000));
          
          const statusResponse = await apiClient.get<APIBaseResponse<{taskId: string, status: string, data: SpotAvgUsagesMultiGeoResponseDTOV1 | null}>>(
            `/spot/ev-boy/task/${taskId}`
          );
          
          if (!statusResponse.data.success) throw new Error(statusResponse.data.message || 'Failed to check task status');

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

        setData(finalData);
        setTaskStatus(null);
        return { success: true, data: finalData };
      }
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
