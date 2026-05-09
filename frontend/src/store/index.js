import { create } from 'zustand';

export const useAuthStore = create((set) => ({
  token: localStorage.getItem('chess_token'),
  user: JSON.parse(localStorage.getItem('chess_user') || 'null'),
  login: (token, user) => {
    localStorage.setItem('chess_token', token);
    localStorage.setItem('chess_user', JSON.stringify(user));
    set({ token, user });
  },
  logout: () => {
    localStorage.removeItem('chess_token');
    localStorage.removeItem('chess_user');
    set({ token: null, user: null });
  },
}));

export const useGameStore = create((set) => ({
  gameId: null,
  fen: 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1',
  pgn: '',
  status: null,
  playerColor: null,
  currentTurn: 'WHITE',
  engineLevel: null,
  timeControl: null,
  playerTimeMs: 0,
  engineTimeMs: 0,
  moves: [],
  winner: null,
  terminationReason: null,
  isGameOver: false,
  analysisStatus: 'not_started',

  setGameState: (state) => set({ ...state }),
  addMove: (move) => set((s) => ({ moves: [...s.moves, move] })),
  resetGame: () => set({
    gameId: null,
    fen: 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1',
    pgn: '', status: null, playerColor: null, currentTurn: 'WHITE',
    engineLevel: null, timeControl: null, playerTimeMs: 0, engineTimeMs: 0,
    moves: [], winner: null, terminationReason: null, isGameOver: false,
    analysisStatus: 'not_started',
  }),
}));