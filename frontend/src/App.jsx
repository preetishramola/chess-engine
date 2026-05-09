import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { Toaster } from 'react-hot-toast';
import { LoginPage, RegisterPage } from './pages/AuthPages';
import GameLobby from './pages/GameLobby';
import GamePage from './pages/GamePage';
import AnalysisPage from './pages/AnalysisPage';

function ProtectedRoute({ children }) {
  const token = localStorage.getItem('chess_token');
  if (!token) return <Navigate to="/login" replace />;
  return children;
}

export default function App() {
  return (
    <BrowserRouter>
      <Toaster
        position="top-center"
        toastOptions={{
          style: {
            background: '#1A1A1A',
            color: '#E8E0D0',
            border: '1px solid #2A2A2A',
            fontFamily: "'DM Sans', sans-serif",
            fontSize: '14px',
          },
          success: { iconTheme: { primary: '#4CAF82', secondary: '#0F0F0F' } },
          error: { iconTheme: { primary: '#E05252', secondary: '#0F0F0F' } },
        }}
      />
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/" element={<ProtectedRoute><GameLobby /></ProtectedRoute>} />
        <Route path="/game" element={<ProtectedRoute><GamePage /></ProtectedRoute>} />
        <Route path="/analysis/:gameId" element={<ProtectedRoute><AnalysisPage /></ProtectedRoute>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}