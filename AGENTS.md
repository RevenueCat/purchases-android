# AGENTS.md

This file provides guidance to AI coding agents when working with code in this repository.

## Where to make changes

RevenueCat employees should make SDK changes in [`RevenueCat/purchases`](https://github.com/RevenueCat/purchases). External contributors should open pull requests in [`RevenueCat/purchases-android`](https://github.com/RevenueCat/purchases-android).

## Common Development Commands

### Building and Testing
```bash
# Build all modules
./gradlew build

# Run unit tests
./gradlew test

# Run only backend integration tests
# (requires BACKEND_INTEGRATION_API_KEY and BACKEND_INTEGRATION_LOAD_SHEDDER_API_KEY in local.properties; tests self-skip if not set)
./gradlew :purchases:testDefaultsDebugUnitTest --tests "com.revenuecat.purchases.backend_integration_tests.*"

# Run unit tests for specific modules (flavor format: {apis}{buildType})
./gradlew :purchases:testDefaultsDebugUnitTest
./gradlew :purchases:testCustomEntitlementComputationDebugUnitTest
./gradlew :ui:revenuecatui:testDefaultsDebugUnitTest

# Run Android instrumentation tests
./gradlew connectedAndroidTest

# Run instrumentation tests for specific modules
./gradlew :purchases:connectedDefaultsDebugAndroidTest
./gradlew :ui:revenuecatui:connectedDefaultsDebugAndroidTest

# Run integration tests (requires device/emulator)
./gradlew :integration-tests:connectedDebugAndroidTest
```

### Code Quality and Analysis
```bash
# Run lint (static code analysis)
./gradlew lint

# Run detekt (static code analysis)
./gradlew detektAll

# Run detekt with auto-correct
./gradlew detektAll --auto-correct

# Create detekt baseline (last resort, see Guardrails: CI fails PRs that grow it)
./gradlew detektAllBaseline

# API compatibility check (using Metalava)
./scripts/api-check.sh

# Generate API signatures (using Metalava)
./scripts/api-dump.sh

# Check the dependencies shipped with the published modules (using Dependency Guard)
./gradlew dependencyGuard

# Accept intended dependency changes (rewrites the `dependencies/*.txt` baselines)
./gradlew dependencyGuardBaseline
```

### UI Screenshot Testing (Paparazzi)
```bash
# Generate/verify snapshots
./gradlew :ui:revenuecatui:recordPaparazziDebug
./gradlew :ui:revenuecatui:verifyPaparazziDebug
```

### Fastlane Commands
```bash
# Setup development environment (links pre-commit hooks)
bundle exec fastlane setup_dev

# Run tests
bundle exec fastlane test

# Run backend integration tests
bundle exec fastlane run_backend_integration_tests
```

## Project Architecture

### Module Structure
This is a multi-module Android project with clear separation of concerns:

- **`:purchases`** - Core SDK module containing main API, business logic, networking, billing abstractions
- **`:ui:revenuecatui`** - Jetpack Compose UI module for paywalls and customer center (min SDK 24, depends on `:purchases`)
- **`:ui:debugview`** - Debug utilities and UI for development (depends on `:purchases`)
- **`:feature:amazon`** - Amazon Appstore integration as separate feature module (depends on `:purchases`)
- **`:bom`** - Bill of Materials for dependency management
- **`:baselineprofile`** - Performance optimization profiles
- **`:integration-tests`** - Integration test suite
- **`:examples/*`** - Sample applications and testers

### Key Architectural Patterns

#### Core Purchases Module
- **Orchestrator Pattern**: `PurchasesOrchestrator` as central coordinator
- **Abstract Factory**: `BillingAbstract` for different store implementations
- **Backend/Cache Layer**: `Backend` for networking, `DeviceCache` for local storage
- **Manager Pattern**: `IdentityManager`, `SubscriberAttributesManager`, `EventsManager`

#### UI Modules
- **MVVM Pattern**: ViewModels with Jetpack Compose UI
- **Main Components**: `PaywallViewModel`, `CustomerCenterViewModel`

### Product Flavors
The `purchases` module has 1 flavor dimension:
- **`apis`**: `defaults` (standard) or `customEntitlementComputation` (custom entitlement computation variant)

Variant names combine the flavor and build type, e.g. `defaultsDebug`, `customEntitlementComputationRelease`.

### API Annotations
- **`@InternalRevenueCatAPI`** - APIs that are public only to be accessible by other modules or hybrid SDKs, not intended for external developer use
- **`@ExperimentalPreviewRevenueCatPurchasesAPI`** - Public APIs for developers that may change before being made stable
- **`@ExperimentalPreviewRevenueCatUIPurchasesAPI`** - Same as above but for the `:ui:revenuecatui` module
- **`@InviteOnlyCheckpointsAPI`** - Checkpoints APIs in `:ui:revenuecatui` available to invited developers only; tracked by Metalava but hidden from Dokka

## Design and Implementation Conventions

- Use `@Poko` for public value models to avoid `copy`/`componentN` compatibility obligations. See the [v9 migration](migrations/v9-MIGRATION.md) and [detekt configuration](config/detekt/detekt.yml).
- Avoid new public sealed hierarchies or enums. For SDK-owned hierarchies that developers should not implement, prefer non-sealed abstract classes with restricted constructors. Existing baseline exceptions are not precedents.
- When extending developer-implemented interfaces or abstract classes, provide default implementations for new methods.
- Follow comparable callback and coroutine fetch contracts. Keep successful empty/no-match results distinct from fetch failures, preserving error codes and diagnostics.
- For public and internal code, require explicit arguments for values that must be propagated between layers, even when nullable. Avoid defaults such as `= null` when omission could silently discard upstream data.
- Preserve existing JVM signatures when adding parameters; default arguments alone do not preserve binary compatibility.
- For public API changes, update and compile relevant Kotlin and Java `api-tester` consumers across applicable flavors. Generate and review API signatures; do not hand-edit them.

## Code Style

- **Imports over inline fully-qualified references**: Always add an `import` statement at the top of the file rather than using a fully-qualified name inline (e.g., write `import foo.Bar` and use `Bar`, not `foo.Bar` inline in the code).

## Testing Framework

### Technologies Used
- **JUnit 4** - Primary testing framework
- **Mockk** - Mocking framework for Kotlin
- **Robolectric** - Android unit testing
- **Espresso** - UI testing
- **AssertJ** - Fluent assertions
- **Paparazzi** - Compose UI screenshot testing
- **Coroutines Test** - Async testing

### Test Structure
- **Unit Tests**: `src/test/` directories
- **Instrumentation Tests**: `src/androidTest/` directories
- **Integration Tests**: `/integration-tests/` module
- **Backend Integration Tests**: `src/test/.../backend_integration_tests/` (requires `BACKEND_INTEGRATION_API_KEY` and `BACKEND_INTEGRATION_LOAD_SHEDDER_API_KEY` in `local.properties`; tests self-skip if not set)

## Development Workflow

### Environment Setup
1. Install [mise](https://mise.jdx.dev/) and run `mise install` in project root to install the pinned JDK (sdkman via `sdk env install` is also supported)
2. Run `bundle exec fastlane setup_dev` to link pre-commit hooks
3. Run `bundle exec fastlane setup_local_properties` to populate `local.properties` with integration test secrets from 1Password (requires `op` CLI)
4. Pre-commit hooks automatically run detekt on commits

### Code Quality
- **Lint**: Android lint for static code analysis (`./gradlew lint`)
- **Detekt**: Static code analysis with auto-correction (`./gradlew detektAll`)
- **Pre-commit Hook**: Runs detekt before each commit
- **API Compatibility**: Metalava for API checking and signature generation
- **Baseline Profiles**: Performance optimization for improved startup

### Main Entry Points
- **`Purchases`** class: Primary SDK entry point
- **`PurchasesConfiguration`**: Configuration builder
- **UI Components**: `Paywall()`, `PaywallActivityLauncher`, `CustomerCenter()`, `ShowCustomerCenter` composables

### Key Dependencies
- **Kotlin**: Primary language with coroutines for async operations
- **Jetpack Compose**: Modern UI framework
- **Kotlinx Serialization**: JSON handling
- **Google Tink**: Cryptography
- **java.net.HttpURLConnection**: HTTP networking foundation

## Build Configuration

### Gradle Structure
- **Multi-module**: Uses `include()` statements in `settings.gradle.kts`
- **Version Catalogs**: Centralized dependency management in `gradle/libs.versions.toml`
- **Flavors**: Support for different API variants (`defaults` / `customEntitlementComputation`)
- **Build Types**: Debug and release configurations

### Target Specifications
- **Compile SDK**: 36
- **Min SDK**: 23 (24 for UI modules)
- **Java**: 8+
- **Kotlin**: 2.2.21 (language level 2.1)

## Development Notes

### Backend Integration Testing
- Set `BACKEND_INTEGRATION_API_KEY` and `BACKEND_INTEGRATION_LOAD_SHEDDER_API_KEY` in `local.properties` to run locally
- Tests self-skip when API keys are not configured
- On CI, Fastlane passes keys as `ORG_GRADLE_PROJECT_*` environment variables
- Located in `backend_integration_tests` packages
- See `local.properties.example` for all configurable properties

### Sample Applications
- **MagicWeather**: Standard sample app
- **MagicWeatherCompose**: Compose-based sample
- **SampleCat**: The sample app that the dashboard download gives for the Play Store. It is the reference for app integration code. The download writes the API key and entitlement ID into its `gradle.properties`
- **CustomEntitlementComputationSample**: Sample for custom entitlement computation flavor
- **purchase-tester**: Testing app for purchase flows
- **paywall-tester**: Testing app for paywall UI
- **web-purchase-redemption-sample**: Sample for web purchase redemption

### Test Apps
- **e2etests**: End-to-end tests
- **sdksizetesting**: SDK size measurement
- **testpurchasesandroidcompatibility**: Android compatibility testing for purchases
- **testpurchasesuiandroidcompatibility**: Android compatibility testing for UI

### Release Process
- **Fastlane**: Automated release management
- **Version Management**: Centralized in `.version` file
- **Publishing**: Maven Central through Sonatype
- **Documentation**: Dokka for API docs

### Pull Request Labels

When creating a pull request, **always add one of these labels** to categorize the change. These labels determine automatic version bumps and changelog generation:

| Label      | When to Use                                                                         |
|------------|-------------------------------------------------------------------------------------|
| `pr:feat`  | New user-facing features or enhancements                                            |
| `pr:fix`   | Bug fixes                                                                           |
| `pr:other` | Internal changes, refactors, CI, docs, or anything that shouldn't trigger a release |

**Additional scope labels** (add alongside the primary label above):
- `pr:RevenueCatUI` — Changes specific to the RevenueCatUI module (paywalls, customer center)
- `feat:Paywalls_V2` — Changes related to Paywalls V2 (requires `pr:RevenueCatUI` as well)
- `feat:Customer Center` — Changes related to Customer Center (requires `pr:RevenueCatUI` as well)

## Compose UI Guidelines

- **Avoid `onSizeChanged`** — It introduces a mutable state that triggers recomposition after the first frame (first frame renders with size = 0). Prefer custom `Layout` or `SubcomposeLayout` composables to measure and position children in a single pass. Only fall back to `onSizeChanged` if a single-pass approach is too complex.
- **Avoid `CompositionLocal`** — Do not introduce new `CompositionLocal` values. Pass dependencies explicitly through function parameters instead.

## Guardrails

- **Never commit Claude-related files** — do not stage or commit `.claude/` directory, `settings.local.json`, or any AI tool configuration files
- **Never commit API keys or secrets** — do not stage or commit API keys, tokens, credentials, or any sensitive data
- **Avoid new CompositionLocals for non-UI dependencies** — for analytics, business logic, and event tracking dependencies, prefer explicit parameters/callback injection over implicit ambient state
- **Never grow the detekt baseline** — fix the finding, or `@Suppress("RuleName")` the smallest possible scope, instead of adding to `config/detekt/detekt-baseline.xml`. CI enforces this; only a detekt upgrade or a new rule justifies the `skip-baseline-growth-check` label
