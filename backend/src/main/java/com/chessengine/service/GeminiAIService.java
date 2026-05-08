package com.chessengine.service;

import com.chessengine.model.GameSession;
import com.chessengine.model.MoveRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class GeminiAIService {

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    // ── Create ObjectMapper directly — no injection needed ──
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final WebClient webClient = WebClient.builder()
            .baseUrl("https://generativelanguage.googleapis.com")
            .build();

    // ... rest of the file stays exactly the same
    public String generateCoachFeedback(GameSession game, List<MoveRecord> allMoves,
                                        List<MoveRecord> topMistakes, double accuracy) {
        String prompt = buildPrompt(game, topMistakes, accuracy);

        try {
            Map<String, Object> requestBody = Map.of(
                    "contents", List.of(
                            Map.of("parts", List.of(
                                    Map.of("text", prompt)
                            ))
                    )
            );

            String responseJson = webClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1beta/models/gemini-2.0-flash:generateContent")
                            .queryParam("key", geminiApiKey)
                            .build())
                    .header("Content-Type", "application/json")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(30))
                    .block();

            return parseGeminiResponse(responseJson);

        } catch (Exception e) {
            log.error("Gemini API call failed: {}", e.getMessage());
            return generateFallbackFeedback(accuracy,
                    game.getBlunderCount() != null ? game.getBlunderCount() : 0,
                    game.getMistakeCount() != null ? game.getMistakeCount() : 0);
        }
    }

    private String buildPrompt(GameSession game, List<MoveRecord> topMistakes, double accuracy) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("You are analysing the PLAYER's moves only (not the engine's). ");
        prompt.append("The player is playing as ").append(game.getPlayerColor()).append(".\n\n");
        prompt.append("You are an expert chess coach. Analyze this game and provide friendly, constructive feedback.\n\n");
        prompt.append("## Game Summary\n");
        prompt.append("- Engine Level: ").append(game.getEngineLevel().getDisplayName()).append("\n");
        prompt.append("- Player Color: ").append(game.getPlayerColor()).append("\n");
        prompt.append("- Result: ").append(game.getWinner()).append("\n");
        prompt.append("- Overall Accuracy: ").append(String.format("%.1f", accuracy)).append("%\n");
        prompt.append("- Total Moves: ").append(game.getTotalMoves()).append("\n");
        prompt.append("- Blunders: ").append(game.getBlunderCount()).append("\n");
        prompt.append("- Mistakes: ").append(game.getMistakeCount()).append("\n");

        if (!topMistakes.isEmpty()) {
            prompt.append("\n## Key Mistakes\n");
            for (MoveRecord mistake : topMistakes) {
                prompt.append(String.format("- Move %d: Played %s (Best was %s) — Lost %.1f pawns\n",
                        mistake.getMoveNumber(),
                        mistake.getMove(),
                        mistake.getBestMove() != null ? mistake.getBestMove() : "unknown",
                        mistake.getCentipawnLoss() / 100.0));
            }
        }

        prompt.append("\nProvide feedback with these sections:\n");
        prompt.append("**Overall Assessment**, **Your Best Moment**, **Key Mistakes**, **What to Practice**, **Encouragement**");

        return prompt.toString();
    }

    @SuppressWarnings("unchecked")
    private String parseGeminiResponse(String responseJson) throws Exception {
        Map<String, Object> response = objectMapper.readValue(responseJson, Map.class);
        List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
        Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
        List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
        return (String) parts.get(0).get("text");
    }

    private String generateFallbackFeedback(double accuracy, int blunders, int mistakes) {
        String level = accuracy >= 90 ? "excellent" : accuracy >= 75 ? "good" :
                accuracy >= 60 ? "decent" : "developing";
        return String.format("""
                **Overall Assessment**
                You played a %s game with %.1f%% accuracy. %s

                **Key Mistakes**
                You had %d blunder(s) and %d mistake(s). Review these moves to improve.

                **What to Practice**
                - Do 15 minutes of tactics puzzles daily
                - Always check if your pieces are safe before moving
                - Analyze your games after each session

                **Encouragement**
                Every game is a learning opportunity. Keep playing and improving!
                """,
                level, accuracy,
                blunders == 0 ? "Great job avoiding blunders!" : "Focus on reducing blunders first.",
                blunders, mistakes);
    }
}