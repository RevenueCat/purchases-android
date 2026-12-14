fastlane documentation
----

# Installation

Make sure you have the latest version of the Xcode command line tools installed:

```sh
xcode-select --install
```

For _fastlane_ installation instructions, see [Installing _fastlane_](https://docs.fastlane.tools/#installing-fastlane)

# Available Actions

## Android

### android build_sdk_update_test_apps

```sh
[bundle exec] fastlane android build_sdk_update_test_apps
```

Build the SDK update test apps

### android run_sdk_update_test

```sh
[bundle exec] fastlane android run_sdk_update_test
```

Run an SDK update Maestro test case

### android setup_local_properties

```sh
[bundle exec] fastlane android setup_local_properties
```

Fetch integration test secrets from 1Password and write them to local.properties

Requires the 1Password CLI (op) to be installed and signed in

### android test

```sh
[bundle exec] fastlane android test
```

Runs all the tests

### android setup_dev

```sh
[bundle exec] fastlane android setup_dev
```

Setup development environment

### android emerge_purchases_ui_snapshot_tests

```sh
[bundle exec] fastlane android emerge_purchases_ui_snapshot_tests
```

Emerge snapshot tests

### android sdk_size_tests

```sh
[bundle exec] fastlane android sdk_size_tests
```

Build SDK size app and upload it to Emerge and Sentry

### android bump

```sh
[bundle exec] fastlane android bump
```

Replaces version numbers, updates changelog and creates PR

### android automatic_bump

```sh
[bundle exec] fastlane android automatic_bump
```

Automatically bumps version, replaces version numbers, updates changelog and creates PR

### android github_release

```sh
[bundle exec] fastlane android github_release
```

Creates github release

### android deploy

```sh
[bundle exec] fastlane android deploy
```

Upload and close a release

### android deploy_snapshot

```sh
[bundle exec] fastlane android deploy_snapshot
```

Upload a snapshot release

### android prepare_next_version

```sh
[bundle exec] fastlane android prepare_next_version
```

Creates PR changing version to next minor adding a -SNAPSHOT suffix

### android tag_current_branch

```sh
[bundle exec] fastlane android tag_current_branch
```

Tag current branch with current version number

### android build_bundle

```sh
[bundle exec] fastlane android build_bundle
```

Build app bundle

### android build_purchase_tester_bundle

```sh
[bundle exec] fastlane android build_purchase_tester_bundle
```

Build purchase tester app bundle

### android build_paywall_tester_bundle

```sh
[bundle exec] fastlane android build_paywall_tester_bundle
```

Build paywall tester app bundle

### android build_rct_tester_bundle

```sh
[bundle exec] fastlane android build_rct_tester_bundle
```

Build RCT tester app bundle

### android publish_rct_tester

```sh
[bundle exec] fastlane android publish_rct_tester
```

Publish RCT tester to the specified track on Google Play

### android run_billing_connection_repro

```sh
[bundle exec] fastlane android run_billing_connection_repro
```

Run the Play Billing connection hang repro on a dedicated emulator

Runs automatically on release branches.

Normal integration lanes exclude these tests; other instrumentation runs skip them unless billingRepro=true.

### android run_backend_integration_tests

```sh
[bundle exec] fastlane android run_backend_integration_tests
```

Run backend integration tests

### android run_purchases_integration_tests

```sh
[bundle exec] fastlane android run_purchases_integration_tests
```

Build and run purchases module integration tests on emulator

Accepts a backend_environment parameter: 'production', 'load_shedder_us_east_1', 'load_shedder_us_east_2'

### android run_custom_entitlement_computation_integration_tests

```sh
[bundle exec] fastlane android run_custom_entitlement_computation_integration_tests
```

Build and run purchases module custom entitlement computation integration tests on emulator

### android publish_to_track

```sh
[bundle exec] fastlane android publish_to_track
```

Publish to Google Play

### android publish_purchase_tester

```sh
[bundle exec] fastlane android publish_purchase_tester
```

Publish purchase tester to test track in Play Console

### android publish_paywall_tester

```sh
[bundle exec] fastlane android publish_paywall_tester
```

Publish paywall tester to the specified track on Google Play

### android build_magic_weather_compose

```sh
[bundle exec] fastlane android build_magic_weather_compose
```

Builds a Magic Weather Compose APK

### android build_custom_entitlement_computation_sample

```sh
[bundle exec] fastlane android build_custom_entitlement_computation_sample
```

Builds a Magic Weather Compose APK

### android build_admob_integration_sample

```sh
[bundle exec] fastlane android build_admob_integration_sample
```

Builds an AdMob Integration Sample APK

### android build_admob_next_gen_integration_sample

```sh
[bundle exec] fastlane android build_admob_next_gen_integration_sample
```

Builds an AdMob Next-Gen Integration Sample APK

### android build_magic_weather

```sh
[bundle exec] fastlane android build_magic_weather
```

Builds a Magic Weather APK and prompts for:
* Gradle task
* Amazon or Google API Key for RevenueCat
* Version code
* Version name
* Amazon pem path (optional)
* New application id (optional)


### android build_purchase_tester

```sh
[bundle exec] fastlane android build_purchase_tester
```

Builds a Purchase Tester APK and prompts for:
* Version code
* Version name
* Min SDK Version
* Amazon pem path (optional)


### android update_paywall_preview_resources_submodule

```sh
[bundle exec] fastlane android update_paywall_preview_resources_submodule
```

Updates paywall-preview-resources submodule and creates/updates PR

### android trigger_bump

```sh
[bundle exec] fastlane android trigger_bump
```

Trigger bump

### android trigger_bump_sdk_in_rc_mobile_app

```sh
[bundle exec] fastlane android trigger_bump_sdk_in_rc_mobile_app
```

Trigger the revenuecat-mobile-android pipeline that opens the purchases-android bump PR

### android record_and_push_paywall_template_screenshots

```sh
[bundle exec] fastlane android record_and_push_paywall_template_screenshots
```

Records Paywall template screenshots and pushes them to the repository at target_repository_path

### android record_paparazzi_screenshots

```sh
[bundle exec] fastlane android record_paparazzi_screenshots
```

Records Paparazzi screenshots for a given gradle_module

### android generate_baseline_profiles

```sh
[bundle exec] fastlane android generate_baseline_profiles
```

Generate baseline profiles using Gradle Managed Devices and create a PR with the updated profiles

----

This README.md is auto-generated and will be re-generated every time [_fastlane_](https://fastlane.tools) is run.

More information about _fastlane_ can be found on [fastlane.tools](https://fastlane.tools).

The documentation of _fastlane_ can be found on [docs.fastlane.tools](https://docs.fastlane.tools).
