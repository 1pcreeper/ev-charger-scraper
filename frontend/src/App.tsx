import { BrowserRouter, Routes, Route } from 'react-router-dom';
import MapDashboard from './pages/MapDashboard';

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<MapDashboard />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
