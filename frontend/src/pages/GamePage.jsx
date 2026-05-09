import { useState, useCallback, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Chessboard } from 'react-chessboard';
import { Chess } from 'chess.js';
import toast from 'react-hot-toast';
import { gameAPI } from '../services/api';
import { useGameStore } from '../store';
import ChessClock from '../components/ChessClock';
import MoveHistory from '../components/MoveHistory';
import GameOverModal from '../components/GameOverModal';

export default function GamePage() {
  const navigate = useNavigate();
  const {
    gameId, fen, pgn, status, playerColor, currentTurn,
    engineLevel, timeControl, playerTimeMs, engineTimeMs,
    moves, winner, terminationReason, isGameOver,
    setGameState, addMove, resetGame,
  } = useGameStore();

  const [chess] = useState(() => {
    const c = new Chess();
    try { if (fen) c.load(fen); } catch(e) {}
    return c;
  });
  const [currentFen, setCurrentFen] = useState(fen);
  const [isThinking, setIsThinking] = useState(false);
  const [lastMoveSquares, setLastMoveSquares] = useState({});
  const [moveFeedback, setMoveFeedback] = useState(null);
  const [showResignConfirm, setShowResignConfirm] = useState(false);

  useEffect(() => {
    if (!gameId) navigate('/');
  }, [gameId, navigate]);

  useEffect(() => {
    try { chess.load(fen); setCurrentFen(fen); } catch(e) {}
  }, [fen]);

  // Poll the server every 4 s to detect game endings triggered outside of a move
  // (e.g. timeout detected by the scheduled timer, or opponent action).
  useEffect(() => {
    if (!gameId || isGameOver) return;
    const interval = setInterval(async () => {
      if (isThinking) return; // skip while a move is in flight
      try {
        const res = await gameAPI.getGameState(gameId);
        const data = res.data;
        if (data.status !== 'IN_PROGRESS') {
          setGameState({
            fen: data.fen,
            status: data.status,
            winner: data.winner,
            terminationReason: data.terminationReason,
            playerTimeMs: data.playerTimeRemainingMs,
            engineTimeMs: data.engineTimeRemainingMs,
            isGameOver: true,
          });
          try { chess.load(data.fen); setCurrentFen(data.fen); } catch(e) {}
          clearInterval(interval);
        } else {
          setGameState({
            playerTimeMs: data.playerTimeRemainingMs,
            engineTimeMs: data.engineTimeRemainingMs,
          });
        }
      } catch (_) { /* ignore transient errors */ }
    }, 4000);
    return () => clearInterval(interval);
  }, [gameId, isGameOver, isThinking, setGameState, chess]);

  const isPlayerTurn = currentTurn === playerColor && !isGameOver;
  const boardOrientation = playerColor === 'BLACK' ? 'black' : 'white';

  const classificationColor = {
    BRILLIANT: '#27ae60', BEST: '#2ecc71', EXCELLENT: '#82e0aa',
    GOOD: '#aaa', INACCURACY: '#f39c12', MISTAKE: '#e67e22', BLUNDER: '#e74c3c',
  };
  const classificationSymbol = {
    BRILLIANT: '!!', BEST: '!', EXCELLENT: '✓',
    GOOD: '·', INACCURACY: '?!', MISTAKE: '?', BLUNDER: '??',
  };

  const onDrop = useCallback(async (sourceSquare, targetSquare, piece) => {
    if (!isPlayerTurn || isThinking || isGameOver) return false;

    const isPawn = piece?.[1]?.toLowerCase() === 'p';
    const isPromotionRank = targetSquare[1] === '8' || targetSquare[1] === '1';
    const promotion = isPawn && isPromotionRank ? 'q' : '';
    const fullUci = `${sourceSquare}${targetSquare}${promotion}`;

    let localMove;
    try {
      localMove = chess.move({ from: sourceSquare, to: targetSquare, promotion: promotion || 'q' });
      if (!localMove) return false;
    } catch(e) { return false; }

    setCurrentFen(chess.fen());
    setLastMoveSquares({
      [sourceSquare]: { background: 'rgba(205,209,110,0.5)' },
      [targetSquare]: { background: 'rgba(205,209,110,0.5)' },
    });
    setIsThinking(true);

    try {
      const res = await gameAPI.makeMove(gameId, { move: fullUci });
      const data = res.data;

      if (data.playerMoveClassification) {
        const cls = data.playerMoveClassification;
        setMoveFeedback({
          symbol: classificationSymbol[cls] || '·',
          color: classificationColor[cls] || '#aaa',
          label: cls,
          cpLoss: data.playerCentipawnLoss,
        });
        setTimeout(() => setMoveFeedback(null), 2500);
      }

      addMove({
        san: localMove.san,
        move: fullUci,
        classification: data.playerMoveClassification,
        cpLoss: data.playerCentipawnLoss,
        isEngine: false,
      });

      if (data.engineMove) {
        addMove({ san: data.engineMove, move: data.engineMove, isEngine: true });
      }

      setGameState({
        fen: data.fen,
        pgn: data.pgn || pgn,
        status: data.gameStatus,
        currentTurn: data.currentTurn,
        playerTimeMs: data.playerTimeRemainingMs,
        engineTimeMs: data.engineTimeRemainingMs,
        winner: data.winner,
        terminationReason: data.terminationReason,
        isGameOver: data.gameStatus !== 'IN_PROGRESS',
      });

      try { chess.load(data.fen); setCurrentFen(data.fen); } catch(e) {}

      if (data.engineMove?.length >= 4) {
        setLastMoveSquares({
          [data.engineMove.slice(0,2)]: { background: 'rgba(91,155,213,0.4)' },
          [data.engineMove.slice(2,4)]: { background: 'rgba(91,155,213,0.4)' },
        });
      }

      if (data.isCheck && data.gameStatus === 'IN_PROGRESS') {
        toast('Check! ⚠️', { style: { background: '#1A1A1A', color: '#E8E0D0' } });
      }

    } catch(err) {
      chess.undo();
      setCurrentFen(chess.fen());
      toast.error(err.response?.data?.message || 'Invalid move');
    } finally {
      setIsThinking(false);
    }
    return true;
  }, [isPlayerTurn, isThinking, isGameOver, gameId, chess, pgn, setGameState, addMove]);

  const handleResign = async () => {
    try {
      const res = await gameAPI.resign(gameId);
      const data = res.data;
      setGameState({
        fen: data.fen,
        status: data.status,
        winner: data.winner,
        terminationReason: data.terminationReason,
        playerTimeMs: data.playerTimeRemainingMs,
        engineTimeMs: data.engineTimeRemainingMs,
        isGameOver: true,
      });
    } catch(err) { toast.error('Could not resign'); }
    setShowResignConfirm(false);
  };

  const handleOfferDraw = async () => {
    try {
      const res = await gameAPI.offerDraw(gameId);
      if (res.data.status !== 'IN_PROGRESS') {
        setGameState({ ...res.data, isGameOver: true });
        toast.success('Draw agreed!');
      } else {
        toast('Engine declined the draw 🤖');
      }
    } catch(err) { toast.error('Could not offer draw'); }
  };

  const engineLabels = {
    BEGINNER: 'Beginner', INTERMEDIATE: 'Intermediate',
    ADVANCED_INTERMEDIATE: 'Adv. Intermediate', ADVANCED: 'Advanced',
  };

  return (
    <div className="min-h-screen bg-chess-bg flex flex-col">
      {/* Header */}
      <header className="flex items-center justify-between px-6 py-3 border-b border-chess-border">
        <button onClick={() => { resetGame(); navigate('/'); }}
          className="font-display text-chess-accent text-lg hover:opacity-80 transition-opacity">
          ♔ Chess Engine
        </button>
        <div className="flex items-center gap-3">
          <span className="text-xs text-chess-text-dim hidden sm:block">
            {engineLabels[engineLevel] || engineLevel}
          </span>
          {isThinking && (
            <span className="text-xs text-chess-accent animate-pulse-soft">
              Engine thinking...
            </span>
          )}
        </div>
        <div className="flex items-center gap-2">
          <button onClick={handleOfferDraw} disabled={isGameOver}
            className="text-xs px-3 py-1.5 rounded-lg border border-chess-border
                       text-chess-text-dim hover:border-chess-accent/40 hover:text-chess-accent
                       transition-all disabled:opacity-30">
            ½ Draw
          </button>
          <button onClick={() => setShowResignConfirm(true)} disabled={isGameOver}
            className="text-xs px-3 py-1.5 rounded-lg border border-chess-border
                       text-chess-text-dim hover:border-chess-red/40 hover:text-chess-red
                       transition-all disabled:opacity-30">
            ⚐ Resign
          </button>
        </div>
      </header>

      {/* Main */}
      <main className="flex-1 flex items-center justify-center p-4 gap-4">
        {/* Left - clocks + feedback */}
        <div className="hidden lg:flex flex-col gap-4 w-44">
          <ChessClock
            playerTimeMs={playerTimeMs} engineTimeMs={engineTimeMs}
            isPlayerTurn={isPlayerTurn} isGameOver={isGameOver}
            isThinking={isThinking}
          />
          {moveFeedback && (
            <div className="animate-slide-up flex flex-col items-center py-3 px-4
                            rounded-xl border bg-chess-surface"
              style={{ borderColor: moveFeedback.color + '40' }}>
              <span className="text-2xl font-bold" style={{ color: moveFeedback.color }}>
                {moveFeedback.symbol}
              </span>
              <span className="text-xs mt-1" style={{ color: moveFeedback.color }}>
                {moveFeedback.label}
              </span>
              {moveFeedback.cpLoss > 0 && (
                <span className="text-xs text-chess-text-dim font-mono mt-0.5">
                  -{moveFeedback.cpLoss} cp
                </span>
              )}
            </div>
          )}
          <div className={`text-center text-xs transition-all duration-300
            ${isPlayerTurn ? 'text-chess-accent' : 'text-chess-text-dim'}`}>
            {isGameOver ? '— Game Over —' : isPlayerTurn ? 'Your turn' : 'Engine thinking...'}
          </div>
        </div>

        {/* Board */}
        <div className="relative" style={{ width: 'min(560px, calc(100vw - 2rem))' }}>
          <Chessboard
            position={currentFen}
            onPieceDrop={onDrop}
            boardOrientation={boardOrientation}
            customSquareStyles={lastMoveSquares}
            customBoardStyle={{
              borderRadius: '8px',
              boxShadow: '0 25px 60px rgba(0,0,0,0.6), 0 0 0 1px rgba(200,169,110,0.12)',
            }}
            customLightSquareStyle={{ backgroundColor: '#F0D9B5' }}
            customDarkSquareStyle={{ backgroundColor: '#B58863' }}
            animationDuration={150}
            arePiecesDraggable={isPlayerTurn && !isThinking}
          />
          {isThinking && (
            <div className="absolute inset-0 rounded-lg bg-black/10 flex items-center
                            justify-center pointer-events-none">
              <div className="bg-chess-surface/90 backdrop-blur px-4 py-2 rounded-lg
                              border border-chess-border">
                <span className="text-chess-accent text-sm animate-pulse-soft">
                  ♟ Engine thinking...
                </span>
              </div>
            </div>
          )}
        </div>

        {/* Right - move history */}
        <div className="hidden lg:flex flex-col bg-chess-surface border border-chess-border
                        rounded-2xl overflow-hidden w-52 h-96">
          <MoveHistory moves={moves} pgn={pgn} />
        </div>
      </main>

      {/* Mobile clocks */}
      <div className="lg:hidden px-4 pb-4">
        <ChessClock
            playerTimeMs={playerTimeMs}
            engineTimeMs={engineTimeMs}
            isPlayerTurn={isPlayerTurn}
            isGameOver={isGameOver}
            isThinking={isThinking}   // ← ADD THIS
          />

      </div>

      {/* Resign confirm */}
      {showResignConfirm && (
        <div className="fixed inset-0 bg-black/60 backdrop-blur-sm flex items-center
                        justify-center z-40 animate-fade-in">
          <div className="bg-chess-surface border border-chess-border rounded-2xl p-6
                          max-w-xs w-full mx-4">
            <h3 className="font-display text-xl text-chess-text mb-2">Resign?</h3>
            <p className="text-chess-text-dim text-sm mb-6">The engine will be awarded the win.</p>
            <div className="flex gap-3">
              <button onClick={handleResign}
                className="flex-1 py-2.5 rounded-xl bg-chess-red text-white text-sm
                           font-medium hover:bg-chess-red/90 transition-colors">
                Yes, Resign
              </button>
              <button onClick={() => setShowResignConfirm(false)}
                className="flex-1 py-2.5 rounded-xl border border-chess-border
                           text-chess-text-dim text-sm hover:border-chess-accent/40 transition-colors">
                Cancel
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Game over */}
      {isGameOver && winner && (
        <GameOverModal
          winner={winner}
          terminationReason={terminationReason}
          gameId={gameId}
          onNewGame={() => { resetGame(); navigate('/'); }}
          onViewAnalysis={() => navigate(`/analysis/${gameId}`)}
        />
      )}
    </div>
  );
}