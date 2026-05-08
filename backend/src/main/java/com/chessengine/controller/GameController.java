// ─── GameController.java ──────────────────────────────────────────────────────
package com.chessengine.controller;

import com.chessengine.dto.request.MakeMoveRequest;
import com.chessengine.dto.request.StartGameRequest;
import com.chessengine.dto.response.AnalysisResponse;
import com.chessengine.dto.response.GameStateResponse;
import com.chessengine.dto.response.MoveResponse;
import com.chessengine.dto.response.UserProfileResponse;
import com.chessengine.model.User;
import com.chessengine.service.AnalysisService;
import com.chessengine.service.AuthService;
import com.chessengine.service.GameService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Game", description = "Chess game endpoints")
public class GameController {

    private final GameService gameService;
    private final AnalysisService analysisService;
    private final AuthService authService;

    // ── Game Lifecycle ────────────────────────────────────────────────────────

    @PostMapping("/game/start")
    @Operation(summary = "Start a new game against the engine")
    public ResponseEntity<GameStateResponse> startGame(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody StartGameRequest request) {

        User user = authService.getUserFromDetails(userDetails);
        return ResponseEntity.ok(gameService.startGame(user, request));
    }

    @PostMapping("/game/{gameId}/move")
    @Operation(summary = "Make a move in an active game")
    public ResponseEntity<MoveResponse> makeMove(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable String gameId,
            @Valid @RequestBody MakeMoveRequest request) {

        User user = authService.getUserFromDetails(userDetails);
        return ResponseEntity.ok(gameService.makeMove(user, gameId, request));
    }

    @GetMapping("/game/{gameId}")
    @Operation(summary = "Get current game state (with live clock values)")
    public ResponseEntity<GameStateResponse> getGameState(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable String gameId) {

        User user = authService.getUserFromDetails(userDetails);
        return ResponseEntity.ok(gameService.getGameState(user, gameId));
    }

    @PostMapping("/game/{gameId}/resign")
    @Operation(summary = "Resign the current game")
    public ResponseEntity<GameStateResponse> resign(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable String gameId) {

        User user = authService.getUserFromDetails(userDetails);
        return ResponseEntity.ok(gameService.resign(user, gameId));
    }

    @PostMapping("/game/{gameId}/draw")
    @Operation(summary = "Offer a draw to the engine")
    public ResponseEntity<GameStateResponse> offerDraw(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable String gameId) {

        User user = authService.getUserFromDetails(userDetails);
        return ResponseEntity.ok(gameService.offerDraw(user, gameId));
    }

    // ── Analysis ──────────────────────────────────────────────────────────────

    @GetMapping("/game/{gameId}/analysis")
    @Operation(summary = "Get post-game AI analysis and coach feedback")
    public ResponseEntity<AnalysisResponse> getAnalysis(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable String gameId) {

        // Analysis is triggered automatically on game end, this just reads results
        return ResponseEntity.ok(analysisService.getAnalysis(gameId));
    }

    // ── User Profile & History ────────────────────────────────────────────────

    @GetMapping("/user/profile")
    @Operation(summary = "Get the current user's profile and stats")
    public ResponseEntity<UserProfileResponse> getProfile(
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = authService.getUserFromDetails(userDetails);
        return ResponseEntity.ok(authService.getUserProfile(user));
    }

    @GetMapping("/user/games")
    @Operation(summary = "Get paginated game history")
    public ResponseEntity<?> getGameHistory(
            @AuthenticationPrincipal UserDetails userDetails,
            @PageableDefault(size = 10, sort = "createdAt") Pageable pageable) {

        User user = authService.getUserFromDetails(userDetails);
        return ResponseEntity.ok(authService.getGameHistory(user, pageable));
    }

    // ── Available Options ─────────────────────────────────────────────────────

    @GetMapping("/options")
    @Operation(summary = "Get available engine levels and time controls for the lobby")
    public ResponseEntity<?> getOptions() {
        return ResponseEntity.ok(java.util.Map.of(
                "engineLevels", com.chessengine.enums.EngineLevel.values(),
                "timeControls", com.chessengine.enums.TimeControl.values()
        ));
    }
}