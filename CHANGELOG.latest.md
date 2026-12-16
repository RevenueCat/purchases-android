## RevenueCat SDK
### 🐞 Bugfixes
* fix(android): resolve Checkpoint requirements before rule eligibility ([`1369868`](https://github.com/RevenueCat/purchases-android/commit/13698685c4ca729ea7f8e55de5d9c07ea265dbbc)) via Alex Tello Vidal (@alexindris) ([RevenueCat/purchases#224](https://github.com/RevenueCat/purchases/pull/224))
* Fix crash when Google Play services throws `IllegalArgumentException` fetching the advertising ID ([`cc50a4b`](https://github.com/RevenueCat/purchases-android/commit/cc50a4b28dc8ca370b5611cf40d0bb120380e4a9)) via Josh Holtz (@joshdholtz) ([RevenueCat/purchases-android_internal#281](https://github.com/RevenueCat/purchases-android_internal/pull/281))
### 📦 Dependency Updates
* \[RENOVATE\] Update dependency fastlane-plugin-revenuecat_internal to v0.9.0 (android) ([`5ec516d`](https://github.com/RevenueCat/purchases-android/commit/5ec516dc0bd59ae84e00acf9f9ca3f1179aa18fc)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#259](https://github.com/RevenueCat/purchases/pull/259))
* \[RENOVATE\] Update dependency fastlane to v2.243.0 ([`d7e2256`](https://github.com/RevenueCat/purchases-android/commit/d7e22561cca5d1a318d2532819403008fc523ba2)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases-android_internal#284](https://github.com/RevenueCat/purchases-android_internal/pull/284))

### 🔄 Other Changes
* android - Builds `:codegen` package with Java 21 via JayShortway (@JayShortway) ([RevenueCat/purchases#271](https://github.com/RevenueCat/purchases/pull/271))
* ci: give every SDK's CircleCI schedules unique names ([`da0c05f`](https://github.com/RevenueCat/purchases-android/commit/da0c05f323c1e2a13c696993e2f34708aa474285)) via Antonio Pallares (@ajpallares) ([RevenueCat/purchases#228](https://github.com/RevenueCat/purchases/pull/228))
* ci: replace deprecated pipeline.trigger_source with pipeline.trigger.type ([`047b675`](https://github.com/RevenueCat/purchases-android/commit/047b67543236eb3471593e18cdf143f847ff5df7)) via Toni Rico (@tonidero) ([RevenueCat/purchases#221](https://github.com/RevenueCat/purchases/pull/221))
* docs: clarify where to make SDK changes ([`4eb33be`](https://github.com/RevenueCat/purchases-android/commit/4eb33bea47626d5f088c034c3a9a96d80009a43a)) via Antonio Pallares (@ajpallares) ([RevenueCat/purchases#182](https://github.com/RevenueCat/purchases/pull/182))
* test(android): Adds missing `store_test_results` steps ([`81a4895`](https://github.com/RevenueCat/purchases-android/commit/81a48959e18dde069b9f45d155a193312078253f)) via JayShortway (@JayShortway) ([RevenueCat/purchases#175](https://github.com/RevenueCat/purchases/pull/175))
* ci: run Renovate on every SDK folder via Álvaro Brey
* ci: declare fastlane plugins in each SDK's Gemfile via Álvaro Brey
* test(android): removes unnecessary model mocks via JayShortway
* test(android): removes unnecessary mock log and listener mocks via JayShortway
* test(android): removes unnecessary `ThreadPoolExecutor` mocks via JayShortway
* test(android): removes an unnecessary mock in `OfferingVideoPredownloaderTest` via JayShortway
* test(android): removes unnecessary `UrlConnection` mocks via JayShortway
* ci(android): develop, export and release android from the monorepo via Álvaro Brey
