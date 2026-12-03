import { useEffect, useState } from 'react';
import { X, DownloadCloud, Clock, CheckCircle2, RotateCw, AlertCircle, XCircle } from 'lucide-react';
import { getHistory } from '../../utils/db';
import { apiClient } from '../../api/client';

interface DashboardModalProps {
  isOpen: boolean;
  onClose: () => void;
  onOpenSidebar: () => void;
  onLoadHistory: (data: any[]) => void;
}

export default function DashboardModal({ isOpen, onClose, onOpenSidebar, onLoadHistory }: DashboardModalProps) {
  const [view, setView] = useState<'menu' | 'tasks'>('menu');
  const [tasks, setTasks] = useState<any[]>([]);
  const [loadingTasks, setLoadingTasks] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [lastSaved, setLastSaved] = useState<number | null>(null);

  useEffect(() => {
    if (isOpen) {
      setView('menu');
      getHistory('latest-geo').then(record => {
        if (record) setLastSaved(record.timestamp);
      });
    }
  }, [isOpen]);

  const fetchTasks = async () => {
    setLoadingTasks(true);
    setErrorMsg('');
    try {
      const res = await apiClient.get('/spot/ev-boy/tasks');
      if (res.data.success) {
        setTasks(res.data.data || []);
        setView('tasks');
      } else {
        setErrorMsg(res.data.message || 'Failed to fetch tasks');
      }
    } catch (err: any) {
      setErrorMsg(err.message || 'Network error fetching tasks');
    } finally {
      setLoadingTasks(false);
    }
  };

  const handleCancelTask = async (id: string) => {
    try {
      await apiClient.post(`/spot/ev-boy/task/${id}/cancel`);
      fetchTasks(); // Refresh
    } catch (err) {
      console.error(err);
    }
  };

  const handleLoadTask = async (id: string) => {
    try {
      const res = await apiClient.get(`/spot/ev-boy/task/${id}`);
      if (res.data.success && res.data.data?.data) {
        onLoadHistory(res.data.data.data.spots || []);
        onClose();
      } else {
        alert("Task result data is empty or corrupted.");
      }
    } catch (err) {
      console.error(err);
      alert("Failed to load task data.");
    }
  };

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-in fade-in duration-200">
      <div className="bg-neutral-900 border border-neutral-700 rounded-2xl w-full max-w-4xl shadow-2xl overflow-hidden flex flex-col max-h-[85vh]">
        
        <div className="p-6 border-b border-neutral-800 flex justify-between items-center bg-neutral-900/50">
          <div className="flex items-center gap-4">
            {view === 'tasks' && (
              <button onClick={() => setView('menu')} className="text-neutral-400 hover:text-white transition text-sm flex items-center gap-1 font-bold bg-neutral-800 px-3 py-1 rounded">
                ← Back
              </button>
            )}
            <h2 className="text-2xl font-bold text-white tracking-wide">
              {view === 'menu' ? 'Data Source' : 'Task History'}
            </h2>
          </div>
          <button onClick={onClose} className="p-2 text-neutral-400 hover:text-white hover:bg-neutral-800 rounded-full transition">
            <X size={24} />
          </button>
        </div>

        {view === 'menu' ? (
          <div className="p-8 grid grid-cols-1 md:grid-cols-2 gap-6 bg-slate-950 overflow-y-auto">
            <button 
              onClick={() => { onClose(); onOpenSidebar(); }}
              className="group relative flex flex-col items-center justify-center p-8 border-2 border-white/10 hover:border-emerald-400 bg-slate-900/60 backdrop-blur-xl rounded-xl transition-all hover:-translate-y-1 hover:shadow-[0_10px_30px_-10px_rgba(52,211,153,0.3)] text-left"
            >
              <div className="h-16 w-16 bg-slate-800 group-hover:bg-emerald-400/20 rounded-full flex items-center justify-center mb-6 transition-colors">
                <DownloadCloud size={32} className="text-neutral-400 group-hover:text-emerald-400 transition-colors" />
              </div>
              <h3 className="text-xl font-bold text-white mb-2 text-center">Live Fetch</h3>
              <p className="text-neutral-400 text-sm text-center">
                Open the Sidebar to set coordinates, radius, and time bounds for a fresh backend scrape.
              </p>
            </button>

            <button 
              onClick={fetchTasks}
              className="group relative flex flex-col items-center justify-center p-8 border-2 border-white/10 hover:border-amber-400 bg-slate-900/60 backdrop-blur-xl rounded-xl transition-all hover:-translate-y-1 hover:shadow-[0_10px_30px_-10px_rgba(245,158,11,0.3)] text-left cursor-pointer"
            >
              <div className="h-16 w-16 rounded-full flex items-center justify-center mb-6 transition-colors bg-slate-800 group-hover:bg-amber-400/20">
                <Clock size={32} className="transition-colors text-neutral-400 group-hover:text-amber-400" />
              </div>
              <h3 className="text-xl font-bold text-white mb-2 text-center">Task History</h3>
              <p className="text-neutral-400 text-sm text-center mb-4">
                View previously generated heatmaps on the server and load them from the DB cache.
              </p>
              {lastSaved && (
                <span className="inline-flex items-center gap-1 text-xs font-medium text-ev-yellow bg-ev-yellow/10 px-3 py-1 rounded-full border border-ev-yellow/20">
                  Last local cache: {new Date(lastSaved).toLocaleString()}
                </span>
              )}
            </button>
          </div>
        ) : (
          <div className="flex-1 overflow-y-auto bg-neutral-950 p-6">
            {errorMsg && <p className="text-red-400 mb-4 bg-red-900/20 p-3 rounded">{errorMsg}</p>}
            {loadingTasks ? (
              <div className="flex justify-center items-center h-40">
                <RotateCw size={32} className="text-neutral-500 animate-spin" />
              </div>
            ) : tasks.length === 0 ? (
              <p className="text-center text-neutral-500 mt-10">No tasks found.</p>
            ) : (
              <table className="w-full text-left border-collapse text-sm">
                <thead>
                  <tr className="border-b border-neutral-800 text-neutral-400">
                    <th className="py-3 px-4 font-bold uppercase">ID</th>
                    <th className="py-3 px-4 font-bold uppercase">Status</th>
                    <th className="py-3 px-4 font-bold uppercase">Type</th>
                    <th className="py-3 px-4 font-bold uppercase">Created At</th>
                    <th className="py-3 px-4 font-bold uppercase text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {tasks.map((task: any) => (
                    <tr key={task.taskId} className="border-b border-neutral-800/50 hover:bg-neutral-900 transition group">
                      <td className="py-4 px-4 text-neutral-300 font-mono text-xs">{task.taskId.split('-')[0]}</td>
                      <td className="py-4 px-4">
                        {task.status === 'READY' && <span className="inline-flex items-center gap-1 text-emerald-400 bg-emerald-400/10 px-2 py-1 rounded font-bold"><CheckCircle2 size={14}/> READY</span>}
                        {(task.status === 'PENDING' || task.status === 'PROCESSING') && <span className="inline-flex items-center gap-1 text-amber-400 bg-amber-400/10 px-2 py-1 rounded font-bold"><RotateCw size={14} className="animate-spin"/> {task.status}</span>}
                        {task.status === 'FAILED' && <span className="inline-flex items-center gap-1 text-red-400 bg-red-400/10 px-2 py-1 rounded font-bold"><AlertCircle size={14}/> FAILED</span>}
                      </td>
                      <td className="py-4 px-4 text-neutral-400">{task.taskType}</td>
                      <td className="py-4 px-4 text-neutral-400">{new Date(task.createdAt).toLocaleString()}</td>
                      <td className="py-4 px-4 text-right">
                        {task.status === 'READY' && (
                          <button onClick={() => handleLoadTask(task.taskId)} className="bg-ev-green hover:bg-emerald-400 text-black px-4 py-1.5 rounded font-bold transition shadow">
                            Load
                          </button>
                        )}
                        {(task.status === 'PENDING' || task.status === 'PROCESSING') && (
                          <button onClick={() => handleCancelTask(task.taskId)} className="text-red-400 hover:text-white hover:bg-red-500/20 px-3 py-1.5 rounded transition flex items-center gap-1 ml-auto">
                            <XCircle size={16}/> Cancel
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
