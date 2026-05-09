import { useState, useEffect, useRef } from 'react';

const formatTime = (ms) => {
  if (ms <= 0) return '0:00';
  const totalSeconds = Math.floor(ms / 1000);
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}:${seconds.toString().padStart(2, '0')}`;
};

export default function ChessClock({
  playerTimeMs,
  engineTimeMs,
  isPlayerTurn,
  isGameOver,
  isThinking,  // NEW prop — clock pauses while engine is computing
}) {
  const [livePlayerMs, setLivePlayerMs] = useState(playerTimeMs);
  const [liveEngineMs, setLiveEngineMs] = useState(engineTimeMs);
  const lastTickRef = useRef(Date.now());
  const intervalRef = useRef(null);

  // Sync when backend sends updated times after each move
  useEffect(() => {
    setLivePlayerMs(playerTimeMs);
    setLiveEngineMs(engineTimeMs);
    lastTickRef.current = Date.now();
  }, [playerTimeMs, engineTimeMs]);

  useEffect(() => {
    // Stop clock if game over OR engine is computing (neither clock ticks during API call)
    if (isGameOver || isThinking) {
      clearInterval(intervalRef.current);
      return;
    }

    intervalRef.current = setInterval(() => {
      const now = Date.now();
      const elapsed = now - lastTickRef.current;
      lastTickRef.current = now;

      if (isPlayerTurn) {
        setLivePlayerMs(prev => Math.max(0, prev - elapsed));
      } else {
        setLiveEngineMs(prev => Math.max(0, prev - elapsed));
      }
    }, 100);

    return () => clearInterval(intervalRef.current);
  }, [isPlayerTurn, isGameOver, isThinking]);

  const ClockFace = ({ timeMs, isActive, label }) => {
    const isLow = timeMs < 30000 && timeMs > 0;
    return (
      <div className={`flex flex-col items-center justify-center rounded-xl px-6 py-4
        border transition-all duration-300
        ${isActive && !isGameOver && !isThinking
          ? 'border-chess-accent bg-chess-accent/10 shadow-lg shadow-chess-accent/20'
          : 'border-chess-border bg-chess-surface'
        }`}>
        <span className="text-xs text-chess-text-dim uppercase tracking-widest mb-1">
          {label}
        </span>
        <span className={`font-mono text-4xl font-medium tracking-tight transition-colors
          ${isActive && !isGameOver && !isThinking
            ? 'text-chess-accent'
            : 'text-chess-text-dim'}
          ${isLow && isActive && !isThinking ? 'clock-urgent' : ''}`}>
          {formatTime(timeMs)}
        </span>
        <div className={`mt-2 w-2 h-2 rounded-full transition-all duration-300
          ${isActive && !isGameOver && !isThinking
            ? 'bg-chess-accent animate-pulse'
            : 'bg-chess-border'}`}
        />
      </div>
    );
  };

  return (
    <div className="flex flex-col gap-3">
      <ClockFace timeMs={liveEngineMs} isActive={!isPlayerTurn} label="Engine"/>
      <ClockFace timeMs={livePlayerMs} isActive={isPlayerTurn} label="You"/>
    </div>
  );
}