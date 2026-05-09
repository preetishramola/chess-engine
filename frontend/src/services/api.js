import axios from 'axios';

const api = axios.create({
  baseURL: 'http://localhost:8080/api',
  headers: { 'Content-Type': 'application/json' },
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('chess_token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

api.interceptors.response.use(
  (res) => res,
  (err) => {
    if (err.response?.status === 401) {
      localStorage.removeItem('chess_token');
      window.location.href = '/login';
    }
    return Promise.reject(err);
  }
);

export const authAPI = {
  register: (data) => api.post('/auth/register', data),
  login: (data) => api.post('/auth/login', data),
};

export const gameAPI = {
  startGame: (data) => api.post('/game/start', data),
  makeMove: (gameId, data) => api.post(`/game/${gameId}/move`, data),
  getGameState: (gameId) => api.get(`/game/${gameId}`),
  resign: (gameId) => api.post(`/game/${gameId}/resign`),
  offerDraw: (gameId) => api.post(`/game/${gameId}/draw`),
};

export const analysisAPI = {
  getAnalysis: (gameId) => api.get(`/game/${gameId}/analysis`),
};

export const userAPI = {
  getProfile: () => api.get('/user/profile'),
  getGameHistory: (page = 0, size = 10) => api.get(`/user/games?page=${page}&size=${size}`),
};

export default api;