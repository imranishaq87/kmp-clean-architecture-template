# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- GitHub Actions CI: Android unit tests (shared and architecture tests included), Android lint and the debug build on Ubuntu, and the shared tests on an iOS simulator on macOS, for pushes and pull requests to `main`.

## [0.1.0] - 2026-12-21

First release.

### Added

- Initial Kotlin Multiplatform template targeting Android and iOS with a single `composeApp` Gradle module.
- Clean Architecture layers: `domain` (models, repository interface, use cases), `data` (DTO, mapper, in-memory data source and repository) and `presentation`.
- Task list sample feature with add, toggle and delete, built with MVI (`TasksState`, `TasksIntent`, `TasksEffect`, `TasksViewModel`).
- Compose Multiplatform UI shared across Android and iOS, with an `AppTheme` design system entry point.
- Koin dependency injection (`DataModule`, `DomainModule`, `PresentationModule`, `initKoin()`).
- Native SwiftUI iOS app with two tabs: the shared Compose UI and a native SwiftUI list driven by the same shared `TasksViewModel` through a bridge.
- Unit tests in `commonTest` for use cases, repository, ViewModel and DI wiring, plus architecture tests that keep the layers apart.
- iOS tests: `iosAppTests` (XCTest for `TasksObservable`, run against the real shared code) and `iosAppUITests` (XCUITest for the SwiftUI screen's message banner and keyboard).
- Android release build with R8 shrinking and optional signing from a git-ignored `keystore.properties`; backup rules; light and dark launch theme.
- App icon for iOS and a matching adaptive (and themed) icon for Android.
- The keyboard can be hidden in both UIs: tap outside the field, scroll the list, or use the keyboard's Done key or button.
- Documentation: README, CONTRIBUTING, issue and pull request templates.
- Apache License 2.0, with a NOTICE file.

### Notes

- Built with Kotlin 2.3.21, Compose Multiplatform 1.10.3, Android Gradle Plugin 8.13.2 and Gradle 8.14.9 (compileSdk and targetSdk 36). The README explains which newer versions are held back and why.

- Data is in-memory only and is lost on restart. Persistence, networking, navigation and authentication are not included (see the roadmap in the README).
