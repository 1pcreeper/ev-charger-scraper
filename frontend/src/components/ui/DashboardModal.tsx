import { useEffect, useState } from 'react';
import { X, DownloadCloud, Clock } from 'lucide-react';
import { getHistory } from '../../utils/db';

interface DashboardModalProps {
  isOpen: boolean;
  onClose: () => void;
  onFetchLive: () => void;
  onLoadHistory: (data: any[]) => void;
}

export default function DashboardModal({ isOpen, onClose, onFetchLive, onLoadHistory }: DashboardModalProps) {
  const [lastSaved, setLastSaved] = useState<number | null>(null);

  // Check IDB for previous data when modal opens
  useEffect(() => {
    if (isOpen) {
      getHistory('latest-geo').then(record => {
        if (record) setLastSaved(record.timestamp);
      });
    }
  }, [isOpen]);

  if (!isOpen) return null;

  const handleLoadHistory = async () => {
    const record = await getHistory('latest-geo');
    if (record && record.data) {
      onLoadHistory(record.data);
      onClose();
    }
  };

  const handleFetchLive = () => {
    onFetchLive();
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-in fade-in duration-200">
      <div className="bg-neutral-900 border border-neutral-700 rounded-2xl w-full max-w-3xl shadow-2xl overflow-hidden flex flex-col">
        {/* Header */}
        <div className="p-6 border-b border-neutral-800 flex justify-between items-center bg-neutral-900/50">
          <h2 className="text-2xl font-bold text-white tracking-wide">Data Source</h2>
          <button onClick={onClose} className="p-2 text-neutral-400 hover:text-white hover:bg-neutral-800 rounded-full transition">
            <X size={24} />
          </button>
        </div>

        {/* Content (Cards) */}
        <div className="p-8 grid grid-cols-1 md:grid-cols-2 gap-6 bg-neutral-950">
          
          {/* Card 1: Fetch Live */}
          <button 
            onClick={handleFetchLive}
            className="group relative flex flex-col items-center justify-center p-8 border-2 border-neutral-800 hover:border-ev-green bg-neutral-900 rounded-xl transition-all hover:-translate-y-1 hover:shadow-[0_10px_30px_-10px_rgba(16,185,129,0.3)] text-left"
          >
            <div className="h-16 w-16 bg-neutral-800 group-hover:bg-ev-green/20 rounded-full flex items-center justify-center mb-6 transition-colors">
              <DownloadCloud size={32} className="text-neutral-400 group-hover:text-ev-green transition-colors" />
            </div>
            <h3 className="text-xl font-bold text-white mb-2 text-center">Live Fetch</h3>
            <p className="text-neutral-400 text-sm text-center">
              Query the FastAPI backend for real-time EV station usage within a 50km radius.
            </p>
          </button>

          {/* Card 2: Load History */}
          <button 
            onClick={handleLoadHistory}
            disabled={!lastSaved}
            className={`group relative flex flex-col items-center justify-center p-8 border-2 border-neutral-800 rounded-xl transition-all text-left
              ${lastSaved 
                ? 'hover:border-ev-yellow bg-neutral-900 hover:-translate-y-1 hover:shadow-[0_10px_30px_-10px_rgba(245,158,11,0.3)] cursor-pointer' 
                : 'opacity-50 cursor-not-allowed bg-neutral-950'}`}
          >
            <div className={`h-16 w-16 rounded-full flex items-center justify-center mb-6 transition-colors
              ${lastSaved ? 'bg-neutral-800 group-hover:bg-ev-yellow/20' : 'bg-neutral-900'}`}>
              <Clock size={32} className={`transition-colors ${lastSaved ? 'text-neutral-400 group-hover:text-ev-yellow' : 'text-neutral-600'}`} />
            </div>
            <h3 className="text-xl font-bold text-white mb-2 text-center">Cached History</h3>
            <p className="text-neutral-400 text-sm text-center mb-4">
              Load previously fetched data stored offline in IndexedDB.
            </p>
            {lastSaved ? (
              <span className="inline-flex items-center gap-1 text-xs font-medium text-ev-yellow bg-ev-yellow/10 px-3 py-1 rounded-full">
                Last saved: {new Date(lastSaved).toLocaleString()}
              </span>
            ) : (
              <span className="inline-flex items-center gap-1 text-xs font-medium text-neutral-500 bg-neutral-800 px-3 py-1 rounded-full">
                No history found
              </span>
            )}
          </button>

        </div>
      </div>
    </div>
  );
}
