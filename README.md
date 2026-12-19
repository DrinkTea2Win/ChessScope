# ChessScope

ChessScope is an Android application for offline chess analysis and training, powered by a local Stockfish engine.

## Implemented foundation

- Kotlin Android application scaffold.
- User-started, draggable floating overlay panel with an explicit Android overlay-permission flow and a capture-stop control.
- Explicit MediaProjection consent flow and a mediaProjection foreground service. Frames are reduced to an aspect-preserving luminance grid (64 samples across, with grid height derived from the display aspect ratio) and checked locally for an 8×8 alternating light/dark pattern using 3×3 samples and median values per square to reduce sensitivity to isolated pixel noise. When a board is found, the app extracts 64 per-square luminance descriptors (mean, variation and centre-to-edge contrast), then computes experimental likely-empty/likely-occupied/uncertain estimates relative to the board's square-color baselines. It also samples a compact RGB grid and extracts per-square channel means, channel variation and chroma. A conservative experimental hint estimates each square-color background from cells already judged likely empty, then compares likely occupied cells against that baseline to report possible light-side/dark-side candidates. If too few background cells are available, all side hints remain unknown. A conservative orientation estimator compares those hints on the top and bottom board edges and reports White-at-top or White-at-bottom only when both sides have enough evidence and the scores are separated; the same orientation must be detected in two consecutive samples before it is reported, and ambiguous samples clear pending confirmation. Only detections with confidence of at least 0.30 are used for square features and change tracking. Lower-confidence candidates are ignored and reset the tracking baseline. Consecutive samples are compared per square against a held baseline; a changed-square set must persist across two samples before it is reported. This reduces one-frame flicker, but does not identify a move and can still react to sustained animations or board-region shifts. This is not piece recognition and must not be used to generate FEN. Frames are immediately released, and no screenshots are saved or uploaded. This heuristic locator and estimator do not guarantee correct detection.
- FEN-driven chessboard view with Unicode chess pieces.
- Manual FEN entry, syntax validation, and board preview.
- Three analysis modes: Fast, Fast + Deep, and Deep.
- UCI process adapter: engine handshake, Threads/Hash/MultiPV options, FEN input, timed/depth searches, evaluation/PV parsing, and search cancellation.
- Queued replacement searches so a new board position is not sent while the previous UCI search is still stopping.
- Engine asset installer with Android ABI selection.
- Evaluation display normalized to White's perspective.
- MultiPV parsing and display for up to 10 candidate lines.
- Interactive PV replay: step forward/backward through the engine's predicted move sequence and switch between candidate lines; the board updates to each resulting position.
- FEN position replay handles ordinary moves, captures, en passant, castling, promotion, castling rights, and move counters.
- Pre-connection controls for engine Threads, Hash memory, and number of candidate variations.
- Unit tests for FEN validation, analysis planning, PV position replay, board-region localization (including rejection of simple stripe patterns, tolerance for isolated pixel noise, and synthetic portrait-layout cases modelled on the supplied Lichess Android screenshots, with last-move highlights and piece-like patches), aspect-preserving grid sizing, per-square luminance and RGB feature extraction, experimental occupancy estimation, conservative piece-side hinting, background-calibration fallback tests, per-square frame-change detection tests, stable-change confirmation tests, conservative board-orientation estimation tests, stable-orientation confirmation tests, coordinate-label interpretation tests, coordinate-OCR helper tests, normalized square-image tensor extraction, NHWC/NCHW batch-packing, classifier-output coordinate/orientation integration, model-contract validation, ChessTal class-order and grayscale-input profile tests, full-resolution ChessTal area/Lanczos resize tests, and orientation-mapping tests, bounded OCR bitmap sizing tests, and image-plane stride/buffer-offset validation tests, and RGBA-to-ARGB channel-order and buffer-position tests. All three frame-sampling paths share the same checked offset and RGBA decoder, accounting for the plane buffer's current position and row/pixel strides.
- GitHub Actions workflow for Android unit tests and debug APK assembly.

