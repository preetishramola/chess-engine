package com.chessengine.service;

import com.chessengine.enums.EngineLevel;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

@Service
@Slf4j
public class StockfishService {

    @Value("${stockfish.path}")
    private String stockfishPath;

    @Value("${stockfish.default-depth}")
    private int defaultDepth;

    @Value("${stockfish.analysis-depth}")
    private int analysisDepth;

    @Value("${stockfish.timeout-ms}")
    private long timeoutMs;

    private Process stockfishProcess;
    private BufferedReader reader;
    private BufferedWriter writer;

    // Only one UCI command at a time
    private final ReentrantLock lock = new ReentrantLock();

    @PostConstruct
    public void init() {
        startStockfish();
    }

    private void startStockfish() {
        try {
            ProcessBuilder pb = new ProcessBuilder(stockfishPath);
            pb.redirectErrorStream(true);
            stockfishProcess = pb.start();
            reader = new BufferedReader(new InputStreamReader(stockfishProcess.getInputStream()));
            writer = new BufferedWriter(new OutputStreamWriter(stockfishProcess.getOutputStream()));

            // Initialize UCI mode
            sendCommand("uci");
            waitFor("uciok");
            sendCommand("isready");
            waitFor("readyok");

            log.info("Stockfish initialized successfully at {}", stockfishPath);
        } catch (Exception e) {
            log.error("Failed to start Stockfish: {}", e.getMessage());
            throw new RuntimeException("Stockfish process could not be started. " +
                    "Make sure Stockfish is installed at: " + stockfishPath, e);
        }
    }

