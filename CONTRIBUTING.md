# Contributing

Thanks for your interest in improving this template. Contributions of all sizes are welcome: bug reports, documentation fixes and code changes.

## Setup

1. Install JDK 17 or newer, Android Studio and (for iOS work) Xcode 26 on macOS (tested with Xcode 26.1).
2. Fork and clone the repository.
3. Verify the build:
   ```bash
   ./gradlew :composeApp:assembleDebug
   ./gradlew :composeApp:allTests
   ```
4. For iOS, open `iosApp/iosApp.xcodeproj` in Xcode and run on a simulator.

See the [README](README.md) for the full getting-started guide.

## Branch and pull request flow

1. Create a branch from `main`: `feat/<short-name>`, `fix/<short-name>` or `docs/<short-name>`.
2. Keep changes focused; one logical change per pull request.
3. Make sure tests pass locally before pushing.
4. Open a pull request and fill in the template. Link related issues.
5. Address review feedback with follow-up commits; maintainers may squash on merge.

## Commit messages

Use [Conventional Commits](https://www.conventionalcommits.org/):

```
<type>(optional scope): <description>
```

Common types: `feat`, `fix`, `docs`, `refactor`, `test`, `build`, `chore`. Examples:

- `feat(tasks): add task filtering`
- `fix(data): serialize repository writes`
- `docs: clarify iOS setup`

## Code style

- Follow the [Kotlin official code style](https://kotlinlang.org/docs/coding-conventions.html) (`kotlin.code.style=official`).
- Respect the architecture rules:
  - `domain` is pure Kotlin: no Compose, Koin, serialization or platform dependencies.
  - `data` depends on `domain`; `presentation` depends on `domain`; `presentation` must not depend on `data`.
  - Dependency wiring lives only in `di`.
  - Composables are split into a stateful route and a stateless screen.
  - Mutating use cases return `Result`; UI state changes only through `onIntent()`.
- Keep platform-specific code in `androidMain` / `iosMain` and as thin as possible.

## Tests

Changes to behavior must include tests in `composeApp/src/commonTest`. Use cases, repositories, ViewModels and DI wiring are all covered today; keep it that way. Changes to the Swift code in `iosApp/iosApp` need tests in `iosApp/iosAppTests`, or in `iosApp/iosAppUITests` for what only shows on screen (run both with ⌘U in Xcode, or the `xcodebuild test` command in the README).

```bash
./gradlew :composeApp:testDebugUnitTest        # Android unit tests
./gradlew :composeApp:iosSimulatorArm64Test    # iOS simulator tests (Apple silicon Mac)
./gradlew :composeApp:iosX64Test               # iOS simulator tests (Intel Mac)
./gradlew :composeApp:allTests                 # everything
```

## Reporting issues

Use the issue templates. For bugs include reproduction steps, expected and actual behavior, platform, and tool versions (JDK, Android Studio, Xcode). Search existing issues first.

## License

By contributing you agree that your contributions are licensed under the [Apache License 2.0](LICENSE).
