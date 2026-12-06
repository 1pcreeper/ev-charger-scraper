import { useEffect, useState } from 'react';
import { AlertCircle, CheckCircle2, RotateCw, X } from 'lucide-react';
import { evBoyApi } from '../../api/evBoyApi';
import { extractErrorMessage } from '../../api/client';
import type { ScrapeRunDTO } from '../../types/api';

interface ScrapeHistoryModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export default function ScrapeHistoryModal({ isOpen, onClose }: ScrapeHistoryModalProps) {
  const [runs, setRuns] = useState<ScrapeRunDTO[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!isOpen) return;
    setLoading(true);
    setError(null);
    evBoyApi
      .getScrapeHistory(0, 25)
      .then((page) => setRuns(page.content))
      .catch((err) => setError(extractErrorMessage(err, 'Failed to load scrape history')))
      .finally(() => setLoading(false));
  }, [isOpen]);

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-[70] flex items-center justify-center p-4 bg-black/65 backdrop-blur-sm">
      <div className="bg-slate-900 border border-white/10 rounded-2xl w-full max-w-4xl shadow-2xl overflow-hidden flex flex-col max-h-[85vh]">
        <div className="p-5 border-b border-white/10 flex justify-between items-center">
          <h2 className="text-xl font-bold text-white">EV-Boy 15-Minute Scrape Runs</h2>
          <button
            onClick={onClose}
            className="p-2 text-neutral-400 hover:text-white hover:bg-white/10 rounded-full transition"
          >
            <X size={22} />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-5 custom-scrollbar">
          {error && (
            <div className="p-3 mb-4 rounded-lg bg-red-500/10 border border-red-500/40 text-red-300 text-sm">
              {error}
            </div>
          )}
          {loading ? (
            <div className="h-40 flex items-center justify-center">
              <RotateCw size={28} className="animate-spin text-emerald-400" />
            </div>
          ) : runs.length === 0 ? (
            <p className="text-center text-neutral-500 py-10">No scrape runs recorded yet.</p>
          ) : (
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-white/10 text-neutral-400 uppercase">
                  <th className="py-2.5 px-3">ID</th>
                  <th className="py-2.5 px-3">Status</th>
                  <th className="py-2.5 px-3">Trigger</th>
                  <th className="py-2.5 px-3">Scraped At</th>
                  <th className="py-2.5 px-3">Spots / Chargers</th>
                  <th className="py-2.5 px-3">Duration</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/5">
                {runs.map((run) => (
                  <tr key={run.id} className="hover:bg-white/5">
                    <td className="py-3 px-3 font-mono text-neutral-300">#{run.id}</td>
                    <td className="py-3 px-3">
                      {run.status === 'READY' && (
                        <span className="inline-flex items-center gap-1 text-emerald-400 bg-emerald-400/10 px-2 py-0.5 rounded font-bold">
                          <CheckCircle2 size={12} /> READY
                        </span>
                      )}
                      {run.status === 'RUNNING' && (
                        <span className="inline-flex items-center gap-1 text-amber-400 bg-amber-400/10 px-2 py-0.5 rounded font-bold">
                          <RotateCw size={12} className="animate-spin" /> RUNNING
                        </span>
                      )}
                      {run.status === 'FAILED' && (
                        <span
                          title={run.errorMessage ?? undefined}
                          className="inline-flex items-center gap-1 text-red-400 bg-red-400/10 px-2 py-0.5 rounded font-bold"
                        >
                          <AlertCircle size={12} /> FAILED
                        </span>
                      )}
                    </td>
                    <td className="py-3 px-3 text-neutral-300">{run.triggerSource}</td>
                    <td className="py-3 px-3 text-neutral-300">
                      {new Date(run.scrapedAt).toLocaleString()}
                    </td>
                    <td className="py-3 px-3 text-neutral-300">
                      {run.spotCount} / {run.chargerCount}
                    </td>
                    <td className="py-3 px-3 text-neutral-400">
                      {run.durationMs != null ? `${run.durationMs} ms` : '-'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </div>
    </div>
  );
}
