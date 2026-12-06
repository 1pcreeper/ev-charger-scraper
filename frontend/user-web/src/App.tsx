import { useEffect, useState } from 'react';
import { RotateCw } from 'lucide-react';
import { authApi } from './api/authApi';
import { setUnauthorizedHandler } from './api/client';
import LoginScreen from './components/ui/LoginScreen';
import MapDashboard from './pages/MapDashboard';
import type { UserPrincipalResponse } from './types/api';

export default function App() {
  const [principal, setPrincipal] = useState<UserPrincipalResponse | null>(null);
  const [checkingSession, setCheckingSession] = useState(true);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      setPrincipal(null);
    });
    authApi
      .getSession()
      .then((res) => setPrincipal(res))
      .catch(() => setPrincipal(null))
      .finally(() => setCheckingSession(false));

    return () => setUnauthorizedHandler(null);
  }, []);

  const handleLogout = async () => {
    try {
      await authApi.logout();
    } finally {
      setPrincipal(null);
    }
  };

  if (checkingSession) {
    return (
      <div className="h-screen w-screen bg-slate-950 flex items-center justify-center">
        <RotateCw size={32} className="animate-spin text-emerald-400" />
      </div>
    );
  }

  if (!principal) {
    return <LoginScreen onSuccess={setPrincipal} />;
  }

  return <MapDashboard principal={principal} onLogout={() => void handleLogout()} />;
}
