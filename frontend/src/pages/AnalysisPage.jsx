import { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { analysisAPI } from '../services/api';

const clsConfig = {
  BRILLIANT: { label: 'Brilliant', symbol: '!!', color: '#27ae60' },
  BEST: { label: 'Best', symbol: '!', color: '#2ecc71' },
  EXCELLENT: { label: 'Excellent', symbol: '✓', color: '#82e0aa' },
  INACCURACY: { label: 'Inaccuracy', symbol: '?!', color: '#f39c12' },
  MISTAKE: { label: 'Mistake', symbol: '?', color: '#e67e22' },
  BLUNDER: { label: 'Blunder', symbol: '??', color: '#e74c3c' },
};

const AccuracyRing = ({ accuracy }) => {
  const color = accuracy >= 85 ? '#4CAF82' : accuracy >= 70 ? '#D4A843' : '#E05252';
  return (
    <div className="flex flex-col items-center">
      <div className="relative w-24 h-24">
        <svg viewBox="0 0 100 100" className="w-full h-full -rotate-90">
          <circle cx="50" cy="50" r="40" fill="none" stroke="#2A2A2A" strokeWidth="8"/>
          <circle cx="50" cy="50" r="40" fill="none" stroke={color} strokeWidth="8"
            strokeDasharray={`${(accuracy/100)*251.2} 251.2`} strokeLinecap="round"
            style={{ transition: 'stroke-dasharray 1s ease' }}/>
        </svg>
        <div className="absolute inset-0 flex flex-col items-center justify-center">
          <span className="font-mono text-xl font-bold" style={{ color }}>
            {accuracy?.toFixed(1)}
          </span>
          <span className="text-xs text-chess-text-dim">%</span>
        </div>
      </div>
      <span className="text-xs text-chess-text-dim mt-1">Accuracy</span>
    </div>
  );
};

export default function AnalysisPage() {
  const { gameId } = useParams();
  const navigate = useNavigate();
  const [analysis, setAnalysis] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let interval;
    const fetchAnalysis = async () => {
      try {
        const res = await analysisAPI.getAnalysis(gameId);
        setAnalysis(res.data);
        if (res.data.analysisStatus === 'completed' || res.data.analysisStatus === 'failed') {
          clearInterval(interval);
        }
      } catch(e) { clearInterval(interval); }
      finally { setLoading(false); }
    };
    fetchAnalysis();
    interval = setInterval(fetchAnalysis, 2500);
    return () => clearInterval(interval);
  }, [gameId]);

  if (loading) return (
    <div className="min-h-screen bg-chess-bg flex items-center justify-center">
      <div className="text-center">
        <div className="text-4xl mb-4 animate-pulse-soft">♟</div>
        <p className="text-chess-text-dim text-sm">Loading analysis...</p>
      </div>
    </div>
  );

  if (analysis?.analysisStatus === 'in_progress' || analysis?.analysisStatus === 'not_started') return (
    <div className="min-h-screen bg-chess-bg flex items-center justify-center">
      <div className="text-center max-w-sm mx-auto p-6">
        <div className="text-5xl mb-6 animate-pulse-soft">🧠</div>
        <h2 className="font-display text-2xl text-chess-text mb-3">Analysing your game...</h2>
        <p className="text-chess-text-dim text-sm mb-2">
          Stockfish is evaluating every move. Gemini AI is preparing your coaching report.
        </p>
        <p className="text-chess-text-dim text-xs">This takes about 30–60 seconds.</p>
        <div className="mt-6 flex justify-center gap-1">
          {[0,1,2].map(i => (
            <div key={i} className="w-2 h-2 rounded-full bg-chess-accent animate-bounce"
                 style={{ animationDelay: `${i*0.15}s` }}/>
          ))}
        </div>
      </div>
    </div>
  );

  const total = (analysis?.brilliantCount||0)+(analysis?.bestCount||0)+
    (analysis?.excellentCount||0)+(analysis?.inaccuracyCount||0)+
    (analysis?.mistakeCount||0)+(analysis?.blunderCount||0);

  return (
    <div className="min-h-screen bg-chess-bg">
      <header className="flex items-center justify-between px-6 py-4 border-b border-chess-border">
        <button onClick={() => navigate('/')}
          className="text-chess-accent font-display text-lg hover:opacity-80 transition-opacity">
          ♔ Chess Engine
        </button>
        <h1 className="font-display text-xl text-chess-text">Game Analysis</h1>
        <button onClick={() => navigate('/')}
          className="text-sm text-chess-text-dim hover:text-chess-accent transition-colors">
          New Game →
        </button>
      </header>

      <div className="max-w-3xl mx-auto px-4 py-8 space-y-6 animate-fade-in">

        {/* Accuracy */}
        <div className="bg-chess-surface border border-chess-border rounded-2xl p-6">
          <h2 className="font-display text-lg text-chess-accent mb-5">Performance Overview</h2>
          <div className="flex items-center gap-8">
            <AccuracyRing accuracy={analysis?.overallAccuracy || 0}/>
            <div className="flex-1 space-y-2.5">
              {[
                { label: 'Brilliant', count: analysis?.brilliantCount||0, color: '#27ae60' },
                { label: 'Best', count: analysis?.bestCount||0, color: '#2ecc71' },
                { label: 'Excellent', count: analysis?.excellentCount||0, color: '#82e0aa' },
                { label: 'Inaccuracy', count: analysis?.inaccuracyCount||0, color: '#f39c12' },
                { label: 'Mistake', count: analysis?.mistakeCount||0, color: '#e67e22' },
                { label: 'Blunder', count: analysis?.blunderCount||0, color: '#e74c3c' },
              ].map(({ label, count, color }) => (
                <div key={label} className="flex items-center gap-3">
                  <span className="text-xs text-chess-text-dim w-20">{label}</span>
                  <div className="flex-1 h-1.5 bg-chess-border rounded-full overflow-hidden">
                    <div className="h-full rounded-full transition-all duration-700"
                      style={{ width: `${total > 0 ? (count/total)*100 : 0}%`, backgroundColor: color }}/>
                  </div>
                  <span className="text-xs font-mono w-5 text-right" style={{ color }}>{count}</span>
                </div>
              ))}
            </div>
          </div>

          <div className="grid grid-cols-3 gap-3 mt-5 pt-4 border-t border-chess-border">
            {[
              { label: 'Opening', value: analysis?.openingAccuracy },
              { label: 'Middlegame', value: analysis?.middlegameAccuracy },
              { label: 'Endgame', value: analysis?.endgameAccuracy },
            ].map(({ label, value }) => (
              <div key={label} className="text-center">
                <div className="font-mono text-xl text-chess-text">
                  {value ? value.toFixed(1) : '—'}%
                </div>
                <div className="text-xs text-chess-text-dim mt-1">{label}</div>
              </div>
            ))}
          </div>
        </div>

        {/* Top mistakes */}
        {analysis?.topMistakes?.length > 0 && (
          <div className="bg-chess-surface border border-chess-border rounded-2xl p-6">
            <h2 className="font-display text-lg text-chess-accent mb-4">Key Mistakes</h2>
            <div className="space-y-3">
              {analysis.topMistakes.map((m, i) => {
                const cls = clsConfig[m.classification] || clsConfig.MISTAKE;
                return (
                  <div key={i} className="flex items-start gap-4 p-3 rounded-xl"
                    style={{ background: cls.color+'15', border: `1px solid ${cls.color}30` }}>
                    <div className="w-8 h-8 rounded-full flex items-center justify-center text-sm font-bold flex-shrink-0"
                      style={{ background: cls.color+'20', color: cls.color }}>
                      {cls.symbol}
                    </div>
                    <div>
                      <div className="flex items-center gap-2 mb-1">
                        <span className="text-xs text-chess-text-dim">Move {m.moveNumber}</span>
                        <span className="font-mono text-sm text-chess-text">{m.move}</span>
                        <span className="text-xs text-chess-text-dim">→ best:</span>
                        <span className="font-mono text-sm" style={{ color: cls.color }}>
                          {m.bestMove || '?'}
                        </span>
                      </div>
                      <div className="text-xs text-chess-text-dim font-mono">
                        -{m.centipawnLoss} centipawns lost
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* AI Coach */}
        {analysis?.aiCoachFeedback && (
          <div className="bg-chess-surface border border-chess-accent/20 rounded-2xl p-6">
            <div className="flex items-center gap-3 mb-4">
              <div className="w-8 h-8 rounded-full bg-chess-accent/10 border border-chess-accent/30
                              flex items-center justify-center">🧠</div>
              <h2 className="font-display text-lg text-chess-accent">AI Coach Report</h2>
            </div>
            <div className="space-y-2">
              {analysis.aiCoachFeedback.split('\n').map((line, i) => {
                if (line.startsWith('**') && line.endsWith('**')) return (
                  <h3 key={i} className="font-display text-chess-text text-base mt-4 mb-1 first:mt-0">
                    {line.replace(/\*\*/g, '')}
                  </h3>
                );
                if (!line.trim()) return <br key={i}/>;
                return <p key={i} className="text-chess-text-dim text-sm leading-relaxed">{line}</p>;
              })}
            </div>
          </div>
        )}

        <button onClick={() => navigate('/')}
          className="w-full py-4 rounded-2xl bg-chess-accent text-chess-bg font-display
                     text-xl hover:bg-chess-accent/90 transition-all duration-200
                     hover:shadow-xl hover:shadow-chess-accent/25">
          Play Again →
        </button>
      </div>
    </div>
  );
}