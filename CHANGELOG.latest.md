## Checkpoints public beta

The Android SDK now supports the public beta of Targeting by Checkpoint. Add a named Checkpoint in your app, such as `onboarding_completed`, then use rules in the RevenueCat dashboard to decide what each audience sees when they reach it. You can show a RevenueCat Flow or paywall, return an Offering for a custom paywall, or let the customer continue. You can update these rules without shipping a new app version.

To opt in from Kotlin, use `@OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class)`. If you used the invite-only beta, replace `InviteOnlyCheckpointsAPI` with `ExperimentalPreviewRevenueCatUIPurchasesAPI` in your opt-in annotation.

See the [Targeting by Checkpoint documentation](https://www.revenuecat.com/docs/tools/targeting/checkpoints) to get started.

## RevenueCat SDK
### ✨ New Features
* Support flexible Checkpoint fallback identities ([`9f46e67`](https://github.com/RevenueCat/purchases-android/commit/9f46e67603370787d06a0bcdc34a572a5555127c)) via Alex Tello Vidal (@alexindris) ([RevenueCat/purchases-android_internal#271](https://github.com/RevenueCat/purchases-android_internal/pull/271))
* Resolve Checkpoint alternatives from the fallback map ([`f046188`](https://github.com/RevenueCat/purchases-android/commit/f046188e80b63af8a3dffdf0be8be1eb9b2aeeaf)) via Alex Tello Vidal (@alexindris) ([RevenueCat/purchases-android_internal#270](https://github.com/RevenueCat/purchases-android_internal/pull/270))
* WFL-1101: Ignore unsupported checkpoint features ([`b04bcdd`](https://github.com/RevenueCat/purchases-android/commit/b04bcdd8c70cb8bc94b55d17b406c096d8621f82)) via Alex Tello Vidal (@alexindris) ([RevenueCat/purchases-android_internal#268](https://github.com/RevenueCat/purchases-android_internal/pull/268))
* WFL-1090: Stop on unsupported checkpoint requirements ([`e357d29`](https://github.com/RevenueCat/purchases-android/commit/e357d2937ebc38dbc4667c5202173cf9c588be62)) via Alex Tello Vidal (@alexindris) ([RevenueCat/purchases-android_internal#258](https://github.com/RevenueCat/purchases-android_internal/pull/258))
* WFL-1087: Skip unsupported checkpoint features ([`44b423d`](https://github.com/RevenueCat/purchases-android/commit/44b423d148b822885edb6e363db1021abb9b5097)) via Alex Tello Vidal (@alexindris) ([RevenueCat/purchases-android_internal#254](https://github.com/RevenueCat/purchases-android_internal/pull/254))
### 🐞 Bugfixes
* Avoid a duplicate request when a foreground call meets a jittered one ([`1713dcd`](https://github.com/RevenueCat/purchases-android/commit/1713dcd2160e4378e1868fd1957e5f9a19cfdc19)) via Toni Rico (@tonidero) ([RevenueCat/purchases-android_internal#173](https://github.com/RevenueCat/purchases-android_internal/pull/173))
* Fix NoClassDefFoundError crash when querying products on some devices ([`d8dbb78`](https://github.com/RevenueCat/purchases-android/commit/d8dbb78c0e080ce46c304991bca337e356f52796)) via Toni Rico (@tonidero) ([RevenueCat/purchases-android_internal#233](https://github.com/RevenueCat/purchases-android_internal/pull/233))
### 📦 Dependency Updates
* \[RENOVATE\] Update dependency fastlane-plugin-revenuecat_internal to v0.8.0 ([`6f2ad34`](https://github.com/RevenueCat/purchases-android/commit/6f2ad34334fa7fd1794cbe65bbc1bc9552de26bd)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases-android_internal#277](https://github.com/RevenueCat/purchases-android_internal/pull/277))
* \[RENOVATE\] Update dependency revenuecat to v6.7.0 ([`4e4f396`](https://github.com/RevenueCat/purchases-android/commit/4e4f396224a7e9239fc1460217d84d7b1283f599)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases-android_internal#276](https://github.com/RevenueCat/purchases-android_internal/pull/276))
* \[RENOVATE\] Update dependency fastlane-plugin-revenuecat_internal to v0.7.0 ([`5fd1e04`](https://github.com/RevenueCat/purchases-android/commit/5fd1e047313abad91801b97c1bb2508041e87bea)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases-android_internal#274](https://github.com/RevenueCat/purchases-android_internal/pull/274))
* \[RENOVATE\] Update dependency revenuecat to v6.6.0 ([`1ee774d`](https://github.com/RevenueCat/purchases-android/commit/1ee774d7e34d31bd0461e85f62671533338800be)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases-android_internal#256](https://github.com/RevenueCat/purchases-android_internal/pull/256))
* \[RENOVATE\] Update dependency fastlane-plugin-sentry to v2.8.3 ([`8adcb12`](https://github.com/RevenueCat/purchases-android/commit/8adcb12689c86c7decdfbafa305e804579e6aa43)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases-android_internal#273](https://github.com/RevenueCat/purchases-android_internal/pull/273))

## RevenueCatUI SDK
### ✨ New Features
* feat(checkpoints): use the experimental UI API opt-in ([`464544a`](https://github.com/RevenueCat/purchases-android/commit/464544a7b0a3c003d918c87908eb9dd8148251f6)) via Cesar de la Vega (@vegaro) ([RevenueCat/purchases-android_internal#244](https://github.com/RevenueCat/purchases-android_internal/pull/244))
### 🐞 Bugfixes
* fix(paywalls): Fix crash when a paywall result is delivered after process death ([`ba3b7a5`](https://github.com/RevenueCat/purchases-android/commit/ba3b7a58f7c4c83711b3120942314f8707cdb373)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases-android_internal#249](https://github.com/RevenueCat/purchases-android_internal/pull/249))
### Paywallsv2
#### ✨ New Features
* feat(PaywallsV2): open URLs for web_view components on open_url requests ([`405c081`](https://github.com/RevenueCat/purchases-android/commit/405c08157b9a7497d31700851b46afc74a7e02d4)) via Franco Correa (@francocorreasosa) ([RevenueCat/purchases-android_internal#80](https://github.com/RevenueCat/purchases-android_internal/pull/80))

### 🔄 Other Changes
* ci: remove Emerge snapshot infrastructure ([`b3534e9`](https://github.com/RevenueCat/purchases-android/commit/b3534e9d3e14535470dee56e25eed18979ed7cc4)) via Rick (@rickvdl) ([RevenueCat/purchases-android_internal#266](https://github.com/RevenueCat/purchases-android_internal/pull/266))
* ci: upload Compose preview snapshots to Sentry ([`f47a9b0`](https://github.com/RevenueCat/purchases-android/commit/f47a9b033548518b05c59f49fe5cd0bc47509c3b)) via Rick (@rickvdl) ([RevenueCat/purchases-android_internal#265](https://github.com/RevenueCat/purchases-android_internal/pull/265))
* ci: upload Paparazzi snapshots to Sentry ([`cdcd508`](https://github.com/RevenueCat/purchases-android/commit/cdcd5081b8336b966abfdc022174b2a7dfde275d)) via Rick (@rickvdl) ([RevenueCat/purchases-android_internal#260](https://github.com/RevenueCat/purchases-android_internal/pull/260))
* ci: remove Emerge size analysis ([`af6f619`](https://github.com/RevenueCat/purchases-android/commit/af6f619db636b15e67e4ce5adc4e4dffdd9244e5)) via Rick (@rickvdl) ([RevenueCat/purchases-android_internal#231](https://github.com/RevenueCat/purchases-android_internal/pull/231))
* WFL-1104: Decode checkpoint rule fallbacks ([`9c5622e`](https://github.com/RevenueCat/purchases-android/commit/9c5622e42fc3af075c6bd3585c576207341ce788)) via Alex Tello Vidal (@alexindris) ([RevenueCat/purchases-android_internal#269](https://github.com/RevenueCat/purchases-android_internal/pull/269))
* WFL-1081: Retain checkpoint required features ([`f7d1344`](https://github.com/RevenueCat/purchases-android/commit/f7d1344e6991e112b250d8ca0b4d522747a979a7)) via Alex Tello Vidal (@alexindris) ([RevenueCat/purchases-android_internal#253](https://github.com/RevenueCat/purchases-android_internal/pull/253))
* test(billing): reproduce Play billing connection hangs ([`86d576b`](https://github.com/RevenueCat/purchases-android/commit/86d576bc468a49996b9fc4d223cbda67d50e65fd)) via Cesar de la Vega (@vegaro) ([RevenueCat/purchases-android_internal#97](https://github.com/RevenueCat/purchases-android_internal/pull/97))
* ci: link public commits and internal PRs in release notes ([`97ed50c`](https://github.com/RevenueCat/purchases-android/commit/97ed50c59bf20338f0c9ba40bbc1da0bbd0c0bdc)) via Antonio Pallares (@ajpallares) ([RevenueCat/purchases-android_internal#250](https://github.com/RevenueCat/purchases-android_internal/pull/250))
