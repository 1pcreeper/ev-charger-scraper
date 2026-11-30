import axios from 'axios';

// The base URL of the FastAPI backend. You can override this in .env (e.g. VITE_API_URL=http://localhost:8000)
const baseURL = import.meta.env.VITE_API_URL || 'http://localhost:8000';

export const apiClient = axios.create({
  baseURL,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Generic API response wrapper matching FastAPI APIBaseResponseDTO
export interface APIBaseResponse<T> {
  success: boolean;
  message: string;
  data: T;
}
