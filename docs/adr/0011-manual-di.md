# ADR-0011: Manual dependency injection (AppGraph) instead of Hilt

- Status: Accepted
- Date: 2026-12-06

## Context
The object graph is small (a few repositories, one engine, billing). Hilt adds a Gradle plugin and annotation processing that must track AGP 9 / Kotlin / KSP versions. That's a real risk on a tight timeline. The blocking engine swap is already done at the Gradle level.

## Decision
One `AppGraph` created in `ResetApp.onCreate()`. ViewModels via `viewModelFactory { initializer { } }`. System-created components (AccessibilityService, FGS) reach state through the `BlockingHost` interface on the Application. Constructor injection everywhere else.

## Consequences
- No DI codegen. Explicit wiring that anyone can read in one file.
- Tests construct classes with fakes directly.
- If the graph grows painful (> ~30 bindings), revisit Hilt or Metro.
