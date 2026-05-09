import { useRef, useEffect } from 'react';

const clsColors = {
  BRILLIANT: '#27ae60', BEST: '#2ecc71', EXCELLENT: '#82e0aa',
  INACCURACY: '#f39c12', MISTAKE: '#e67e22', BLUNDER: '#e74c3c',
};
const clsSymbols = {
  BRILLIANT: '!!', BEST: '!', INACCURACY: '?!', MISTAKE: '?', BLUNDER: '??',
};

export default function MoveHistory({ moves, pgn }) {
  const bottomRef = useRef(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [moves]);

  const pairs = [];
  for (let i = 0; i < moves.length; i += 2) {
    pairs.push({ number: Math.floor(i/2)+1, white: moves[i], black: moves[i+1]||null });
  }

  const MoveChip = ({ move }) => {
    if (!move) return <div className="flex-1"/>;
    const color = move.classification ? clsColors[move.classification] : null;
    const symbol = move.classification ? clsSymbols[move.classification] : null;
    return (
      <div className="flex-1 flex items-center gap-1 px-2 py-1 rounded move-item">
        <span className="font-mono text-sm text-chess-text">{move.san || move.move}</span>
        {symbol && <span className="text-xs font-bold" style={{ color }}>{symbol}</span>}
      </div>
    );
  };

  return (
    <div className="flex flex-col h-full">
      <div className="flex items-center justify-between px-4 py-3 border-b border-chess-border">
        <h3 className="font-display text-sm text-chess-accent tracking-wide">Moves</h3>
        <span className="text-xs text-chess-text-dim font-mono">{moves.length} ply</span>
      </div>
      <div className="flex-1 overflow-y-auto px-2 py-2">
        {pairs.length === 0 ? (
          <div className="flex flex-col items-center justify-center h-32 text-chess-text-dim">
            <span className="text-3xl mb-2">♟</span>
            <span className="text-xs">No moves yet</span>
          </div>
        ) : (
          pairs.map(pair => (
            <div key={pair.number} className="flex items-center gap-1 mb-1">
              <span className="text-xs text-chess-text-dim font-mono w-7 text-right flex-shrink-0">
                {pair.number}.
              </span>
              <MoveChip move={pair.white}/>
              <MoveChip move={pair.black}/>
            </div>
          ))
        )}
        <div ref={bottomRef}/>
      </div>
      {pgn && (
        <div className="px-3 pb-3 pt-2 border-t border-chess-border">
          <button onClick={() => navigator.clipboard.writeText(pgn)}
            className="w-full text-xs text-chess-text-dim hover:text-chess-accent
                       transition-colors py-1.5 rounded border border-chess-border
                       hover:border-chess-accent/30">
            Copy PGN
          </button>
        </div>
      )}
    </div>
  );
}