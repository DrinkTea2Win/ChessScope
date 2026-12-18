# ChessScope

ChessScope is an Android chess analysis application powered by Stockfish. The project aims to provide fast offline position analysis, automatic board-state recognition, configurable best-move lists, position evaluations, and a lightweight floating analysis interface.

## Planned features

- Local Stockfish engine integration.
- Fast, Fast + Deep, and Deep analysis modes.
- Configurable number of principal variations (best-move lines).
- Position evaluation and move-quality labels.
- Board-state change detection, including both sides' moves.
- Board recognition and FEN generation.
- Android support across a broad range of device capabilities.

## Project status

**Early development.** This repository currently contains the initial Android application scaffold. Engine integration and board recognition will be implemented in later stages.

## Development principles

- Offline-first; no account or server required for chess analysis.
- Keep the engine process alive between position updates.
- Cancel obsolete searches when the board changes.
- Adapt analysis workload to device capabilities.
- Make permissions and screen capture behavior explicit to the user.

## Build

Open the project in Android Studio and let Gradle sync. The initial application uses Kotlin and the Android SDK.

## License

MIT. See [LICENSE](LICENSE).

## Scope

ChessScope is intended for offline analysis, training, and reviewing games. It is not designed to provide concealed assistance in live online games against other people.
