import { useState, useCallback } from 'react';
import { apiClient } from '../api/client';
import type { APIBaseResponse } from '../api/client';
import type { SpotAvgUsageGeoRangeRequestDTOV1, SpotAvgUsagesMultiGeoResponseDTOV1 } from '../types/api';

export function useGeoRangeSpots() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [data, setData] = useState<any[]>([]);
  const [taskStatus, setTaskStatus] = useState<string | null>(null);

  const pollTask = useCallback(async (taskId: string, isHA: boolean) => {
    let isDone = false;
    let finalData: any[] = [];
    setLoading(true);
    setTaskStatus('Task Status: PROCESSING (Resumed)');
    try {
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
            throw new Error('Backend task failed.');
          } else if (taskInfo.status === 'NOT_FOUND') {
            throw new Error('Task was not found on the server.');
          }
        }
        setData(finalData);
        setTaskStatus(null);
        return { success: true, data: finalData };
    } catch(err: any) {
        const errorMsg = err.message || 'Network error occurred';
        setError(errorMsg);
        setTaskStatus(null);
        return { success: false, error: errorMsg };
    } finally {
        setLoading(false);
    }
  }, []);

  const checkActiveTask = useCallback(async () => {
    try {
       const res = await apiClient.get<APIBaseResponse<any>>('/spot/ev-boy/tasks/active');
       if (res.data.success && res.data.data.taskId) {
           const task = res.data.data;
           if (task.status === 'PENDING' || task.status === 'PROCESSING') {
               const isHA = task.taskType === 'HA_ZONES_USAGE';
               pollTask(task.taskId, isHA);
           }
       }
    } catch(e) {}
  }, [pollTask]);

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
            radiusMeters: requestData.radiusMeters,
            startTime: requestData.startTime,
            endTime: requestData.endTime
          }
        );
        if (!submitResponse.data.success) throw new Error(submitResponse.data.message || 'Failed to submit HA task');
        
        const taskId = submitResponse.data.data.taskId;
        return await pollTask(taskId, isHA);
      } else {
        // Normal Single Geo Range
        const submitResponse = await apiClient.post<APIBaseResponse<{taskId: string, status: string}>>(
          '/spot/ev-boy/avg/geo-range/async', 
          requestData
        );
        
        if (!submitResponse.data.success) throw new Error(submitResponse.data.message || 'Failed to submit task');

        const taskId = submitResponse.data.data.taskId;
        return await pollTask(taskId, isHA);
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

  return { data, setData, loading, error, setError, fetchSpots, taskStatus, checkActiveTask };
}
