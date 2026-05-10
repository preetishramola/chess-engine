# Chess Engine

A full-stack chess application with a Stockfish-powered engine, real-time move evaluation, chess clock, and post-game AI coaching via Gemini.

## Stack

**Backend** — Spring Boot 3, PostgreSQL, Spring Security (JWT), Stockfish 18 (UCI), Gemini AI  
**Frontend** — React 18, react-chessboard, chess.js, Zustand, Tailwind CSS

## Features

- Play against Stockfish at 4 difficulty levels (Beginner → Advanced)
- Real-time centipawn evaluation and move classification (Brilliant / Best / Excellent / Inaccuracy / Mistake / Blunder) after each move
- Chess clock with selectable time controls
- Post-game analysis: per-move accuracy, opening/middlegame/endgame breakdown, top mistakes
- Gemini AI coach feedback after each game
- JWT-based auth with register/login

## Setup

### Backend

```bash
cd backend
cp src/main/resources/application.properties.example src/main/resources/application.properties
# fill in DB credentials, JWT secret, and Gemini API key
./mvnw spring-boot:run
```

Requires:
- Java 17+
- PostgreSQL running on port 5432 with database `chess_engine_db`
- Stockfish installed (`brew install stockfish` on macOS)
- [Gemini API key](https://aistudio.google.com/app/apikey)

### Frontend

```bash
cd frontend
npm install
npm start
```

Runs on `http://localhost:3000`. API is expected at `http://localhost:8080`.

## API

Swagger UI available at `http://localhost:8080/swagger-ui.html` when the backend is running.
