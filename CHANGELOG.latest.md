## RevenueCat SDK
### ✨ New Features
* [ADS-774] Configure the initial ad recording state via Pol Miro (@polmiro)
* [ADS-774] Add a runtime ad recording toggle via Pol Miro (@polmiro)
### 🐞 Bugfixes
* Improve ETag cache validation via Toni Rico (@tonidero)
* fix(paywalls): avoid skipping concurrent remote font downloads via Rick (@rickvdl)
* [EXTERNAL] fix: Use proxyURL for diagnostics, paywall events and ad events by @jlajlar via Toni Rico (@tonidero)
* Fix crash when the SDK is closed while a request waits on a source health check via Toni Rico (@tonidero)
### 📦 Dependency Updates
* [RENOVATE] Update dependency revenuecat to v6.5.0 via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update dependency fastlane-plugin-sentry to v2.8.2 via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update dependency fastlane-plugin-revenuecat_internal to v0.5.0 via RevenueCat Git Bot (@RCGitBot)
### Checkpoints
#### ✨ New Features
* feat(admob): checkpoint ad presenters for the legacy adapter via Peter Porfy (@peterporfy)
* feat(admob-next-gen): checkpoint ad presenters via Peter Porfy (@peterporfy)

## RevenueCatUI SDK
### ✨ New Features
* feat: use the start screen in workflow preview links via Facundo Menzella (@facumenzella)
* feat: Support checkpoint variant preview links via Facundo Menzella (@facumenzella)
* feat(checkpoints): forward paywall events to listeners via Takeichi Kanzaki Cabrera (@tkanzakic)
* feat(checkpoints): add hit and resolution listeners via Takeichi Kanzaki Cabrera (@tkanzakic)
### Paywallsv2
#### ✨ New Features
* feat(paywalls): Support footer side-by-side layout via Jacob Rakidzich (@JZDesign)
* feat: let Android flows branch on their entry checkpoint via Facundo Menzella (@facumenzella)
#### 🐞 Bugfixes
* fix(paywalls): use the paywall locale's layout direction in workflow paywalls via Jamie Holwill (@jholwill)
### Customer Center
#### 🐞 Bugfixes
* CC-668 | Raise ticket description limit and cap email length via Rosie Watson (@RosieWatson)

### 🔄 Other Changes
* ci: attach sdk-android to the load shedder integration tests via Álvaro Brey (@AlvaroBrey)
* ci: run update-error-codes from the SDK folder via Álvaro Brey (@AlvaroBrey)
* chore(checkpoints): keep the delivery store out of CEC builds via Cesar de la Vega (@vegaro)
* chore: read each error's log category from the generated error codes via Álvaro Brey (@AlvaroBrey)
* test(paywalls): prove Android ignores stack glass_effect via Tomás Ruiz-López (@truizlop)
* ci: load deploy keys for other repositories when running in the monorepo via Álvaro Brey (@AlvaroBrey)
* Fix flaky IAM failed token refresh test via Toni Rico (@tonidero)
* Update MockK to 1.14.12 to fix flaky Duration matchers via Toni Rico (@tonidero)
* Run offline entitlements integration test assertions on the test thread via Toni Rico (@tonidero)
* refactor(checkpoints): accept an explicit checkpoint type via Takeichi Kanzaki Cabrera (@tkanzakic)
* Update baseline profiles via RevenueCat Git Bot (@RCGitBot)
* test(paywalls): add a PaywallFixtures app that renders a paywall from a request file via Leti Esperón (@letiesperon)
* ci: open hotfixes from the SDK folder via Álvaro Brey (@AlvaroBrey)
* other: add an ad checkpoint sample to SampleCat via Peter Porfy (@peterporfy)
* feat(checkpoints): forward flow events to listeners via Takeichi Kanzaki Cabrera (@tkanzakic)
* feat(checkpoints): report completion and errors via Takeichi Kanzaki Cabrera (@tkanzakic)
* refactor(checkpoints): propagate invocation trace IDs via Takeichi Kanzaki Cabrera (@tkanzakic)
* ci: run the release bump from the SDK folder via Antonio Pallares (@ajpallares)
* [AUTOMATIC] test: sync audience fixtures from Khepri main via revenuecat-ci-cd-bot-pr-writer[bot] (@revenuecat-ci-cd-bot-pr-writer[bot])
* [AUTOMATIC] predicate_conformance_v1.json update via revenuecat-ci-cd-bot-pr-writer[bot] (@revenuecat-ci-cd-bot-pr-writer[bot])
* ci: use latest Play version code + 1 for tester apps via Toni Rico (@tonidero)
* ci: skip the folder mirror when CI runs from the monorepo via Antonio Pallares (@ajpallares)
* ci: read the repo name from origin and tag releases with the SDK folder via Antonio Pallares (@ajpallares)
* Narrow the org.json consumer keep rule via Toni Rico (@tonidero)
