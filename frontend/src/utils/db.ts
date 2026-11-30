import { openDB } from 'idb';
import type { DBSchema, IDBPDatabase } from 'idb';
import type { SpotAvgUsageDTOV1 } from '../types/api';

interface EVBoyDB extends DBSchema {
  history: {
    key: string;
    value: {
      id: string;
      timestamp: number;
      data: SpotAvgUsageDTOV1[];
    };
  };
}

let dbPromise: Promise<IDBPDatabase<EVBoyDB>> | null = null;

export const initDB = () => {
  if (!dbPromise) {
    dbPromise = openDB<EVBoyDB>('ev-boy-db', 1, {
      upgrade(db) {
        if (!db.objectStoreNames.contains('history')) {
          db.createObjectStore('history', { keyPath: 'id' });
        }
      },
    });
  }
  return dbPromise;
};

export const saveHistory = async (id: string, data: SpotAvgUsageDTOV1[]) => {
  const db = await initDB();
  await db.put('history', { id, timestamp: Date.now(), data });
};

export const getHistory = async (id: string) => {
  const db = await initDB();
  return await db.get('history', id);
};
