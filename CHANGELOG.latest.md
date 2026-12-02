## RevenueCat SDK
### 🐞 Bugfixes
* [EXTERNAL] fix(blockstore): add timeout and cancellation handling to Block Store calls (#4645) via @sahuadarsh0 via Toni Rico (@tonidero)
* Fix Android event queue stalls behind malformed batches via Pol Miro (@polmiro)
* Reduce the memory needed to handle large offerings responses via Toni Rico (@tonidero)
* Preserve subscription store IDs and group audience tests by profile via Facundo Menzella (@facumenzella)
### 📦 Dependency Updates
* [RENOVATE] Update dependency revenuecat to v6 via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update dependency revenuecat to v4.17.1 via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update dependency revenuecat to v4.17.0 via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update dependency revenuecat to v4.16.0 via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update dependency revenuecat to v4.15.0 via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### ✨ New Features
* feat(paywalls): add PaywallListener.onFlowEvent for flow steps and paywall impressions via Álvaro Brey (@AlvaroBrey)
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): let the paywall scroll when a custom component can't use the drag via Andy Boedo (@aboedo)
* fix(paywalls): images and videos sized 0 no longer crash the paywall via Álvaro Brey (@AlvaroBrey)
* fix(paywalls): include Flow names in Android paywall callbacks via Takeichi Kanzaki Cabrera (@tkanzakic)
* fix(paywalls): use the price locale for countdown digits via Cesar de la Vega (@vegaro)
* fix(paywalls): use the price locale for countdown digits via Toni Rico (@vegaro)
* fix(paywalls): track Android Flow impressions per visit via Takeichi Kanzaki Cabrera (@tkanzakic)
* fix(paywalls): respect empty stacks before hero media via Cesar de la Vega (@vegaro)
### Customer Center
#### 🐞 Bugfixes
* [EXTERNAL] fix(customercenter): format dates using locale medium style (#4647) via @sahuadarsh0 via Rick (@rickvdl)

### 🔄 Other Changes
* docs: fix article usage in KDoc comments via Will Taylor (@fire-at-will)
* ci: install precompiled Linux gems in CI via Álvaro Brey (@AlvaroBrey)
* Use CircleCI contexts for publishing secrets via Toni Rico (@tonidero)
* ci: run the release train for the release-train-android schedule via Antonio Pallares (@ajpallares)
* Sign tester app PR builds with a throwaway keystore via Toni Rico (@tonidero)
* Update baseline profiles via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC] test: sync audience fixtures from Khepri main via revenuecat-ci-cd-bot-pr-writer[bot] (@revenuecat-ci-cd-bot-pr-writer[bot])
* feat(rules): evaluate rc.eventCount predicates via Cesar de la Vega (@vegaro)
* feat(checkpoints): store rule deliveries in SQLite via Cesar de la Vega (@vegaro)
* [AUTOMATIC] test: sync audience fixtures from Khepri main via revenuecat-ci-cd-bot-pr-writer[bot] (@revenuecat-ci-cd-bot-pr-writer[bot])
* chore: remove Gradle wrapper version cap from Renovate config via Toni Rico (@tonidero)
* chore: support audience test profiles without customer info via Facundo Menzella (@facumenzella)
* ci: mirror main and release tags with the mirror-to-folder job via Álvaro Brey (@AlvaroBrey)
* docs(paywalls): add an Android Flow event callback example via Takeichi Kanzaki Cabrera (@tkanzakic)
* Add all-tasks-succeeded job to CircleCI via Toni Rico (@tonidero)
* fix: share Google Play product lookups across overlapping offerings requests via Facundo Menzella (@facumenzella)
* [AUTOMATIC] test: sync audience fixtures from Khepri main via revenuecat-ci-cd-bot-pr-writer[bot] (@revenuecat-ci-cd-bot-pr-writer[bot])
