import { useState } from 'react';
import { apiClient } from '../api/client';
import type { APIBaseResponse } from '../api/client';

export function useScraper() {
  const [scraping, setScraping] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const runScraper = async () => {
    setScraping(true);
    setMessage(null);
    setError(null);
    try {
      const response = await apiClient.post<APIBaseResponse<string>>('/scraper/ev-boy/once');
      if (response.data.success) {
        setMessage(response.data.data);
      } else {
        setError(response.data.message || 'Scraper failed');
      }
    } catch (err: any) {
      setError(err.response?.data?.message || err.message || 'Network error triggering scraper');
    } finally {
      setScraping(false);
    }
  };

  return { runScraper, scraping, message, error, setMessage, setError };
}
