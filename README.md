# kmp-clean-architecture-template

A Kotlin Multiplatform starter template featuring Clean Architecture, MVI, Compose Multiplatform, native SwiftUI integration, Koin dependency injection, and comprehensive testing.

[![CI](https://github.com/imranishaq87/kmp-clean-architecture-template/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/imranishaq87/kmp-clean-architecture-template/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.21-7F52FF.svg?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.10.3-4285F4.svg)](https://www.jetbrains.com/compose-multiplatform/)
[![Platforms](https://img.shields.io/badge/platforms-Android%20%7C%20iOS-brightgreen.svg)](#getting-started)

## Overview

This template gives you a small but complete, working app (a task list) that demonstrates how to structure a Kotlin Multiplatform project for Android and iOS. Business logic, state management and UI live in shared Kotlin code; iOS is a native SwiftUI app that can host the shared Compose UI **or** render its own native SwiftUI screen backed by the very same shared ViewModel.

It is intentionally minimal: use it as a foundation, delete the sample feature, and build yours.

## Screenshots

The sample task list with its three seeded tasks, captured from the debug builds running on an Android emulator and an iOS simulator.

**Android** (Compose Multiplatform, Android 16 emulator)

| Light theme | Dark theme |
| --- | --- |
| <img src="docs/screenshots/android-tasks-light.png" alt="Android task list in the light theme" width="260"> | <img src="docs/screenshots/android-tasks-dark.png" alt="Android task list in the dark theme" width="260"> |

**iOS** (iPhone 15 simulator, iOS 18.3)

| Shared UI tab (Compose Multiplatform) | SwiftUI tab (native, same shared ViewModel) |
| --- | --- |
| <img src="docs/screenshots/ios-shared-ui.png" alt="iOS Shared UI tab showing the Compose task list" width="260"> | <img src="docs/screenshots/ios-swiftui.png" alt="iOS SwiftUI tab showing the native task list" width="260"> |

## Features

- Clean Architecture with three layers (`domain`, `data`, `presentation`) and a strict dependency direction.
- MVI presentation: one immutable state, explicit intents, one-time effects, single `onIntent()` entry point.
- Compose Multiplatform UI shared between Android and iOS.
- Native SwiftUI iOS app with two tabs: the shared Compose UI, and a native SwiftUI list driven by the same shared `TasksViewModel` through a bridge.
- Koin 4 dependency injection with one module per layer.
- Concurrency-safe in-memory data layer (`MutableStateFlow` + `Mutex`) seeded from JSON via kotlinx.serialization.
- Validation in the domain layer (trimmed titles; blank or over-200-character titles are rejected). Mutating use cases return `kotlin.Result`.
- Tests: shared Kotlin tests in `commonTest` (use cases, repository, ViewModel, DI wiring), architecture rule tests, and Swift tests for the SwiftUI screen (XCTest and XCUITest).
- Single Gradle module and a version catalog (`gradle/libs.versions.toml`).

> Data is **in-memory only** and is lost when the app restarts. There is no database, networking, navigation library or authentication; these are on the [roadmap](#roadmap).

## Tech stack

| Area | Technology | Version |
| --- | --- | --- |
| Language | Kotlin Multiplatform | 2.3.21 |
| UI | Compose Multiplatform (plugin, runtime, foundation, ui) | 1.10.3 |
| UI | Compose Material 3 | 1.9.0 |
| UI | Material icons (core) | 1.7.3 |
| Native iOS UI | SwiftUI | Xcode 26 (tested with 26.1) |
| Build | Android Gradle Plugin / Gradle wrapper | 8.13.2 / 8.14.9 |
| DI | Koin (BOM) | 4.2.2 |
| Async | kotlinx-coroutines | 1.11.0 |
| Serialization | kotlinx-serialization-json | 1.11.0 |
| ViewModel | JetBrains lifecycle-viewmodel | 2.10.0 |
| Android | activity-compose | 1.12.4 |
| Android SDK | compileSdk / targetSdk / minSdk | 36 / 36 / 24 |
| JVM target | Java | 11 (JDK 17+ to run Gradle) |

These are the newest versions that still build on every supported Mac and keep Android lint fully working. Newer releases exist but are held back on purpose:

- Compose Multiplatform 1.11+ and Kotlin 2.5+ drop Intel Macs (the `iosX64` simulator target, and for Kotlin 2.5 the Intel Mac compiler).
- Compose Multiplatform 1.13, lifecycle 2.11 and activity-compose 1.13 need Android Gradle Plugin 9 and compileSdk 37. AGP 9 changes how a Kotlin Multiplatform app is laid out (a separate Android app module), so it is a project of its own.
- Kotlin 2.4+ libraries can't be fully read by lint in AGP 8.x, so Kotlin stays on 2.3 until the move to AGP 9.

All versions are defined in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Architecture overview

```mermaid
flowchart TD
    subgraph Platform["Platform entry points"]
        A["Android: TemplateApplication, MainActivity"]
        I["iOS: iOSApp.swift, ContentView.swift, MainViewController"]
    end

    DI["di: Koin modules (wires everything)"]

    subgraph Presentation["presentation"]
        P["TasksViewModel, TasksScreen, TasksContract"]
    end

    subgraph Domain["domain (pure Kotlin)"]
        D["models, TaskRepository interface, use cases"]
    end

    subgraph Data["data"]
        DA["InMemoryTaskRepository, data source, DTO, mapper"]
    end

    A --> DI
    I --> DI
    A --> P
    I --> P
    DI -.-> P
    DI -.-> DA
    DI -.-> D
    P --> D
    DA --> D
```

Dependencies point **inward**: `presentation → domain ← data`. The `domain` layer knows nothing about either neighbour. The `di` package is the only place where concrete data classes are bound to domain interfaces.

An MVI intent round-trip:

```mermaid
sequenceDiagram
    participant UI as UI (Compose / SwiftUI)
    participant VM as TasksViewModel
    participant UC as UseCase
    participant R as TaskRepository
    participant F as Repository Flow

    UI->>VM: onIntent(Add("Buy milk"))
    VM->>UC: AddTaskUseCase(title)
    UC->>UC: trim and validate
    UC->>R: addTask(title)
    R->>R: Mutex.withLock, update MutableStateFlow
    R-->>UC: Task
    UC-->>VM: Result.success / failure
    R-->>F: emits new list
    F-->>VM: ObserveTasksUseCase collects
    VM-->>VM: state.update(tasks = ...)
    VM-->>UI: StateFlow emits TasksState
    VM-->>UI: effects emits ShowMessage (only if the add failed)
```

The task list in `TasksState` is driven **only** by the repository flow; the ViewModel never edits the list locally. Repository writes are serialized with a `Mutex`, so concurrent intents cannot corrupt state.

### Dependency rules

| Layer | May depend on | Must not depend on |
| --- | --- | --- |
| `domain` | Kotlin stdlib, coroutines (`Flow`) | `data`, `presentation`, `di`, Compose, Koin, platform APIs |
| `data` | `domain`, kotlinx-serialization | `presentation`, `di` |
| `presentation` | `domain`, Compose, lifecycle ViewModel | `data` |
| `di` | all layers | n/a (the composition root) |
| Platform code (`androidMain`, `iosMain`, Swift) | shared code via `di` and `presentation` | business logic of its own |

These rules are checked automatically by `ArchitectureTest` (in `composeApp/src/androidUnitTest/kotlin/architecture/`), which runs with the Android unit tests. It scans the Kotlin sources of every production source set (`commonMain`, `androidMain`, `iosMain`) for imports and fully-qualified names that break the `domain`, `data` and `presentation` rows above (it also stops `presentation` from using `di`, and `core` from depending on any other layer), checks that `domain` only uses the Kotlin standard library and coroutines, that `di` declares no classes, and that every file belongs to a layer. It reads source text only, so it does not check Swift code or dependencies hidden behind type aliases or reflection.

## Project structure

```
.
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/libs.versions.toml            # version catalog
├── composeApp/
│   ├── build.gradle.kts
│   └── src/
│       ├── commonMain/kotlin/com/example/app/
│       │   ├── App.kt
│       │   ├── core/designsystem/Theme.kt          # AppTheme
│       │   ├── domain/
│       │   │   ├── model/                          # Task, TaskException
│       │   │   ├── repository/                     # TaskRepository (interface)
│       │   │   └── usecase/                        # Observe/Add/Toggle/Delete use cases
│       │   ├── data/
│       │   │   ├── source/                         # TaskDto, InMemoryTaskDataSource
│       │   │   ├── mapper/                         # TaskMapper
│       │   │   └── repository/                     # InMemoryTaskRepository
│       │   ├── di/                                 # DataModule, DomainModule, PresentationModule, Koin.kt
│       │   └── presentation/feature/tasks/         # TasksContract, TasksViewModel, TasksScreen, components/
│       ├── commonTest/                             # use case, repository, ViewModel, DI tests
│       ├── androidUnitTest/                        # architecture rule tests (JVM only)
│       ├── androidMain/                            # TemplateApplication, MainActivity, TasksScreenPreview
│       └── iosMain/                                # MainViewController, KoinIos, TasksViewModelBridge (in feature/tasks)
└── iosApp/
    ├── iosApp.xcodeproj
    ├── Configuration/Config.xcconfig               # BUNDLE_ID, APP_NAME
    ├── iosApp/                                     # iOSApp.swift, ContentView.swift, NativeTasksView.swift, TasksObservable.swift
    ├── iosAppTests/                                # XCTest for TasksObservable
    └── iosAppUITests/                              # XCUITest for the SwiftUI screen
```

## MVI explained

Each screen defines a contract: one immutable state, the intents a user can trigger, and one-time effects.

```kotlin
data class TasksState(
    val tasks: List<Task> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

sealed interface TasksIntent {
    data object Load : TasksIntent
    data class Add(val title: String) : TasksIntent
    data class Toggle(val id: String) : TasksIntent
    data class Delete(val id: String) : TasksIntent
}

sealed interface TasksEffect {
    data class ShowMessage(val message: String) : TasksEffect
}
```

`TasksViewModel` exposes:

- `state: StateFlow<TasksState>` for rendering,
- `effects: Flow<TasksEffect>`, backed by a `Channel`, for one-shot messages such as snackbars, sent when an add, toggle or delete fails and when a delete succeeds (load errors go into `state.error` instead). They are not replayed on recomposition, are kept while the UI is stopped, and if more than 64 pile up the oldest are dropped, so sending never blocks,
- `onIntent(intent)`, the only way the UI changes anything.

`TasksViewModel` starts loading once when it is created (in the loading state, so no empty list flashes first); `Load` is only needed to retry. `TasksRoute` collects state and effects and passes everything to the stateless `TasksScreen`, which takes only plain state and callbacks, so it can be rendered on its own: `TasksScreenPreview.kt` in `androidMain` previews it in Android Studio in each state (loaded, empty, loading, error, and dark mode). On iOS the SwiftUI tab uses the same ViewModel through `TasksViewModelBridge` and an `ObservableObject`.

## Dependency injection

Koin modules live in `composeApp/src/commonMain/kotlin/com/example/app/di/`. `initKoin()` starts Koin with `appModules`; Android calls it from `TemplateApplication` (with `androidContext`), iOS calls it once from `iOSApp.swift` via a helper in `iosMain`.

| Module | Layer | Provides |
| --- | --- | --- |
| `dataModule` | data | `InMemoryTaskDataSource` (singleton, seeded), `InMemoryTaskRepository` bound to `TaskRepository` (singleton) |
| `domainModule` | domain | The four use cases (factories) |
| `presentationModule` | presentation | `TasksViewModel` (via `viewModelOf`) |

Both iOS tabs resolve the same singleton repository, so they show the same data.

## Getting started

### Prerequisites

- JDK 17 or newer (to run Gradle)
- Android Studio (recent stable) with Android SDK Platform 36
- For iOS: macOS with Xcode 26 (developed and tested with Xcode 26.1; older versions are untested)

### Android

```bash
./gradlew :composeApp:assembleDebug     # build the debug APK
./gradlew :composeApp:installDebug      # install on a connected device or emulator
```

Or open the project in Android Studio and run the `composeApp` configuration.

Release builds are shrunk and obfuscated with R8 (`composeApp/proguard-rules.pro`), and Koin's logger only runs in debug builds. To sign them, create a keystore and point `keystore.properties` at it (both stay out of Git):

```bash
cp keystore.properties.example keystore.properties   # then fill in the path, alias and passwords
./gradlew :composeApp:assembleRelease                # signed APK if keystore.properties exists, unsigned otherwise
./gradlew :composeApp:bundleRelease                  # App Bundle for Google Play
```

Auto Backup is on but backs up nothing yet, because tasks only live in memory. When you add storage, list what to keep in `res/xml/backup_rules.xml` (Android 6–11) and `res/xml/data_extraction_rules.xml` (Android 12+).

### iOS

1. Open `iosApp/iosApp.xcodeproj` in Xcode.
2. Pick a simulator or device and press Run.

The first build compiles the Kotlin code through a Gradle run-script build phase, so it takes longer. To build only the framework:

```bash
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64   # Apple Silicon Mac
./gradlew :composeApp:linkDebugFrameworkIosX64              # Intel Mac
```

The app targets iOS 15.3+. To sign for a device, set `TEAM_ID` in `iosApp/Configuration/Config.xcconfig`. The app icon is `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png` (1024×1024, no transparency); the Android launcher icon in `composeApp/src/androidMain/res/drawable/ic_launcher_*.xml` matches it. To rebrand, replace both.

Arm64 builds (devices, and simulators on Apple silicon) may show a linker warning that `libicu.icudtl_dat.o` "was built for newer iOS version (17.2) than being linked (15.3)". That object is the ICU data bundled with Compose Multiplatform (Skiko); it holds data, not code, so the warning is harmless on iOS 15.3–17.1. It goes away if you raise `IPHONEOS_DEPLOYMENT_TARGET` to 17.2, at the cost of dropping older iOS versions.

### Sharing the project

`local.properties` holds the absolute path to your Android SDK, which includes your user name, and `keystore.properties` holds signing passwords. Both are gitignored, so Git never picks them up, but a plain zip of the folder would include them. To share the project without Git, zip it without local and generated files:

```bash
zip -r ../kmp-clean-architecture-template.zip . -x 'local.properties' 'keystore.properties' '*.jks' '*.keystore' 'build/*' '*/build/*' '.gradle/*' '.kotlin/*' '.idea/*' '*/xcuserdata/*' '*.DS_Store'
```

The person receiving it gets a new `local.properties` when they open the project in Android Studio, or can set `ANDROID_HOME` to their SDK path instead.

## Testing

```bash
./gradlew :composeApp:testDebugUnitTest      # Android (JVM) unit tests
./gradlew :composeApp:iosSimulatorArm64Test  # iOS simulator tests (Apple Silicon Mac)
./gradlew :composeApp:iosX64Test             # iOS simulator tests (Intel Mac)
./gradlew :composeApp:allTests               # all targets
```

Reports are written under `composeApp/build/reports/tests/` (HTML) and `composeApp/build/test-results/` (XML).

The Swift code has two test targets, both run by the `iosApp` scheme:

- `iosAppTests` (`iosApp/iosAppTests/`, XCTest): runs inside the app, against the real shared code, and covers `TasksObservable`: adding, toggling and deleting, failed adds keeping the text, and messages.
- `iosAppUITests` (`iosApp/iosAppUITests/`, XCUITest): drives the SwiftUI tab and checks the message banner (appears, hides itself, hides on tap) and the keyboard (the Done button hides it and keeps the text; return adds the task).

Run them with ⌘U in Xcode, or:

```bash
xcrun simctl list devices available   # pick a simulator and note its iOS version
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'platform=iOS Simulator,name=iPhone 15,OS=18.3.1'
```

Use a simulator from your own list. The UI tests take about a minute. `OS=` is needed when the simulator doesn't exist for the newest iOS version Xcode ships with; without it, `xcodebuild` reports that no device matches.

## Adding a new feature

Example: a `notes` feature.

1. **Domain** (`domain/`): add `model/Note.kt`, `repository/NoteRepository.kt` (interface), and use cases in `usecase/` (for example `ObserveNotesUseCase`, `AddNoteUseCase`). Keep it pure Kotlin; return `Result` from mutating use cases.
2. **Data** (`data/`): add `source/NoteDto.kt` and a data source, `mapper/NoteMapper.kt`, and `repository/…NoteRepository.kt` implementing the domain interface.
3. **DI** (`di/`): bind the repository in `DataModule.kt`, register use cases in `DomainModule.kt`, and register the ViewModel in `PresentationModule.kt`.
4. **Presentation** (`presentation/feature/notes/`): add `NotesContract.kt` (state, intents, effects), `NotesViewModel.kt`, and `NotesScreen.kt` (a stateful `NotesRoute` plus a stateless `NotesScreen`).
5. **Wire the UI**: show the route from `App.kt` (there is no navigation library yet).
6. **Tests** (`commonTest/`): test use cases, repository, ViewModel and DI resolution, reusing the fake repository pattern in `testing/`.
7. **iOS (optional)**: expose the ViewModel to Swift with a bridge in `iosMain` under the feature's package, like `presentation/feature/tasks/TasksViewModelBridge.kt`.

## Customizing the template

1. **Package**: move `com/example/app` to your package in every source set (`commonMain`, `commonTest`, `androidMain`, `iosMain`) and update `package`/`import` statements.
2. **Android**: change `namespace` and `applicationId` in `composeApp/build.gradle.kts`.
3. **iOS**: change `BUNDLE_ID` and `APP_NAME` in `iosApp/Configuration/Config.xcconfig`.
4. **Framework name**: if you change `baseName = "ComposeApp"` in `composeApp/build.gradle.kts`, also update `import ComposeApp` in the Swift files and the `OTHER_LDFLAGS` entry in the Xcode project.
5. **Project name**: change `rootProject.name` in `settings.gradle.kts`.

Steps 1 and 2 can be done with the script below. Save it as `rename-package.sh` in the repository root, commit or back up your work first, then run it from the repository root:

```bash
bash rename-package.sh com.yourcompany.yourapp
```

```bash
#!/usr/bin/env bash
# Renames the Kotlin package com.example.app to the package given as $1.
# Usage (from the repository root): bash rename-package.sh com.yourcompany.yourapp
set -euo pipefail

OLD=com.example.app
NEW=${1:?usage: bash rename-package.sh <new.package.name>}
SETS="commonMain commonTest androidMain iosMain"

# Lowercase package with at least two segments, e.g. com.example.todo or io.acme.app.
if ! printf '%s' "$NEW" | grep -Eq '^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$'; then
  echo "Invalid package name: '$NEW'. Nothing was changed." >&2
  exit 1
fi
if [ "$NEW" = "$OLD" ]; then
  echo "New package is the same as $OLD. Nothing was changed." >&2
  exit 1
fi

OLD_DIR=$(printf '%s' "$OLD" | tr . /)
NEW_DIR=$(printf '%s' "$NEW" | tr . /)

# Pre-flight: check every source set before touching anything.
found=0
for set in $SETS; do
  base="composeApp/src/$set/kotlin"
  [ -d "$base/$OLD_DIR" ] || continue
  found=1
  if [ -e "$base/$NEW_DIR" ]; then
    echo "Destination already exists: $base/$NEW_DIR. Nothing was changed." >&2
    exit 1
  fi
done
if [ "$found" -eq 0 ]; then
  echo "No $OLD_DIR directory found (already renamed?). Nothing was changed." >&2
  exit 1
fi

# 1. Move each source set's package directory. Moving through a temporary
#    directory also works when the new package is nested inside the old one.
for set in $SETS; do
  base="composeApp/src/$set/kotlin"
  [ -d "$base/$OLD_DIR" ] || continue
  tmp=$(mktemp -d "$base/.rename.XXXXXX")
  mv "$base/$OLD_DIR" "$tmp/pkg"
  mkdir -p "$(dirname "$base/$NEW_DIR")"
  mv "$tmp/pkg" "$base/$NEW_DIR"
  rmdir "$tmp"
  # Remove parents of the old directory only if they are now empty.
  # rmdir never deletes a directory that still contains files.
  dir=$(dirname "$base/$OLD_DIR")
  while [ "$dir" != "$base" ] && rmdir "$dir" 2>/dev/null; do
    dir=$(dirname "$dir")
  done
  echo "Moved $base/$OLD_DIR -> $base/$NEW_DIR"
done

# 2. Rewrite package/import statements, KDoc references, and the Android
#    namespace/applicationId. Dots are escaped so they match literally, and the
#    old name must not be followed by a letter or digit (so com.example.apple is left alone).
OLD_RE=$(printf '%s' "$OLD" | sed 's/\./\\./g')
if sed --version >/dev/null 2>&1; then INPLACE=(-i); else INPLACE=(-i ''); fi # GNU vs BSD sed
find composeApp -type f \( -name '*.kt' -o -name '*.kts' -o -name '*.xml' \) -not -path '*/build/*' -print0 |
  xargs -0 sed "${INPLACE[@]}" -e "s/${OLD_RE}\([^A-Za-z0-9_]\)/${NEW}\1/g" -e "s/${OLD_RE}\$/${NEW}/"

echo "Renamed $OLD to $NEW. Review the changes before committing."
```

The script:

- checks the new name and every destination folder before changing anything, and stops without changes if the name is invalid, the destination already exists, or the template was already renamed;
- moves only `com/example/app` in each source set and removes old parent folders only if they are empty, so names like `com.example.todo` are safe;
- matches the old package name literally (dots escaped), and leaves names that merely start with it, such as `com.example.apple`, alone;
- rewrites `package`/`import` statements in `.kt` files and `namespace`/`applicationId` in `composeApp/build.gradle.kts` (change `applicationId` again afterwards if it should differ from the package);
- works with both macOS (BSD) and Linux (GNU) `sed`.

Swift code does not reference the Kotlin package, so iOS only needs step 3. Run `./gradlew :composeApp:testDebugUnitTest` afterwards to confirm everything still compiles.

## Known limitations

- Tasks live in memory and are lost when the app restarts.
- The two iOS tabs use separate `TasksViewModel` instances that share one repository, so changes in one tab appear in the other.
- CI ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs the Android unit tests (including the shared and architecture tests), Android lint, the debug build, and the shared tests on an iOS simulator, for pushes and pull requests to `main`. The Swift XCTest and XCUITest suites and release builds are not run in CI; run them locally (see [Testing](#testing)).
- iOS Release builds and App Store archives have not been tested; only Debug builds on the simulator and a device have.
- Some newer dependency versions are held back to keep Intel Macs and Android lint working (see [Tech stack](#tech-stack)).
- The sample app's own version (`versionName` on Android, `CFBundleShortVersionString` on iOS) starts at 1.0.0 and is separate from the template's release version in [CHANGELOG.md](CHANGELOG.md). Set it for your own app.

## Roadmap

- Persistence with SQLDelight or Room KMP
- Networking with Ktor
- Navigation
- Multi-module split (per layer or per feature)
- Screenshot tests
- Desktop and web targets

## Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Licensed under the Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
