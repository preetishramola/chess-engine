const resultConfig = {
  player: { title: 'You Won!', emoji: '♔', color: 'text-chess-green',
    border: 'border-chess-green/30', bg: 'bg-chess-green/10' },
  engine: { title: 'Engine Wins', emoji: '♚', color: 'text-chess-red',
    border: 'border-chess-red/30', bg: 'bg-chess-red/10' },
  draw: { title: 'Draw', emoji: '½', color: 'text-chess-yellow',
    border: 'border-chess-yellow/30', bg: 'bg-chess-yellow/10' },
};

const reasonLabels = {
  checkmate: 'by Checkmate', resign: 'by Resignation', timeout: 'on Time',
  stalemate: 'Stalemate', draw_agreement: 'by Agreement',
  fifty_move_rule: '50-Move Rule', insufficient_material: 'Insufficient Material',
};

export default function GameOverModal({ winner, terminationReason, onNewGame, onViewAnalysis }) {
  const config = resultConfig[winner] || resultConfig.draw;
  const reason = reasonLabels[terminationReason] || terminationReason;

  return (
    <div className="fixed inset-0 bg-black/70 backdrop-blur-sm flex items-center
                    justify-center z-50 animate-fade-in">
      <div className={`relative bg-chess-surface border ${config.border} rounded-2xl p-8
                       max-w-sm w-full mx-4 shadow-2xl animate-slide-up`}>
        <div className={`w-20 h-20 rounded-full ${config.bg} border ${config.border}
                         flex items-center justify-center mx-auto mb-5`}>
          <span className="text-4xl">{config.emoji}</span>
        </div>
        <h2 className={`font-display text-3xl text-center ${config.color} mb-1`}>
          {config.title}
        </h2>
        <p className="text-center text-chess-text-dim text-sm mb-8">{reason}</p>
        <div className="flex flex-col gap-3">
          <button onClick={onViewAnalysis}
            className="w-full py-3 rounded-xl bg-chess-accent text-chess-bg font-semibold
                       text-sm hover:bg-chess-accent/90 transition-all duration-200
                       hover:shadow-lg hover:shadow-chess-accent/20">
            View AI Analysis →
          </button>
          <button onClick={onNewGame}
            className="w-full py-3 rounded-xl border border-chess-border text-chess-text
                       text-sm hover:border-chess-accent/40 hover:bg-chess-accent/5
                       transition-all duration-200">
            New Game
          </button>
        </div>
      </div>
    </div>
  );
}