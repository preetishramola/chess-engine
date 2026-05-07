package com.chessengine.service;

import com.chessengine.dto.request.LoginRequest;
import com.chessengine.dto.request.RegisterRequest;
import com.chessengine.dto.response.AuthResponse;
import com.chessengine.dto.response.UserProfileResponse;
import com.chessengine.model.User;
import com.chessengine.repository.GameSessionRepository;
import com.chessengine.repository.UserRepository;
import com.chessengine.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final GameSessionRepository gameSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new IllegalArgumentException("Username '" + request.getUsername() + "' is already taken.");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email '" + request.getEmail() + "' is already registered.");
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .build();

        userRepository.save(user);
        String token = jwtUtil.generateToken(user.getUsername());

        return AuthResponse.builder()
                .token(token)
                .username(user.getUsername())
                .email(user.getEmail())
                .playerRating(user.getPlayerRating())
                .message("Registration successful! Welcome to Chess Engine.")
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsernameOrEmail(), request.getPassword())
        );

        User user = userRepository.findByUsernameOrEmail(
                        request.getUsernameOrEmail(), request.getUsernameOrEmail())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        String token = jwtUtil.generateToken(user.getUsername());

        return AuthResponse.builder()
                .token(token)
                .username(user.getUsername())
                .email(user.getEmail())
                .playerRating(user.getPlayerRating())
                .message("Login successful!")
                .build();
    }

    public User getUserFromDetails(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getUserProfile(User user) {
        return UserProfileResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .playerRating(user.getPlayerRating())
                .gamesPlayed(user.getGamesPlayed())
                .gamesWon(user.getGamesWon())
                .gamesLost(user.getGamesLost())
                .gamesDraw(user.getGamesDraw())
                .averageAccuracy(user.getAverageAccuracy())
                .winRate(user.getGamesPlayed() > 0
                        ? (double) user.getGamesWon() / user.getGamesPlayed() * 100 : 0)
                .memberSince(user.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<UserProfileResponse.GameHistoryItem> getGameHistory(User user, Pageable pageable) {
        return gameSessionRepository.findByUserOrderByCreatedAtDesc(user, pageable)
                .map(game -> UserProfileResponse.GameHistoryItem.builder()
                        .gameId(game.getId())
                        .engineLevel(game.getEngineLevel().getDisplayName())
                        .timeControl(game.getTimeControl().getDisplayName())
                        .result(game.getWinner())
                        .accuracy(game.getPlayerAccuracy())
                        .totalMoves(game.getTotalMoves())
                        .playedAt(game.getCreatedAt())
                        .build());
    }
}