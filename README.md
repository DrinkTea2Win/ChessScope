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

**Early development.** The initial Android scaffold and Kotlin UCI process adapter are in place. A compatible Stockfish executable still needs to be built and packaged for Android ABIs before the app can run engine analysis.

## Current engine foundation

- `EngineConfig` defines thread, Hash, MultiPV, and analysis-mode settings.
- `UciEngine` starts a supplied engine executable and communicates using the UCI protocol.
- Supports UCI readiness, configuration, FEN position input, depth/time-limited searches, search cancellation, and parsing of evaluation/PV/best-move output.
- The adapter is not yet connected to the app screen and does not bundle a Stockfish binary.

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