## Lichess mobile layout validation

- The board locator now has a regression fixture for a portrait 691×1536 display with a board spanning the display width, large UI margins, muted blue-grey/light-grey squares, last-move highlight patches, and piece-like local contrast patches. This is synthetic test data based on the supplied screenshots, not a screenshot asset.
- The detector now evaluates the exact maximum candidate side as well as its stepped search sizes, so a board that fills the complete width of the sampling grid is not skipped by the two-pixel search increment.
- This validates the board-localization heuristic only. It does not prove that Android MediaProjection can capture Lichess on a physical device, and it does not recognize chess pieces or authorize engine use during live rated games.

## Piece-classifier integration contract

- A backend-neutral `PieceClassifier` interface now defines the future inference boundary: one output vector for each of the 64 square patches, preserving batch order.
- `PieceClassifierModelSpec` declares input width/height, NHWC or NCHW layout, the exact 13-class label set, and the accepted input-value range. The runner rejects incompatible batches before inference and passes only complete model output to the conservative coordinate/confidence adapter.
- This is contract and validation code only. There is still no bundled trained model, TensorFlow Lite/ONNX runtime, or actual image inference. The current default contract is not a claim about the format of any external model.

## Candidate piece-recognition model: ChessTal

- A published MIT-licensed ONNX model card describes a 13-class per-square CNN intended for chess screenshots, including Lichess. Its documented input is a batch of 64×64 grayscale patches in NHWC order, normalized to 0..1; outputs are 13 softmax scores in the class order `bb bk bn bp bq br empty wb wk wn wp wq wr`. See the [ChessTal model card](https://huggingface.co/tuliovianna/chess-diagram-to-fen).
- `ChessTalModelProfile` records that input contract and maps the published output order to the app's semantic piece labels. `ChessTalImagePreprocessor` reads full-resolution pixels directly from an Android capture frame, crops each of the 64 cells, converts RGB to grayscale, and resizes each patch to 64×64: area resampling when both source dimensions are at least 64, Lanczos4 otherwise. It then packs the cells into a one-channel NHWC batch. This avoids trying to classify pieces from the much smaller 128-column feature grid. The implementation follows the model card's documented preprocessing, but has not yet been numerically compared against OpenCV output on reference images.
- The model card reports validation accuracy on its own synthetic tile set; that is not an independent benchmark and does not establish accuracy on this device, Lichess themes, highlights, or live captures. Its documented pipeline assumes White's side orientation and cannot infer side-to-move, castling rights, en-passant, or move counters.
- The profile and preprocessor are input-preparation code only. The ONNX file is not bundled and no ONNX runtime is connected. The preprocessor is not yet wired into the live capture service, and its output still needs comparison with OpenCV plus physical-device validation before predictions can be trusted.

## Required before a real engine analysis

Stockfish executable binaries are **not included yet**. Add a compatible, properly licensed Android build under:

```
app/src/main/assets/stockfish/<ABI>/stockfish
```

For example: `app/src/main/assets/stockfish/arm64-v8a/stockfish`.

The app currently reports a clear missing-binary error if this asset is absent. The UCI adapter is connected to the screen, but it cannot calculate moves until a compatible executable is packaged.

Before connecting the engine, users can select Threads (1/2/4), Hash memory (64/128/256/512 MB), and the number of candidate lines (1/2/3/5/10). The requested thread count is capped by the device's available processors.

## Not implemented yet

- User-adjustable board-region calibration and reliable chess-piece recognition from captured frames. Tested coordinate mappers convert both detected screen-relative cells and normalized display points inside a board rectangle into algebraic squares for either of two orientations: White at the bottom or White at the top. When the board is flipped, both file and rank directions are reversed. Point mapping is a tested foundation only; neither mapper is connected to live capture or FEN generation. Current occupancy, side-color, and orientation estimates are experimental and do not classify piece types. Orientation currently uses edge-rank piece-brightness hints as a fallback. A separate tested interpreter can convert OCR-recognized rank labels (1–8) and optional file labels (a–h) into White-at-top/White-at-bottom orientation, rejecting conflicting labels. An on-device ML Kit OCR adapter is now connected to MediaProjection capture: at most once every 2.5 seconds, a temporary OCR bitmap is sampled directly from the image plane and capped at 800 pixels on its longest side (with a 640,000-pixel limit), then coordinate-like labels near the board edges are recognized locally. OCR and brightness-based orientation use separate two-sample trackers; ambiguous brightness samples clear pending confirmation, while a confirmed OCR orientation takes precedence in the capture notification. OCR results are posted back to the capture worker before updating orientation state. The bitmap is recycled after recognition; recognizer shutdown is deferred until an in-flight OCR task completes, and no frame is saved or uploaded. This integration has not yet been validated on a physical Android device, and OCR accuracy depends on visible, legible board labels.
- Orientation-aware mapping from screen-cell tensor coordinates to algebraic chess squares; White-at-top reverses both axes, matching the existing board-coordinate convention. Fixed-size normalized RGB tensor extraction for all 64 board squares: each square is resized by bilinear sampling to a configurable patch (32×32 by default), with a small inner margin to reduce grid-line contamination. A deterministic 64-square batch packer converts these patches into either NHWC or NCHW contiguous float tensors, preserving screen-coordinate order for mapping predictions back to squares. A classifier-batch adapter now joins per-square class probabilities with those coordinates, applies board orientation, and produces a semantic board position through the conservative confidence adapter. A model-contract runner validates tensor dimensions, layout, channel count, value range, and output completeness. A ChessTal profile documents a candidate ONNX model's 64×64 grayscale input and output class order; it can pack RGB patches into a grayscale batch. This is a model-input preparation stage only; it does not identify pieces. Classifier-output adapter for 64 squares and 13 classes (empty plus 12 piece types). It validates probability vectors and coordinates, applies minimum-confidence and top-two-margin thresholds, and marks uncertain predictions as UNKNOWN rather than EMPTY. This is only the interface between a future trained model and the semantic board model; no trained visual model or actual image inference is included yet. Semantic board-position model with 12 style-independent piece labels, explicit unknown-square state, and conservative placement-FEN encoding that refuses incomplete or low-confidence recognition. An additional validated-placement path requires exactly one king per side, limits each side to 16 pieces and eight pawns, and rejects pawns on the back ranks before returning a placement string. These checks are structural plausibility filters, not full chess legality validation and not visual recognition. A six-field FEN builder now combines a validated recognized placement with explicitly supplied side-to-move, castling rights, en-passant square, and move counters. It never guesses those metadata fields from a screenshot; invalid or uncertain board data is rejected through the existing FEN validator. Castling rights are emitted in standard KQkq order.
- A trained visual model and actual piece recognition from captured frames, followed by full FEN generation (including side-to-move and castling/en-passant metadata).
- Connecting overlay controls to live analysis output.
- Interactive move input on the board.
- Move-quality labels (brilliant, good, inaccuracy, mistake, blunder).
- Persistent storage for engine preferences.
- Interactive legal move entry and move history.
- Move arrows and move-quality classification.

## Build and test

The GitHub Actions workflow runs:

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

Locally, open the project in Android Studio and sync Gradle. A Gradle wrapper has not yet been committed.

## Principles and scope

- Offline-first; no account or server is required for analysis.
- Keep the engine process alive between position updates.
- Stop obsolete searches before analyzing a new position.
- Use conservative search budgets on lower-end devices.
- Screen capture starts only after Android's system consent dialog; Android may ask again for each new capture session.
- The overlay is user-started and visibly labeled. Engine assistance must not be used in rated or otherwise competitive live games where it is prohibited by the platform or event rules.
- Intended for offline analysis, training positions, and reviewing completed games.

## License

MIT. See [LICENSE](LICENSE).

**Status:** early development. The app now has a manual-FEN analysis screen and a Stockfish connection path, but a Stockfish Android binary is still required before real analysis can run.
