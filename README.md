# ChessScope

ChessScope is an Android application for offline chess analysis and training, powered by a local Stockfish engine.

## Current implementation

- Android/Kotlin application scaffold.
- UCI process adapter with engine handshake, options, FEN input, depth/time searches, analysis output parsing, and search cancellation.
- Queued replacement searches: a new position waits for the previous UCI search to finish before it is sent.
- Engine configuration for Threads, Hash, and MultiPV (1, 2, 3, 5, or 10).
- Analysis-mode planner for Fast, Fast + Deep, and Deep modes, with conservative low-end-device budgets.
- FEN syntax validator with unit tests.
- Asset installer that selects a packaged executable for the device ABI.

## Not yet implemented

- Stockfish executable binaries are **not included**. Add a compatible build under `app/src/main/assets/stockfish/<ABI>/stockfish` (for example `arm64-v8a/stockfish`) before engine startup can work.
- The engine adapter is not yet connected to the application screen.
- Board recognition, automatic board-change detection, screen capture, and overlay UI are not implemented.
- Move-quality labels are not implemented; these require comparing evaluations across consecutive positions and accounting for whose turn it is.

## Build

Open the project in Android Studio and sync Gradle. Run local unit tests with:

```bash
./gradlew test
```

A Gradle wrapper is not yet committed, so use an installed Gradle/Android Studio wrapper setup to run the task.

## Principles and scope

- Offline-first; no account or server is required for analysis.
- Keep the engine process alive between position updates.
- Stop obsolete searches before analyzing a new position.
- Adapt search workload to device capability and thermal limits.
- Designed for offline analysis, training, and reviewing games, not concealed assistance in live online games against other people.

## License

MIT. See [LICENSE](LICENSE).

**Status:** early development. The engine integration foundation is in place, but the application is not yet a usable chess analyzer until a compatible Stockfish binary is packaged and the engine is connected to the UI.
