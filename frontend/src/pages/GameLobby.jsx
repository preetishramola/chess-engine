import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { gameAPI } from '../services/api';
import { useGameStore } from '../store';
import toast from 'react-hot-toast';

const ENGINE_LEVELS = [
  { value: 'BEGINNER', label: 'Beginner', range: '600–800', emoji: '🌱',
    active: 'border-green-500 bg-green-500/10' },
  { value: 'INTERMEDIATE', label: 'Intermediate', range: '800–1200', emoji: '⚡',
    active: 'border-blue-500 bg-blue-500/10' },
  { value: 'ADVANCED_INTERMEDIATE', label: 'Adv. Intermediate', range: '1200–1800', emoji: '🔥',
    active: 'border-yellow-500 bg-yellow-500/10' },
  { value: 'ADVANCED', label: 'Advanced', range: '1800–2500', emoji: '👑',
    active: 'border-red-500 bg-red-500/10' },
];

const TIME_CONTROLS = [
  { value: 'BLITZ_3', label: '3 min', category: 'Blitz', emoji: '⚡' },
  { value: 'BLITZ_5', label: '5 min', category: 'Blitz', emoji: '⚡' },
  { value: 'RAPID_10', label: '10 min', category: 'Rapid', emoji: '⏱' },
  { value: 'RAPID_15', label: '15 min', category: 'Rapid', emoji: '⏱' },
  { value: 'RAPID_30', label: '30 min', category: 'Rapid', emoji: '🕐' },
];

const COLORS = [
  { value: 'WHITE', label: 'White', emoji: '♙' },
  { value: 'BLACK', label: 'Black', emoji: '♟' },
  { value: null, label: 'Random', emoji: '🎲' },
];

export default function GameLobby() {
  const navigate = useNavigate();
  const { setGameState } = useGameStore();
  const [engineLevel, setEngineLevel] = useState('INTERMEDIATE');
  const [timeControl, setTimeControl] = useState('RAPID_10');
  const [playerColor, setPlayerColor] = useState(null);
  const [loading, setLoading] = useState(false);

  const handleStartGame = async () => {
    setLoading(true);
    try {
      const res = await gameAPI.startGame({ engineLevel, timeControl, playerColor });
      const game = res.data;
      setGameState({
        gameId: game.gameId,
        fen: game.fen,
        pgn: game.pgn || '',
        status: game.status,
        playerColor: game.playerColor,
        currentTurn: game.currentTurn,
        engineLevel: game.engineLevel,
        timeControl: game.timeControl,
        playerTimeMs: game.playerTimeRemainingMs,
        engineTimeMs: game.engineTimeRemainingMs,
        isGameOver: false,
        moves: [],
      });
      navigate('/game');
    } catch (err) {
      toast.error(err.response?.data?.message || 'Failed to start game');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-chess-bg flex items-center justify-center p-6">
      <div className="w-full max-w-2xl animate-fade-in">
        <div className="text-center mb-10">
          <h1 className="font-display text-5xl text-chess-text mb-2">
            Chess <span className="text-chess-accent">Engine</span>
          </h1>
          <p className="text-chess-text-dim text-sm">
            Play against Stockfish 18 · Get AI coaching after every game
          </p>
        </div>

        {/* Engine Level */}
        <div className="mb-8">
          <h2 className="text-xs uppercase tracking-widest text-chess-text-dim mb-3">
            Engine Level
          </h2>
          <div className="grid grid-cols-2 gap-3">
            {ENGINE_LEVELS.map((level) => (
              <button key={level.value} onClick={() => setEngineLevel(level.value)}
                className={`p-4 rounded-xl border text-left transition-all duration-200
                  ${engineLevel === level.value
                    ? level.active
                    : 'border-chess-border bg-chess-surface hover:border-chess-accent/40'
                  }`}
              >
                <div className="flex items-start gap-3">
                  <span className="text-2xl">{level.emoji}</span>
                  <div>
                    <div className="font-semibold text-chess-text text-sm">{level.label}</div>
                    <div className="font-mono text-xs text-chess-text-dim mt-0.5">{level.range}</div>
                  </div>
                </div>
              </button>
            ))}
          </div>
        </div>

        {/* Time Control */}
        <div className="mb-8">
          <h2 className="text-xs uppercase tracking-widest text-chess-text-dim mb-3">
            Time Control
          </h2>
          <div className="flex gap-2 flex-wrap">
            {TIME_CONTROLS.map((tc) => (
              <button key={tc.value} onClick={() => setTimeControl(tc.value)}
                className={`flex items-center gap-2 px-4 py-2.5 rounded-xl border text-sm
                  transition-all duration-200
                  ${timeControl === tc.value
                    ? 'border-chess-accent bg-chess-accent/10 text-chess-accent'
                    : 'border-chess-border bg-chess-surface text-chess-text-dim hover:border-chess-accent/40'
                  }`}
              >
                <span>{tc.emoji}</span>
                <span className="font-medium">{tc.label}</span>
                <span className="text-xs opacity-60">{tc.category}</span>
              </button>
            ))}
          </div>
        </div>

        {/* Color */}
        <div className="mb-10">
          <h2 className="text-xs uppercase tracking-widest text-chess-text-dim mb-3">Play As</h2>
          <div className="flex gap-3">
            {COLORS.map((c) => (
              <button key={String(c.value)} onClick={() => setPlayerColor(c.value)}
                className={`flex-1 flex items-center justify-center gap-2 py-3 rounded-xl border
                  text-sm transition-all duration-200
                  ${playerColor === c.value
                    ? 'border-chess-accent bg-chess-accent/10 text-chess-accent'
                    : 'border-chess-border bg-chess-surface text-chess-text-dim hover:border-chess-accent/40'
                  }`}
              >
                <span className="text-xl">{c.emoji}</span>
                <span>{c.label}</span>
              </button>
            ))}
          </div>
        </div>

        <button onClick={handleStartGame} disabled={loading}
          className="w-full py-4 rounded-2xl bg-chess-accent text-chess-bg font-display
                     text-xl hover:bg-chess-accent/90 transition-all duration-200
                     hover:shadow-xl hover:shadow-chess-accent/25 disabled:opacity-50"
        >
          {loading ? 'Setting up...' : 'Start Game →'}
        </button>

        <div className="flex justify-center gap-6 mt-6">
          <button onClick={() => { localStorage.clear(); navigate('/login'); }}
            className="text-xs text-chess-text-dim hover:text-chess-red transition-colors">
            Logout
          </button>
        </div>
      </div>
    </div>
  );
}