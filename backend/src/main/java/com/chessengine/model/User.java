package com.chessengine.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "users")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 50)
    private String username;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String password;

    // Player's estimated rating (starts at 800, adjusts after each game)
    @Column(nullable = false)
    @Builder.Default
    private int playerRating = 800;

    @Column(nullable = false)
    @Builder.Default
    private int gamesPlayed = 0;

    @Column(nullable = false)
    @Builder.Default
    private int gamesWon = 0;

    @Column(nullable = false)
    @Builder.Default
    private int gamesLost = 0;

    @Column(nullable = false)
    @Builder.Default
    private int gamesDraw = 0;

    // Running average accuracy across all games
    @Column(nullable = false)
    @Builder.Default
    private double averageAccuracy = 0.0;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
    private List<GameSession> games;

    // Utility: update accuracy running average
    public void updateAverageAccuracy(double newGameAccuracy) {
        this.averageAccuracy = ((this.averageAccuracy * this.gamesPlayed) + newGameAccuracy)
                / (this.gamesPlayed + 1);
    }
}