    /**
     * Get the best move for a given FEN position at the engine's skill level.
     * @param fen Current board position
     * @param level Engine difficulty level
     * @return Best move in UCI format e.g. "e2e4"
     */
    public String getBestMove(String fen, EngineLevel level) {
        lock.lock();
        try {
            ensureAlive();

            // Set engine difficulty via UCI options
            sendCommand("setoption name UCI_LimitStrength value true");
            sendCommand("setoption name UCI_Elo value " + level.getStockfishEloLimit());
            sendCommand("setoption name Skill Level value " + level.getStockfishSkillLevel());

            // Set position and get best move
            sendCommand("position fen " + fen);
            sendCommand("go depth " + defaultDepth);

            String bestMove = null;
            String line;
            long start = System.currentTimeMillis();
            boolean stopSent = false;
            boolean retried = false;

            while ((line = reader.readLine()) != null) {
                if (!stopSent && System.currentTimeMillis() - start > timeoutMs) {
                    sendCommand("stop");
                    stopSent = true;
                    // Don't break — Stockfish always sends a bestmove response after stop.
                    // Breaking here would leave null, which the caller misreads as "no legal moves".
                    continue;
                }
                if (line.startsWith("bestmove")) {
                    String[] parts = line.split(" ");
                    bestMove = parts[1];
                    // "bestmove (none)" means game is over (no legal moves)
                    if ("(none)".equals(bestMove)) return null;
                    break;
                }
                // Hard bail-out if Stockfish never responds after stop
                if (stopSent && System.currentTimeMillis() - start > timeoutMs + 3000) {
                    if (retried) {
                        // Second failure — give up to avoid infinite loop
                        log.error("Stockfish failed twice in getBestMove, returning null");
                        break;
                    }
                    log.warn("Stockfish did not respond after stop, restarting and retrying");
                    restartStockfish();
                    retried = true;
                    // Re-send the position to the fresh process and try again.
                    // Returning null here would falsely signal "no legal moves" to the caller.
                    sendCommand("setoption name UCI_LimitStrength value true");
                    sendCommand("setoption name UCI_Elo value " + level.getStockfishEloLimit());
                    sendCommand("setoption name Skill Level value " + level.getStockfishSkillLevel());
                    sendCommand("position fen " + fen);
                    sendCommand("go depth " + defaultDepth);
                    start = System.currentTimeMillis();
                    stopSent = false;
                    // Continue — reader now points to the new Stockfish process's stream
                }
            }

            return bestMove;

        } catch (IOException e) {
            log.error("Stockfish IO error getting best move: {}", e.getMessage());
            restartStockfish();
            return null;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Evaluate a position and return centipawn score from White's perspective.
     * @param fen Position to evaluate
     * @param depth Search depth (higher = more accurate, slower)
     * @return EvaluationResult containing centipawns and mate info
     */
    public EvaluationResult evaluatePosition(String fen, int depth) {
        lock.lock();
        try {
            ensureAlive();

            // Full strength for analysis
            sendCommand("setoption name UCI_LimitStrength value false");
            sendCommand("setoption name Skill Level value 20");

            sendCommand("position fen " + fen);
            sendCommand("go depth " + depth);

            EvaluationResult result = new EvaluationResult();
            String line;
            long start = System.currentTimeMillis();
            boolean stopSent = false;
            boolean retried = false;

            while ((line = reader.readLine()) != null) {
                if (!stopSent && System.currentTimeMillis() - start > timeoutMs * 2) {
                    sendCommand("stop");
                    stopSent = true;
                    // Don't break — Stockfish always sends a bestmove response after stop.
                    // Breaking here leaves the bestmove in the pipe and corrupts subsequent calls.
                    continue;
                }

                // Parse "info depth X score cp Y" or "info depth X score mate Z"
                if (line.startsWith("info") && line.contains("score")) {
                    parseInfoLine(line, result);
                }

                if (line.startsWith("bestmove")) {
                    String[] parts = line.split(" ");
                    result.setBestMove(parts[1].equals("(none)") ? null : parts[1]);
                    break;
                }

                // Hard bail-out in case Stockfish never responds after stop
                if (stopSent && System.currentTimeMillis() - start > timeoutMs * 2 + 3000) {
                    if (retried) {
                        log.error("Stockfish failed twice in evaluatePosition, returning partial result");
                        break;
                    }
                    log.warn("Stockfish did not respond after stop during evaluation, restarting and retrying");
                    restartStockfish();
                    retried = true;
                    result = new EvaluationResult();
                    sendCommand("setoption name UCI_LimitStrength value false");
                    sendCommand("setoption name Skill Level value 20");
                    sendCommand("position fen " + fen);
                    sendCommand("go depth " + depth);
                    start = System.currentTimeMillis();
                    stopSent = false;
                    // Continue — reader now points to the new Stockfish process's stream
                }
            }

            // Stockfish reports score relative to the side to move.
            // Normalize to always-White perspective so callers don't need to know whose turn it is.
            String[] fenParts = fen.split(" ");
            if (fenParts.length > 1 && "b".equals(fenParts[1])) {
                result.setCentipawns(-result.getCentipawns());
                if (result.getMateIn() != null) {
                    result.setMateIn(-result.getMateIn());
                }
            }

            return result;

        } catch (IOException e) {
            log.error("Stockfish IO error evaluating position: {}", e.getMessage());
            restartStockfish();
            return new EvaluationResult();
        } finally {
            lock.unlock();
        }
    }

    /**
     * Evaluate a position using the default analysis depth.
     */
    public EvaluationResult evaluatePosition(String fen) {
        return evaluatePosition(fen, analysisDepth);
    }

    private void parseInfoLine(String line, EvaluationResult result) {
        try {
            if (line.contains("score cp")) {
                int cpIdx = line.indexOf("score cp") + 9;
                String[] tokens = line.substring(cpIdx).trim().split(" ");
                result.setCentipawns(Integer.parseInt(tokens[0]));
                result.setMate(false);

                // Detect if position is from Black's turn (flip sign to be White-relative)
                // Stockfish always returns score relative to the side to move
                if (line.contains(" bm ") || line.contains("lowerbound") || line.contains("upperbound")) {
                    // Already handled
                }

            } else if (line.contains("score mate")) {
                int mateIdx = line.indexOf("score mate") + 11;
                String[] tokens = line.substring(mateIdx).trim().split(" ");
                int mateIn = Integer.parseInt(tokens[0]);
                result.setMate(true);
                result.setMateIn(mateIn);
                // Convert mate to large centipawn equivalent
                result.setCentipawns(mateIn > 0 ? 10000 : -10000);
            }
        } catch (NumberFormatException e) {
            log.debug("Could not parse eval from line: {}", line);
        }
    }

    private void sendCommand(String command) throws IOException {
        writer.write(command);
        writer.newLine();
        writer.flush();
        log.debug("Stockfish << {}", command);
    }

    private void waitFor(String token) throws IOException {
        String line;
        long start = System.currentTimeMillis();
        while ((line = reader.readLine()) != null) {
            log.debug("Stockfish >> {}", line);
            if (line.contains(token)) return;
            if (System.currentTimeMillis() - start > 5000) {
                throw new IOException("Timed out waiting for: " + token);
            }
        }
    }

    private void ensureAlive() {
        if (stockfishProcess == null || !stockfishProcess.isAlive()) {
            log.warn("Stockfish is not running. Restarting...");
            restartStockfish();
        }
    }

    private void restartStockfish() {
        log.info("Restarting Stockfish process...");
        if (stockfishProcess != null && stockfishProcess.isAlive()) {
            stockfishProcess.destroy();
        }
        try {
            TimeUnit.MILLISECONDS.sleep(500);
        } catch (InterruptedException ignored) {}
        startStockfish();
    }

    @PreDestroy
    public void shutdown() {
        log.info("Shutting down Stockfish process...");
        if (stockfishProcess != null && stockfishProcess.isAlive()) {
            try {
                sendCommand("quit");
            } catch (IOException ignored) {}
            stockfishProcess.destroy();
        }
    }

    // ── Inner Result Class ────────────────────────────────────────────────────

    public static class EvaluationResult {
        private int centipawns = 0;
        private boolean isMate = false;
        private Integer mateIn = null;
        private String bestMove = null;

        public int getCentipawns() { return centipawns; }
        public void setCentipawns(int centipawns) { this.centipawns = centipawns; }
        public boolean isMate() { return isMate; }
        public void setMate(boolean mate) { isMate = mate; }
        public Integer getMateIn() { return mateIn; }
        public void setMateIn(Integer mateIn) { this.mateIn = mateIn; }
        public String getBestMove() { return bestMove; }
        public void setBestMove(String bestMove) { this.bestMove = bestMove; }
    }
}