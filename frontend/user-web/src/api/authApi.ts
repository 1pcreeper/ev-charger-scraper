import { apiClient } from './client';
import type { APIBaseResponse, UserPrincipalResponse } from '../types/api';

export const authApi = {
  async login(name: string, password: string): Promise<UserPrincipalResponse> {
    const res = await apiClient.post<APIBaseResponse<{ user: UserPrincipalResponse['user'] }>>(
      '/auth/login',
      { name, password }
    );
    if (!res.data.success) {
      throw new Error(res.data.message || 'Login failed');
    }
    return this.getSession();
  },

  async getSession(): Promise<UserPrincipalResponse> {
    const res = await apiClient.get<APIBaseResponse<UserPrincipalResponse>>('/auth/session');
    if (!res.data.success) {
      throw new Error(res.data.message || 'Session invalid');
    }
    return res.data.data;
  },

  async logout(): Promise<void> {
    await apiClient.post('/auth/logout');
  },
};
