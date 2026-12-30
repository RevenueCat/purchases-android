## 11.12.1
## RevenueCatUI SDK
### 🐞 Bugfixes
* fix(android): show the default paywall when a workflow can't load ([`3af9453`](https://github.com/RevenueCat/purchases-android/commit/3af94532c888351768d9425767891e976dc199c9)) via Tomás Ruiz-López (@truizlop) ([RevenueCat/purchases#739](https://github.com/RevenueCat/purchases/pull/739))
* fix(paywalls): show the checkpoint pending payment message on regular paywalls ([`b776ea5`](https://github.com/RevenueCat/purchases-android/commit/b776ea5d763607eecb2dacdd77b7aba4b6c32cca)) via Vinh P. Dinh (@vpdn) ([RevenueCat/purchases#763](https://github.com/RevenueCat/purchases/pull/763))

### 🔄 Other Changes
* \[AUTOMATIC\]\[Paywalls V2\] Updates paywall-preview-resources submodule ([`e051cc5`](https://github.com/RevenueCat/purchases-android/commit/e051cc551728b65ba064bad5c2cbd4d3d17ff748)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#650](https://github.com/RevenueCat/purchases/pull/650))
* \[AUTOMATIC\] test(android): sync audience fixtures from Khepri main ([`2ed999b`](https://github.com/RevenueCat/purchases-android/commit/2ed999b7285f3679b43495be11194b1e70a8d359)) via revenuecat-ci-cd-bot-pr-writer\[bot\] (@revenuecat-ci-cd-bot-pr-writer\[bot\]) ([RevenueCat/purchases#276](https://github.com/RevenueCat/purchases/pull/276))
* chore(ios,android): share Khepri fixture ownership with Workflows ([`0c316f0`](https://github.com/RevenueCat/purchases-android/commit/0c316f0e73ebeb48bbc3d1bb3c89287c8bb6decd)) via Facundo Menzella (@facumenzella) ([RevenueCat/purchases#755](https://github.com/RevenueCat/purchases/pull/755))

## 11.12.0
## RevenueCatUI SDK
### ✨ New Features
* feat(paywalls): send interactions on every flow step on Android ([`ab61a43`](https://github.com/RevenueCat/purchases-android/commit/ab61a43852cb44e650207ac521e23975e9d39d13)) via Tomás Ruiz-López (@truizlop) ([RevenueCat/purchases#716](https://github.com/RevenueCat/purchases/pull/716))

### 🔄 Other Changes
* ci(android,js): skip Sentry checks on release branches ([`a2e951a`](https://github.com/RevenueCat/purchases-android/commit/a2e951a8f9acbe796e6ff3fc4bc2d5453eee0b25)) via Rick (@rickvdl) ([RevenueCat/purchases#713](https://github.com/RevenueCat/purchases/pull/713))

## 11.11.2
## RevenueCat SDK
### 📦 Dependency Updates
* ci: Update dependency revenuecat to v9.0.1 ([`c8f32b2`](https://github.com/RevenueCat/purchases-android/commit/c8f32b2cc158cf5f80d86352517a866248767c39)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#711](https://github.com/RevenueCat/purchases/pull/711))
* \[RENOVATE\] Update cimg/android Docker tag to v2026.12.1 (android) ([`3cc81d7`](https://github.com/RevenueCat/purchases-android/commit/3cc81d7a5b274eee02047485a07c6eba2a92f40d)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#707](https://github.com/RevenueCat/purchases/pull/707))

## RevenueCatUI SDK
### 🐞 Bugfixes
* fix(android): report the default paywall's revision in paywall events ([`0c6ab7d`](https://github.com/RevenueCat/purchases-android/commit/0c6ab7d6631a7639e94d1ae00a6bcf7aba5ba9df)) via Álvaro Marco (@amarco90) ([RevenueCat/purchases#729](https://github.com/RevenueCat/purchases/pull/729))
* fix(checkpoints): align identifier validation across iOS and Android ([`fdc9414`](https://github.com/RevenueCat/purchases-android/commit/fdc9414d6b51db77525991dfd4fece55a0bbf514)) via Cesar de la Vega (@vegaro) ([RevenueCat/purchases#453](https://github.com/RevenueCat/purchases/pull/453))

## 11.11.1
## RevenueCat SDK
### 🐞 Bugfixes
* fix(android): skip stale paywall preloads after a config refresh ([`f6c53c5`](https://github.com/RevenueCat/purchases-android/commit/f6c53c5d6ae37cf76942d49e779880734fe7f0e6)) via Monika Mateska (@MonikaMateska) ([RevenueCat/purchases#586](https://github.com/RevenueCat/purchases/pull/586))
* fix(android): refresh missing workflows without delaying offerings ([`cf57581`](https://github.com/RevenueCat/purchases-android/commit/cf57581b3b5ef21320a72a8833090e26b792979a)) via Monika Mateska (@MonikaMateska) ([RevenueCat/purchases#585](https://github.com/RevenueCat/purchases/pull/585))
* fix(android): wait for an in-flight config refresh when presenting a missing paywall ([`5de51e9`](https://github.com/RevenueCat/purchases-android/commit/5de51e9e3ca31f1f25be44ab5808ed0b15a1d4ff)) via Monika Mateska (@MonikaMateska) ([RevenueCat/purchases#584](https://github.com/RevenueCat/purchases/pull/584))

### 🔄 Other Changes
* ci: update the sdks-common-config orb to 9.0.0 ([`6f34fa0`](https://github.com/RevenueCat/purchases-android/commit/6f34fa0e0e726f20dcefa6fde6d891f1906e2a38)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#613](https://github.com/RevenueCat/purchases/pull/613))

## 11.11.0
## RevenueCat SDK
### 🐞 Bugfixes
* fix(android): clarify the Purchases configuration error before first unlock ([`cf4465b`](https://github.com/RevenueCat/purchases-android/commit/cf4465b1042d9af8f03ac1dbc7d29cbbfb8e89dc)) via Cesar de la Vega (@vegaro) ([RevenueCat/purchases#555](https://github.com/RevenueCat/purchases/pull/555))
* fix: warn when setAttributes receives keys with reserved prefix ([`4b33ec6`](https://github.com/RevenueCat/purchases-android/commit/4b33ec68cab5d6750543e4f9267b0acd4a303d2b)) via Rick (@rickvdl) ([RevenueCat/purchases#428](https://github.com/RevenueCat/purchases/pull/428))
* fix(android): update Play Billing to 9.2.1 to prevent the ProxyBillingActivity crash ([`11858f9`](https://github.com/RevenueCat/purchases-android/commit/11858f9f29889028c5aae8b0eee083997c593d3a)) via Josh Holtz (@joshdholtz) ([RevenueCat/purchases#293](https://github.com/RevenueCat/purchases/pull/293))
### 📦 Dependency Updates
* ci: Update dependency fastlane-plugin-revenuecat_internal to v0.11.1 ([`1c3da41`](https://github.com/RevenueCat/purchases-android/commit/1c3da411c21918ce4d43c7e17dd84d4282292ac7)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#612](https://github.com/RevenueCat/purchases/pull/612))
* \[RENOVATE\] Update dependency revenuecat to v8.1.0 ([`d0b01d4`](https://github.com/RevenueCat/purchases-android/commit/d0b01d4fc26591f8fe28296c87f4a2c7a136fe44)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#490](https://github.com/RevenueCat/purchases/pull/490))
* \[RENOVATE\] Update dependency fastlane-plugin-revenuecat_internal to v0.11.0 ([`1dd355e`](https://github.com/RevenueCat/purchases-android/commit/1dd355e8941a4d8ab1394e6c10a7e591b4011f77)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#479](https://github.com/RevenueCat/purchases/pull/479))
* \[RENOVATE\] Update dependency fastlane-plugin-sentry to v2.9.0 (android) ([`48efbbe`](https://github.com/RevenueCat/purchases-android/commit/48efbbe75bc3a535f5b3abbc1471f35e8b3e0060)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#460](https://github.com/RevenueCat/purchases/pull/460))
* \[RENOVATE\] Update dependency revenuecat to v7 ([`e4b7c2c`](https://github.com/RevenueCat/purchases-android/commit/e4b7c2c61668e4cf1bcc7a06d08acaf8d05cebd6)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#353](https://github.com/RevenueCat/purchases/pull/353))
* \[RENOVATE\] Update dependency revenuecat to v6.8.0 ([`b36a4e8`](https://github.com/RevenueCat/purchases-android/commit/b36a4e8c80666d3fd5f1a9cff162435128aea8d6)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#319](https://github.com/RevenueCat/purchases/pull/319))
* \[RENOVATE\] Update dependency fastlane-plugin-revenuecat_internal to v0.9.1 ([`b8db303`](https://github.com/RevenueCat/purchases-android/commit/b8db3037b3e487b550dba21f6be4971a5b8efaa9)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#290](https://github.com/RevenueCat/purchases/pull/290))

## RevenueCatUI SDK
### ✨ New Features
* feat(android): carry the exit-offer handoff into a separate PaywallView ([`f19e3e7`](https://github.com/RevenueCat/purchases-android/commit/f19e3e714ba4799f59f1fddab4059b8e7c347ba9)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#139](https://github.com/RevenueCat/purchases/pull/139))
* feat(android): add paywall close checkpoint and rule precedence ([`3d3aa7a`](https://github.com/RevenueCat/purchases-android/commit/3d3aa7ae21933002c91dc95dd7f47c0649d73821)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#402](https://github.com/RevenueCat/purchases/pull/402))
* feat(checkpoints): add flow closed standard checkpoint ([`870f931`](https://github.com/RevenueCat/purchases-android/commit/870f9318814fc5378f0550d63efe653111b548a1)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#138](https://github.com/RevenueCat/purchases/pull/138))
* feat(checkpoints): add native checkout cancellation checkpoint ([`fde62ac`](https://github.com/RevenueCat/purchases-android/commit/fde62ac6f9c1ae41074783f4f77dbfb8478541db)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#136](https://github.com/RevenueCat/purchases/pull/136))
* feat(checkpoints): add app session started standard checkpoint ([`1381225`](https://github.com/RevenueCat/purchases-android/commit/1381225b638e140fdd05e6bd3a4d4c4d57d05db7)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#135](https://github.com/RevenueCat/purchases/pull/135))
* feat(checkpoints): add app foregrounded standard checkpoint ([`8e02c63`](https://github.com/RevenueCat/purchases-android/commit/8e02c6307d3d8c8c6248a1a9209920fe3530ee27)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#134](https://github.com/RevenueCat/purchases/pull/134))
### 🐞 Bugfixes
* fix(android): timestamp standard checkpoint hits at trigger time ([`dc78337`](https://github.com/RevenueCat/purchases-android/commit/dc78337668bca77b69299aab1bde2fa341a48d16)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#485](https://github.com/RevenueCat/purchases/pull/485))
* fix(android): let the original dismissal own exit-offer close hits ([`bf7f46c`](https://github.com/RevenueCat/purchases-android/commit/bf7f46c3f4bfbdc98514fac4cd62b2fe82680af1)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#484](https://github.com/RevenueCat/purchases/pull/484))
* fix(android): preserve close hits through SDK-owned exit offers ([`b37e42f`](https://github.com/RevenueCat/purchases-android/commit/b37e42f096105073b1e6caf010cedc179014e7bd)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#404](https://github.com/RevenueCat/purchases/pull/404))
* fix(android): handle host-confirmed paywall dismissal ([`4ef3d22`](https://github.com/RevenueCat/purchases-android/commit/4ef3d22eb1702b6f971ddf5cd9a42a2c8653a1e9)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#403](https://github.com/RevenueCat/purchases/pull/403))

### 🔄 Other Changes
* feat(android-otp-offers): show one-time purchase options in the purchase tester ([`f86eb48`](https://github.com/RevenueCat/purchases-android/commit/f86eb4813be7dfe6a2f5b677183e1b7c27374198)) via Elliot Murray (@elliotmurray) ([RevenueCat/purchases#443](https://github.com/RevenueCat/purchases/pull/443))
* feat(android-otp-offers): expose one-time purchase options on StoreProduct ([`cd0bc1b`](https://github.com/RevenueCat/purchases-android/commit/cd0bc1bf688a07021a7b31e4f947ffd51d05c20c)) via Elliot Murray (@elliotmurray) ([RevenueCat/purchases#442](https://github.com/RevenueCat/purchases/pull/442))
* feat(android-otp-offers): build one-time purchase options from ProductDetails ([`532406d`](https://github.com/RevenueCat/purchases-android/commit/532406da61f84978b2661d62ee10b18dee418dcf)) via Elliot Murray (@elliotmurray) ([RevenueCat/purchases#440](https://github.com/RevenueCat/purchases/pull/440))
* feat(android-otp-offers): add one-time purchase option models ([`96bd4c5`](https://github.com/RevenueCat/purchases-android/commit/96bd4c583af74fca9034bffdfae1992a9f304b20)) via Elliot Murray (@elliotmurray) ([RevenueCat/purchases#439](https://github.com/RevenueCat/purchases/pull/439))
* fix(ci): use each Sentry upload job’s last successful commit as its baseline ([`d3821bc`](https://github.com/RevenueCat/purchases-android/commit/d3821bc0eddca835dd92f7bea77794295ce31de3)) via Rick (@rickvdl) ([RevenueCat/purchases#445](https://github.com/RevenueCat/purchases/pull/445))
* feat: separate logIn, linkIdentity and logOut identity transitions ([`753cee5`](https://github.com/RevenueCat/purchases-android/commit/753cee5eb2b5ab4cb186b067a0d4941a4413e329)) via Dave DeLong (@davedelong) ([RevenueCat/purchases#202](https://github.com/RevenueCat/purchases/pull/202))
* feat(android): bind IAM tokens to a per-install DPoP key ([`aacd368`](https://github.com/RevenueCat/purchases-android/commit/aacd368dada4199191b64a3fd4dfb9e62c6758b8)) via Dave DeLong (@davedelong) ([RevenueCat/purchases#204](https://github.com/RevenueCat/purchases/pull/204))
* refactor(iam): save each user's tokens as a single item ([`6652d05`](https://github.com/RevenueCat/purchases-android/commit/6652d058194bda42bfe9e4567f86f2297604ecee)) via Dave DeLong (@davedelong) ([RevenueCat/purchases#203](https://github.com/RevenueCat/purchases/pull/203))
* ci(android): restore Codecov reports in the monorepo ([`f907d4d`](https://github.com/RevenueCat/purchases-android/commit/f907d4d06e3fcea30f582045da1826aec6711f2b)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#568](https://github.com/RevenueCat/purchases/pull/568))
* feat: expose the SDK flavor version to the local rules engine ([`fd868de`](https://github.com/RevenueCat/purchases-android/commit/fd868de406ed9e4f007f63af7a09afaf6d9b1d75)) via Toni Rico (@tonidero) ([RevenueCat/purchases#429](https://github.com/RevenueCat/purchases/pull/429))
* \[AUTOMATIC\]\[Paywalls V2\] Updates paywall-preview-resources submodule ([`4d5def1`](https://github.com/RevenueCat/purchases-android/commit/4d5def1198e3233e723b5827e72ba1e2417126da)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#554](https://github.com/RevenueCat/purchases/pull/554))
* \[AUTOMATIC\]\[Paywalls V2\] Updates paywall-preview-resources submodule ([`df97b77`](https://github.com/RevenueCat/purchases-android/commit/df97b77390c2c3554750ea84b9ffafd9d9d2c48d)) via RevenueCat Git Bot (@RCGitBot) ([RevenueCat/purchases#344](https://github.com/RevenueCat/purchases/pull/344))
* chore(native): let hybrids send additional headers through PlatformInfo ([`c76669b`](https://github.com/RevenueCat/purchases-android/commit/c76669b463f00baac90e54e6f2d557375b59c265)) via Antonio Pallares (@ajpallares) ([RevenueCat/purchases#528](https://github.com/RevenueCat/purchases/pull/528))
* refactor(paywalls): retain dismissals through exit offer handoffs ([`368fb23`](https://github.com/RevenueCat/purchases-android/commit/368fb23348a21ba411b136e6a0d6562d5f3e5664)) via Takeichi Kanzaki Cabrera (@tkanzakic) ([RevenueCat/purchases#137](https://github.com/RevenueCat/purchases/pull/137))
* ci: publish configured iOS and Android paywall profiles to rendering validation ([`c524c91`](https://github.com/RevenueCat/purchases-android/commit/c524c91d6240768b31482d3ef99fb623a80710e6)) via Jacob Rakidzich (@JZDesign) ([RevenueCat/purchases#381](https://github.com/RevenueCat/purchases/pull/381))
* test: record paywall device profiles on iOS and Android ([`3228501`](https://github.com/RevenueCat/purchases-android/commit/322850100e45cd94fd8d2fac5c3397d8b13ad17f)) via Jacob Rakidzich (@JZDesign) ([RevenueCat/purchases#195](https://github.com/RevenueCat/purchases/pull/195))
* feat(native): add authentication configuration API ([`cf2a6bb`](https://github.com/RevenueCat/purchases-android/commit/cf2a6bb04a96be456b827066a999d83ff81b1672)) via Dave DeLong (@davedelong) ([RevenueCat/purchases#193](https://github.com/RevenueCat/purchases/pull/193))
* ci: comment the release on the PRs it includes ([`5771633`](https://github.com/RevenueCat/purchases-android/commit/5771633fc76bdcdf437f52e2e26089dc2d95db59)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#436](https://github.com/RevenueCat/purchases/pull/436))
* chore(android): bootstrap the Android SDK with mise ([`6ea6532`](https://github.com/RevenueCat/purchases-android/commit/6ea653256509ab36733e2a5850e0823fbba5619f)) via JayShortway (@JayShortway) ([RevenueCat/purchases#438](https://github.com/RevenueCat/purchases/pull/438))
* test(paywalls): share screenshot coverage checks and enforce them on Android (PWENG-1233) ([`c5e10a6`](https://github.com/RevenueCat/purchases-android/commit/c5e10a68805925f1c91a75be904bcc4061fb3082)) via Jacob Rakidzich (@JZDesign) ([RevenueCat/purchases#179](https://github.com/RevenueCat/purchases/pull/179))
* ci(android): clear SSH keys before cloning paywall-rendering-validation ([`202810c`](https://github.com/RevenueCat/purchases-android/commit/202810c8cf548485686d18a010c304f0026dee30)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#494](https://github.com/RevenueCat/purchases/pull/494))
* test: add Maestro E2E tests for Test Store intro offers ([`4c6a8bd`](https://github.com/RevenueCat/purchases-android/commit/4c6a8bdac684c1fc20170902943969cf6e2a97d5)) via Ricardo Pallas (@RPallas92) ([RevenueCat/purchases#433](https://github.com/RevenueCat/purchases/pull/433))
* docs: document vc balance constaints in docstrings ([`e941e7d`](https://github.com/RevenueCat/purchases-android/commit/e941e7db48e7b708f3aaf66cc8c92f1b0d267389)) via Will Taylor (@fire-at-will) ([RevenueCat/purchases#432](https://github.com/RevenueCat/purchases/pull/432))
* test(offline-entitlements): cover cached PEM after SDK restart ([`287f17a`](https://github.com/RevenueCat/purchases-android/commit/287f17af9fc3dcb3e4be0b9990ca91ef06731817)) via Rick (@rickvdl) ([RevenueCat/purchases#241](https://github.com/RevenueCat/purchases/pull/241))
* refactor(offline-entitlements): remove legacy PEM endpoint ([`340fa41`](https://github.com/RevenueCat/purchases-android/commit/340fa41d76c5c5df849c39e20c75f650758dbf39)) via Rick (@rickvdl) ([RevenueCat/purchases#239](https://github.com/RevenueCat/purchases/pull/239))
* Fetch offline entitlement mappings through Remote Config ([`1f9ef3b`](https://github.com/RevenueCat/purchases-android/commit/1f9ef3b310dea3d028a028f36e429c54f3ad2c3b)) via Rick (@rickvdl) ([RevenueCat/purchases#238](https://github.com/RevenueCat/purchases/pull/238))
* ci: bump the CircleCI orb to 8.0.0 ([`c2934fb`](https://github.com/RevenueCat/purchases-android/commit/c2934fb0cedda92359909d3c8abac84e80ab5b86)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#422](https://github.com/RevenueCat/purchases/pull/422))
* ci: remove the internal repo mirror workflows ([`3398e8d`](https://github.com/RevenueCat/purchases-android/commit/3398e8daa470a1857c20e8b2305892f0d61d0855)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#415](https://github.com/RevenueCat/purchases/pull/415))
* ci: read the shared Danger rules from this repository ([`201eae0`](https://github.com/RevenueCat/purchases-android/commit/201eae08ef977dd0527084edbcae3756cfe49965)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#389](https://github.com/RevenueCat/purchases/pull/389))
* Update Dependency Guard baselines on Renovate branches ([`55bb83d`](https://github.com/RevenueCat/purchases-android/commit/55bb83d28b467e7665647e9b87883e605923b3bf)) via Toni Rico (@tonidero) ([RevenueCat/purchases#132](https://github.com/RevenueCat/purchases/pull/132))
* Guard shipped dependencies with dependency-guard ([`e2867f1`](https://github.com/RevenueCat/purchases-android/commit/e2867f19358ca1968fd16e1bfae26966fa8b8a5a)) via Toni Rico (@tonidero) ([RevenueCat/purchases#131](https://github.com/RevenueCat/purchases/pull/131))
* chore: add gem checksums to every SDK Gemfile.lock ([`2f27d8c`](https://github.com/RevenueCat/purchases-android/commit/2f27d8c13263d63b99af3b09483e0c7832350eb7)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#355](https://github.com/RevenueCat/purchases/pull/355))
* ci: bump the external PR notifications workflow ([`5b847db`](https://github.com/RevenueCat/purchases-android/commit/5b847dba9f2413841183b5812337b22bfe271d0d)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#341](https://github.com/RevenueCat/purchases/pull/341))
* ci: use each SDK’s last change for Sentry snapshot and size comparisons ([`3c2851f`](https://github.com/RevenueCat/purchases-android/commit/3c2851ffba95eb40634acaef84dc47a2a2d7f83d)) via Josh Holtz (@joshdholtz) ([RevenueCat/purchases#312](https://github.com/RevenueCat/purchases/pull/312))
* chore(ci): upgrade Ruby to 3.4.13 ([`2e79b8f`](https://github.com/RevenueCat/purchases-android/commit/2e79b8f8e9d84769ae38cdc3e799d190e46556d4)) via Rick (@rickvdl) ([RevenueCat/purchases#257](https://github.com/RevenueCat/purchases/pull/257))
* ci(android): upload docs from the android folder ([`a921a19`](https://github.com/RevenueCat/purchases-android/commit/a921a19b2e0b2eefc1065ccf8cda4fb97ce2e160)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#299](https://github.com/RevenueCat/purchases/pull/299))
* ci: publish Maven snapshots and releases with separate contexts ([`21180a3`](https://github.com/RevenueCat/purchases-android/commit/21180a33ab7b29794176bc0d0b6bdee859a759d1)) via Álvaro Brey (@AlvaroBrey) ([RevenueCat/purchases#255](https://github.com/RevenueCat/purchases/pull/255))

## 11.10.1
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

## 11.10.0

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

## 11.9.0
## RevenueCat SDK
### ✨ New Features
* feat(checkpoints): isolate delivery history by identity via Cesar de la Vega (@vegaro)
* feat(checkpoints): count deliveries by session and lifetime via Cesar de la Vega (@vegaro)
* feat(checkpoints): match rules against event predicates via Cesar de la Vega (@vegaro)
### 🐞 Bugfixes
* fix(checkpoints): enforce scheduled rule windows on Android via Takeichi Kanzaki Cabrera (@tkanzakic)
* fix(ads): send Android environment flags in AdMob SSV via Pol Miro (@polmiro)

## RevenueCatUI SDK
### ✨ New Features
* feat(checkpoints): count frequency caps on the presentation analytics counts via Cesar de la Vega (@vegaro)
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): keep workflow step when custom variables change via Álvaro Marco (@amarco90)
* fix(paywalls): avoid Purchases.sharedInstance access in VideoComponentView preview mode via Jacob Rakidzich (@JZDesign)

### 🔄 Other Changes
* Add diagnostics for consuming OTPs via Elliot Murray (@elliotmurray)
* refactor(checkpoints): key delivery history by App User ID and keep it out of CEC via Cesar de la Vega (@vegaro)

## 11.8.0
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

## 11.7.0
## RevenueCat SDK
### 📦 Dependency Updates
* [RENOVATE] Update dependency fastlane-plugin-revenuecat_internal to v0.4.0 via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix(paywalls): locale overrode store currency symbol via Jacob Rakidzich (@JZDesign)
### Checkpoints
#### ✨ New Features
* feat(checkpoints): ad step support in the core SDK via Peter Porfy (@peterporfy)
### Paywallsv2
#### ✨ New Features
* feat(paywalls): fall back across CDNs for paywall videos via Josh Holtz (@joshdholtz)
* feat(paywalls): fall back across configured CDNs for paywall assets via Josh Holtz (@joshdholtz)

## 11.6.0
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

## 11.5.0
## RevenueCat SDK
### ✨ New Features
* feat: Add Roku and PayPal store via Facundo Menzella (@facumenzella)
* feat(events): include app session ID in paywall and workflow events via Takeichi Kanzaki Cabrera (@tkanzakic)
* feat(ads): local promo entitlement expiration via Peter Porfy (@peterporfy)
* feat: add device identifier collection mode option via Álvaro Brey (@AlvaroBrey)
### 🐞 Bugfixes
* [EXTERNAL] Paywalls V2: don't inherit letter spacing from the MaterialTheme (#4499) via @unadamlar via Álvaro Brey (@AlvaroBrey)
* fix: enable automatic Play Billing service reconnection via Cesar de la Vega (@vegaro)
* fix(checkpoints): Treat checkpoint identifiers as case-insensitive via Toni Rico (@tonidero)
* fix(events): prevent event storage failures from crashing apps via Cesar de la Vega (@vegaro)
### 📦 Dependency Updates
* [RENOVATE] Update dependency fastlane to v2.242.0 via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update dependency revenuecat to v4.13.1 via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update circleci-orb via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): keep low-res images visible when full-size images fail via Cesar de la Vega (@vegaro)
* fix(paywalls): preserve purchase attribution when the view model changes via Cesar de la Vega (@vegaro)
* fix(paywalls): use the selected tab’s sheet for package prices via Cesar de la Vega (@vegaro)
* fix(paywalls): show localized images instead of the default-locale image via Sufi Gaffar (@sufigaffar)
* fix(paywalls): format period counts with the paywall currency locale via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Bump Gradle to 9.6.1 and AGP to 9.5.2, cap Gradle below 9.7 via Toni Rico (@tonidero)
* Allow passing a version to the CircleCI bump action via Toni Rico (@tonidero)
* test(events): reduce memory used by file helper spy via Takeichi Kanzaki Cabrera (@tkanzakic)
* docs: rewrite the README via Aloysius Paredes (@aloysius-rc)
* test: fail billing tests on unverified diagnostics calls via Álvaro Brey (@AlvaroBrey)
* ci: Bump Liberica JDK to 21.0.13.1 and 17.0.21.1 via Álvaro Brey (@AlvaroBrey)
* ci: move Ruby gem updates to Renovate via Álvaro Brey (@AlvaroBrey)
* chore(deps): bump fastlane-plugin-revenuecat_internal to v0.3.1 via Antonio Pallares (@ajpallares)
* test: use the audience fixture clock for subscription expiry via Facundo Menzella (@facumenzella)

## 11.4.3
## RevenueCat SDK
### 🐞 Bugfixes
* fix: handle platform MalformedURLException as a network error instead of crashing via Álvaro Brey (@AlvaroBrey)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): use software bitmaps on Oplus Android 16 devices via Cesar de la Vega (@vegaro)
* fix(paywalls): format percent variables with the paywall currency locale via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [AUTOMATIC] test: sync audience fixtures from Khepri main via revenuecat-ci-cd-bot-pr-writer[bot] (@revenuecat-ci-cd-bot-pr-writer[bot])
* docs: add 10.30.4 and 10.30.5 hotfix release notes via Cesar de la Vega (@vegaro)
* ci: update the hotfix command to the released orb, trigger and plugin via Álvaro Brey (@AlvaroBrey)
* chore: bump Ruby to 3.3.14 for the Regexp/String security advisory via Tony Cosentini (@tonycosentini)
* ci: export main and release tags to the public repo with the orb's Copybara job via Antonio Pallares (@ajpallares)
* ci: add the hotfix PR comment command via Álvaro Brey (@AlvaroBrey)
* [AUTOMATIC] test: sync audience fixtures from Khepri main via revenuecat-ci-cd-bot-pr-writer[bot] (@revenuecat-ci-cd-bot-pr-writer[bot])

## 11.4.2
## RevenueCat SDK
### 🐞 Bugfixes
* fix: include paywall offering context in observer mode receipts via Rick (@rickvdl)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): show "---" lines, indented text and HTML blocks as typed instead of hiding them via Leti Esperón (@letiesperon)
* fix(paywalls): size fit-height sticky footers to their content via Cesar de la Vega (@vegaro)
* fix(paywalls): hidden paywall components appearing after a text or style override via Cesar de la Vega (@vegaro)
* fix(paywalls): honor numbering system from `preferredUILocaleOverride` when formatting prices via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* test: verify audiences from Khepri #27578 via revenuecat-ci-cd-bot-pr-writer[bot] (@revenuecat-ci-cd-bot-pr-writer[bot])
* ci: run Maestro on the ATD emulator image via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane-plugin-revenuecat_internal from `a862068` to `2f42e82` via dependabot[bot] (@dependabot[bot])
* test: make three timing-sensitive unit tests deterministic via Álvaro Brey (@AlvaroBrey)
* test: make paywall event deduplication test deterministic via Cesar de la Vega (@vegaro)
* Verify audience conditions against Khepri test cases via Facundo Menzella (@facumenzella)
* test(iam): isolate the purchase callback in the bootstrap test via Cesar de la Vega (@vegaro)
* Recover from a System UI hang before debug Maestro flows via Cesar de la Vega (@vegaro)

## 11.4.1
## RevenueCat SDK
### 🐞 Bugfixes
* fix: avoid OutOfMemoryError when diagnostics entries are tracked faster than they are written via Álvaro Brey (@AlvaroBrey)
* fix: stop retrying billing requests without limit while the service stays disconnected via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* test: stop the billing tests failing at random on Duration matchers via Álvaro Brey (@AlvaroBrey)
* build: drop the stale Kotlin version gate on BOM publishing via Álvaro Brey (@AlvaroBrey)
* CI: parallel unit test forks, split Paparazzi and Maestro jobs, fix machine-executor caches via Toni Rico (@tonidero)
* Add diagnostics for stuck billing connections via Rick (@rickvdl)
* Fetch the Play storefront as soon as the billing connection is ready via Toni Rico (@tonidero)
* ci: give the scheduled backend tests a CircleCI read token via Álvaro Brey (@AlvaroBrey)
* ci: name the platform in the backend test Slack report via Álvaro Brey (@AlvaroBrey)
* ci: keep tester version codes above the public project's build numbers via Álvaro Brey (@AlvaroBrey)

## 11.4.0
## RevenueCat SDK
### 📦 Dependency Updates
* [RENOVATE] Update circleci-orb (#4592) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Paywallsv2
#### ✨ New Features
* Enforce hard paywalls in checkpoint workflows (#4451) via Cesar de la Vega (@vegaro)
#### 🐞 Bugfixes
* fix(Paywalls): Ensure paywall resolves sheet only packages (#4596) via Jacob Rakidzich (@JZDesign)

### 🔄 Other Changes
* [AUTOMATIC] predicate_conformance_v1.json update (#4609) via revenuecat-ci-cd-bot-pr-writer[bot] (@revenuecat-ci-cd-bot-pr-writer[bot])
* Fix edge-to-edge flow previews in PaywallsTester (#4622) via Cesar de la Vega (@vegaro)
* ci: stop uploading CircleCI test artifacts (#4634) via Rick (@rickvdl)
* Add 10.30.3 hotfix release to changelog (#4630) via Rick (@rickvdl)
* ci: sign Maven artifacts with the in-memory key (#4595) via Álvaro Brey (@AlvaroBrey)

## 11.3.0
## RevenueCat SDK
### 🐞 Bugfixes
* fix: resolve cached purchase packages without waiting for UI config (#4623) via Cesar de la Vega (@vegaro)
* Fix billing requests hanging while connecting (#4613) via Jacob Rakidzich (@JZDesign)

## RevenueCatUI SDK
### Paywallsv2
#### ✨ New Features
* Add checkpoint workflow gate plumbing (#4453) via Cesar de la Vega (@vegaro)
#### 🐞 Bugfixes
* fix(paywalls): Convert null overrides to an empty list (#4591) via Jacob Rakidzich (@JZDesign)

### 🔄 Other Changes
* ci: pass signing properties and test API keys to Gradle as environment variables (#4625) via Álvaro Brey (@AlvaroBrey)
* ci: pass integration test keys to Gradle as environment variables (#4624) via Álvaro Brey (@AlvaroBrey)
* build(deps): bump danger from 9.6.1 to 9.6.2 (#4618) via dependabot[bot] (@dependabot[bot])
* ci: drop --debug from Emerge snapshot upload logs (#4620) via bisho (@bisho)
* Bump Codecov orb to 6.1.0 (#4621) via Antonio Pallares (@ajpallares)
* build(deps): bump fastlane-plugin-revenuecat_internal from `723f005` to `52a8b95` (#4619) via dependabot[bot] (@dependabot[bot])
* docs: add missing 10.30.1 and 10.30.2 changelog entries (#4605) via Cesar de la Vega (@vegaro)
* Close a checkpoint flow after a restore that grants an entitlement (#4408) via Toni Rico (@tonidero)
* Make checkpoint completion visible in Paywall Tester (#4584) via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane-plugin-revenuecat_internal from `14d1ddf` to `723f005` (#4603) via dependabot[bot] (@dependabot[bot])
* Trigger a purchases-android bump PR in the RevenueCat Android app on every release (#4581) via Monika Mateska (@MonikaMateska)
* build(deps): bump fastlane-plugin-revenuecat_internal from `6f0a9ec` to `14d1ddf` (#4600) via dependabot[bot] (@dependabot[bot])

## 11.2.1
## RevenueCat SDK
### 🐞 Bugfixes
* fix(ads): poll reward verification for the user captured before polling (#4587) via Peter Porfy (@peterporfy)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* PWENG-264: Fix nested paywall tab selection (#4590) via Facundo Menzella (@facumenzella)
* ONC-50 | Only underline markdown links wrapped in <u> (#4594) via Rosie Watson (@RosieWatson)
* Fix package card discounts inside tabs (#4575) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Revert anonymous id migration (#4597) via Dave DeLong (@davedelong)
* Restrict GitHub tokens to the jobs that need them (#4593) via Antonio Pallares (@ajpallares)
* Fix flaky checkpoint purchase failure Maestro test (#4588) via Cesar de la Vega (@vegaro)

## 11.2.0
## RevenueCat SDK
### ✨ New Features
* Remove preview annotations from configured ad rewards (#4572) via Pol Miro (@polmiro)

## RevenueCatUI SDK
### 🐞 Bugfixes
* ONC-46 | Close open paywall sheet after in-app purchase and web checkout auto-dismiss (#4580) via Rosie Watson (@RosieWatson)
* Fix(Paywalls) Package Selection/Resolution (#4541) via Jacob Rakidzich (@JZDesign)

### 🔄 Other Changes
* Allow disabling automatic purchase sync in Paywall Tester (#4585) via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane-plugin-revenuecat_internal from `1e7875c` to `6f0a9ec` (#4583) via dependabot[bot] (@dependabot[bot])
* Track how long a fresh install waits for the Play storefront (#4578) via Álvaro Marco (@amarco90)
* feat(ads): cache customer info from verified reward polls instead of refetching (#4552) via Peter Porfy (@peterporfy)
* WFL-822 | Add Maestro tests for workflow branch routing- #8210 (#4577) via Rosie Watson (@RosieWatson)
* other: delete CheckpointTester (#4573) via Facundo Menzella (@facumenzella)
* other: add a Checkpoints tab to SampleCat (#4568) via Facundo Menzella (@facumenzella)
* other: move SampleCat into examples/SampleCat (#4567) via Facundo Menzella (@facumenzella)
* build(deps): bump fastlane-plugin-revenuecat_internal from `996879c` to `1e7875c` (#4562) via dependabot[bot] (@dependabot[bot])

## 11.1.0
## RevenueCat SDK
### ✨ New Features
* Expose configured ad rewards as a preview API (#4533) via Pol Miro (@polmiro)
### 🐞 Bugfixes
* fix: preserve workflow context in custom paywall impressions (#4560) via Álvaro Marco (@amarco90)
### 📦 Dependency Updates
* [RENOVATE] Update dependency revenuecat to v4.7.1 (#4553) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Paywallsv2
#### ✨ New Features
* Keep each tab's carousel page when switching tabs (#4481) via Vinh P. Dinh (@vpdn)
#### 🐞 Bugfixes
* ONC-34: Fix tab-button discount package context (#4535) via Facundo Menzella (@facumenzella)
* Fix duplicate paywall image requests and cache retry state (#4529) via Josh Holtz (@joshdholtz)
* Deduplicate shared paywall image prefetches (#4544) via Josh Holtz (@joshdholtz)
* fix(paywalls): Fix scrolling for max-bounded nested paywall stacks (#4531) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* feat(paywalls): add internal exit offer handler to PaywallView (#4534) via Cesar de la Vega (@vegaro)
* refactor(paywalls): remove old Compose inset workaround from PaywallDialog (#4563) via Álvaro Brey (@AlvaroBrey)
* build: raise Kotlin language and API version to 2.1 (#4565) via Álvaro Brey (@AlvaroBrey)
* refactor: drop the Billing Client 7 desugaring workaround (#4564) via Álvaro Brey (@AlvaroBrey)
* Update baseline profiles (#4555) via RevenueCat Git Bot (@RCGitBot)
* feat(checkpoints): Add internal error dialog factory for checkpoints (#4537) via Cesar de la Vega (@vegaro)
* Prevent external implementations of ad reward configurations (#4561) via Pol Miro (@polmiro)
* Document public API conventions and review checks (#4478) via Pol Miro (@polmiro)
* Add configured ad reward lookup to both AdMob samples (#4532) via Pol Miro (@polmiro)
* Implement configured ad rewards lookup (#4496) via Pol Miro (@polmiro)
* Define the configured ad rewards API internally (#4492) via Pol Miro (@polmiro)
* build(deps): bump fastlane-plugin-sentry from 2.8.0 to 2.8.1 (#4558) via dependabot[bot] (@dependabot[bot])
* ci: limit the Lock Threads token to `issues: write` (#4557) via Álvaro Brey (@AlvaroBrey)
* ci: lint GitHub Actions workflows with actionlint (#4556) via Álvaro Brey (@AlvaroBrey)
* WFL-800 | Leep the checkpoint trace id when a step can't be served (#4550) via Rosie Watson (@RosieWatson)
* WFL-800 | Send step analytics for all step types in a flow (#4548) via Rosie Watson (@RosieWatson)
* build(deps): bump fastlane from 2.241.1 to 2.241.2 (#4549) via dependabot[bot] (@dependabot[bot])
* Expose subscriber attributes (#4504) via Dave DeLong (@davedelong)
* fix: Explain why a workflow step's offering is not found (#4540) via Cesar de la Vega (@vegaro)

## 11.0.1
## RevenueCat SDK
### 🐞 Bugfixes
* Fail the pending purchase when Play completes another base plan (#4448) via Jaewoong Eum (@skydoves)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix(Paywalls) Share paywall visibility evaluation with package selection (#4519) via Jacob Rakidzich (@JZDesign)
* Fix(Paywalls ) Conditionally apply nested scrollability to prevent crashes (#4510) via Jacob Rakidzich (@JZDesign)
### Paywallsv2
#### 🐞 Bugfixes
* Fix hero safe area when leading stacks are hidden (#4441) via Josh Holtz (@joshdholtz)
* Fix(Paywalls) Reconcile package selection when a window size rule hides the selected package (#4198) via Josh Holtz (@joshdholtz)

### 🔄 Other Changes
* other(maestro): add checkpoint rule resolution flows (#4491) via Facundo Menzella (@facumenzella)

## 11.0.0
## RevenueCat SDK

> [!WARNING]
> Your app, and any library module that depends on the SDK, must now compile against API 35 or later. This requirement comes from `androidx.core` 1.15.0, which Play Billing Library 9 depends on. `minSdk` and `targetSdk` are not affected.

### 💥 Breaking Changes
This release updates the SDK to Google Play Billing Library 9.1.0. The RevenueCat API is unchanged, but the new dependencies raise the build requirements of your app. You can check the full list of Billing Library changes here: https://developer.android.com/google/play/billing/release-notes#9-0-0

We have also updated Kotlin to 2.2.21, Jetpack Compose to BOM 2026.06.01, kotlinx-coroutines to 1.9.0 and kotlinx-serialization to 1.7.3. The minimum Android version stays at Android 6 (API 23).

See the [v11 migration guide](https://github.com/RevenueCat/purchases-android/blob/main/migrations/v11-MIGRATION.md) for details.

* Update to Play Billing Library 9.1.0 (#4118) via @Climbatize (#4192) via Álvaro Brey (@AlvaroBrey)
* Update to AGP 9 (AGP 9.2.1, Gradle 9.4.1, Kotlin 2.2.21) (#3964) via Álvaro Brey (@AlvaroBrey)
### 🐞 Bugfixes
* Fix paywall image localization parsing under kotlinx-serialization 1.7.3 (#4258) via Álvaro Brey (@AlvaroBrey)
### 📦 Dependency Updates
* Update kotlinx-coroutines to 1.9.0 (#4261) via Álvaro Brey (@AlvaroBrey)

## RevenueCatUI SDK
### 💥 Breaking Changes
* Update Compose to BOM 2026.06.01 (#4253) via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* Complete the v11 migration guide (#4439) via Álvaro Brey (@AlvaroBrey)
* Fix 11.0-dev test failures from the kotlinx-serialization and Compose bumps (#4432) via Álvaro Brey (@AlvaroBrey)
* Move sdksizetesting to AGP 9 (#4128) via Álvaro Brey (@AlvaroBrey)
* Drop the AGP 9 built-in Kotlin opt-out (#4120) via Álvaro Brey (@AlvaroBrey)
* Move MagicWeatherCompose and CustomEntitlementComputationSample to AGP 9 (#4115) via Álvaro Brey (@AlvaroBrey)

## 10.30.5
## RevenueCat SDK
### 🐞 Bugfixes
* fix: handle platform MalformedURLException as a network error instead of crashing (#38) via Álvaro Brey (@AlvaroBrey)
* fix: include paywall offering context in observer mode receipts (#29) via Rick (@rickvdl)
* Fetch the Play storefront as soon as the billing connection is ready (#5) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Add diagnostics for stuck billing connections (#11) via Rick (@rickvdl)
* Track how long a fresh install waits for the Play storefront (#4578) via Álvaro Marco (@amarco90)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): hidden paywall components appearing after a text or style override (#41) via Cesar de la Vega (@vegaro)
* fix(paywalls): honor numbering system from `preferredUILocaleOverride` when formatting prices (#17) via Cesar de la Vega (@vegaro)
* fix(paywalls): size fit-height sticky footers to their content (#34) via Cesar de la Vega (@vegaro)
* fix(paywalls): show "---" lines, indented text and HTML blocks as typed instead of hiding them (#55) via Leti Esperón (@letiesperon)
* Fix(Paywalls ) Conditionally apply nested scrollability to prevent crashes (#4510) via Jacob Rakidzich (@JZDesign)
* fix(paywalls): Fix scrolling for max-bounded nested paywall stacks (#4531) via Cesar de la Vega (@vegaro)

## 10.30.4
## RevenueCat SDK
### 🐞 Bugfixes
* fix: stop retrying billing requests without limit while the service stays disconnected (#9) via Álvaro Brey (@AlvaroBrey)
* fix: avoid OutOfMemoryError when diagnostics entries are tracked faster than they are written (#10) via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* ci: keep tester version codes above the public project's build numbers (#6) via Álvaro Brey (@AlvaroBrey)

## 10.30.3
## RevenueCat SDK
### 🐞 Bugfixes
* Fix billing requests hanging while connecting (#4613) via Jacob Rakidzich (@JZDesign)
* fix: resolve cached purchase packages without waiting for UI config (#4623) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* build(deps): bump fastlane-plugin-revenuecat_internal from `723f005` to `52a8b95` (#4619) via dependabot[bot] (@dependabot[bot])
* Bump Codecov orb to 6.1.0 (#4621) via Antonio Pallares (@ajpallares)
* ci: drop --debug from Emerge snapshot upload logs (#4620) via bisho (@bisho)
* build(deps): bump danger from 9.6.1 to 9.6.2 (#4618) via dependabot[bot] (@dependabot[bot])
* ci: pass integration test keys to Gradle as environment variables (#4624) via Álvaro Brey (@AlvaroBrey)

## 10.30.2
### 🔄 Other Changes
* feat(paywalls): add internal exit offer handler to PaywallView (#4534) via Cesar de la Vega (@vegaro)

## 10.30.1
## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* Fix duplicate paywall image requests and reset cache retry state when images change (#4529) via Josh Holtz (@joshdholtz)
* Deduplicate shared paywall image prefetches across offerings and workflows (#4544) via Josh Holtz (@joshdholtz)

## 10.30.0
## RevenueCat SDK
### ✨ New Features
* Parse paywall gating in checkpoint workflows (#4452) via Cesar de la Vega (@vegaro)
### 🐞 Bugfixes
* fix(checkpoints): track started Activities from process start (#4518) via Cesar de la Vega (@vegaro)
* fix: keep the cached offerings response out of SharedPreferences to reduce memory usage (#4455) via Álvaro Brey (@AlvaroBrey)
* Fix dropped Billing callbacks after disconnection (#4511) via Cesar de la Vega (@vegaro)
* [EXTERNAL] Fix requests hanging indefinitely when the server stops responding (#3925) via @aelaguiz (#4513) via Álvaro Brey (@AlvaroBrey)
* [EXTERNAL] Fix non-subscription transactions reporting "null" display name and store transaction ID (#4485) via @RaphaelFakhri (#4500) via Álvaro Brey (@AlvaroBrey)
### 📦 Dependency Updates
* [RENOVATE] Update cimg/android Docker tag to v2026.10.1 (#4514) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): PWENG-305 preserve fixed icon sizes with overflowing margins (#4427) via Azat Valiev (@azvaliev)

### 🔄 Other Changes
* Migrate the cached offerings response out of SharedPreferences instead of dropping it (#4488) via Álvaro Brey (@AlvaroBrey)
* Rename ETagPayloadStore to PayloadFileStore (#4487) via Álvaro Brey (@AlvaroBrey)
* Add Maestro SDK update tests verifying persisted state (#4381) via Antonio Pallares (@ajpallares)
* Let the tester apps simulate API source outages (#4521) via Toni Rico (@tonidero)
* Remove the usesRemoteConfigAPISources dangerous setting and enable API sources for everyone (#4520) via Toni Rico (@tonidero)
* Add API source integration tests with a normal Purchases instance (#4508) via Antonio Pallares (@ajpallares)
* Let ForceServerErrorStrategy fail API source health checks (#4507) via Antonio Pallares (@ajpallares)
* Exclude non-shipping modules from Danger's production lines check (#4522) via Antonio Pallares (@ajpallares)
* Add Internal APIs to spend in-app currencies (#4495) via Dave DeLong (@davedelong)
* other(e2etests): add an app presenter and an attribute to the checkpoint screen (#4490) via Facundo Menzella (@facumenzella)
* Tests only: End-to-end IAM test suite (#4479) via Dave DeLong (@davedelong)

## 10.29.0
## RevenueCat SDK
### 🐞 Bugfixes
* [ONCALL-1803] Skip the Blockstore alias path when the Blockstore client is unavailable (#4459) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### ✨ New Features
* feat: handle OwnershipType.assigned (#4483) via Will Taylor (@fire-at-will)
### 🐞 Bugfixes
* Fix(Paywalls) Don't fallback for inactive localization issues (#4456) via Jacob Rakidzich (@JZDesign)
* Fix(paywalls) Prevent nested stacks from insetting by the safe area (#4457) via Jacob Rakidzich (@JZDesign)
### Paywallsv2
#### ✨ New Features
* feat(paywalls): add discount variables (#4461) via andsolleiro (@andsolleiro)

### 🔄 Other Changes
* other(paywall-tester): list the project's checkpoints in the Checkpoints tab (#4486) via Facundo Menzella (@facumenzella)
* [SDK-4552] Add ForbiddenPublicConstructor detekt rule (#4480) via Toni Rico (@tonidero)
* Expect api.rc-backup.com in the production API sources topic (#4476) via Antonio Pallares (@ajpallares)
* Use a dedicated session id for diagnostics events (#4477) via Toni Rico (@tonidero)
* Cover the checkpoint result's obtained products and lookups with Maestro (#4472) via Toni Rico (@tonidero)
* Report obtained products and add lookups to the checkpoint result (#4470) via Toni Rico (@tonidero)
* Add the customer's information to CheckpointResult (#4466) via Toni Rico (@tonidero)
* IAM Phase 7.2: Sequencing identity mutations (#4445) via Dave DeLong (@davedelong)
* IAM Phase 7.1: Public Authentication APIs (#4444) via Dave DeLong (@davedelong)
* other: attribute checkpoint offering purchases to their hit (#4474) via Facundo Menzella (@facumenzella)
* build(deps): bump fastlane from 2.241.0 to 2.241.1 (#4475) via dependabot[bot] (@dependabot[bot])
* Update baseline profiles (#4473) via RevenueCat Git Bot (@RCGitBot)
* Rename simulated error checkpoint identifier (#4465) via JayShortway (@JayShortway)

## 10.28.1
### 🔄 Other Changes
* WFL-735 - Send checkpoint identifier with purchase receipts (#4449) via Cesar de la Vega (@vegaro)
* docs(remote-config): clarify when diagnostics are enabled (#4458) via Rick (@rickvdl)
* Wrap the checkpoint callback result in a non-null CheckpointResult (#4460) via Toni Rico (@tonidero)
* Add Maestro flows for the checkpoint error dialog before a flow is presented (#4440) via Toni Rico (@tonidero)
* Hand every checkpoint failure to the ErrorPresenter and never pass on failure (#4437) via Toni Rico (@tonidero)
* Simplify the checkpoint ErrorPresenter completion and add CheckpointFailureKind (#4436) via Toni Rico (@tonidero)
* chore: route CODEOWNERS review requests to owning teams (#4412) via Cesar de la Vega (@vegaro)
* Paywall tester: list and open flows by id (#4421) via Facundo Menzella (@facumenzella)
* other(workflows): maestro flow for the experiment variant after a log in (#4396) via Facundo Menzella (@facumenzella)
* build(deps): bump fastlane from 2.240.1 to 2.241.0 (#4447) via dependabot[bot] (@dependabot[bot])

## 10.28.0
## RevenueCat SDK
### ✨ New Features
* Add LevelPlay manual ad tracking sample (#4340) via Pol Miro (@polmiro)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix(paywalls) Transparent progress indicator caused idle redraws (#4442) via Jacob Rakidzich (@JZDesign)
* [EXTERNAL] Fix PaywallView crash when recomposing after detaching inside a pooling container (#4420) via @ceydaakin (#4433) via Cesar de la Vega (@vegaro)
### Paywallsv2
#### ✨ New Features
* Honor explicit `default` stack overflow to disable scrolling (#4210) via Josh Holtz (@joshdholtz)

### 🔄 Other Changes
* IAM P6: Wiring through login/logout methods (#4392) via Dave DeLong (@davedelong)

## 10.27.1
## RevenueCat SDK
### 📦 Dependency Updates
* [RENOVATE] Update dependency gradle to v8.14.6 (#4418) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* Use the screen's offering when a workflow step has none (#4424) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* feat(ads): add new capture methods (#4425) via Peter Porfy (@peterporfy)
* Update baseline profiles (#4426) via RevenueCat Git Bot (@RCGitBot)

## 10.27.0
## RevenueCat SDK
### ✨ New Features
* feat(ads): allow manual rewarded ad earned tracking (#4416) via Pol Miro (@polmiro)
### 🐞 Bugfixes
* Fix IAM retries when switching users (#4393) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Bump CI to Ruby 3.3 (#4417) via Josh Holtz (@joshdholtz)
* Lower unknown checkpoint log level from error to info (#4415) via Toni Rico (@tonidero)
* Require the workflow blob ref on workflow presentation (#4413) via Facundo Menzella (@facumenzella)
* Fix experiments for checkpoint flows (#4406) via Cesar de la Vega (@vegaro)
* other(workflows): route the first step with the workflow's initial trigger (#4388) via Facundo Menzella (@facumenzella)
* Checkpoints: dismissing the sheet closes the flow instead of backing out (#4407) via Toni Rico (@tonidero)

## 10.26.0
## RevenueCat SDK
### ✨ New Features
* feat(paywalls): introduce video localization support for Android (#4389) via Sufi Gaffar (@sufigaffar)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Render the developer-passed Offering instance in workflow paywalls (#4401) via Toni Rico (@tonidero)
### Paywallsv2
#### 🐞 Bugfixes
* PWENG-243 | Render paywall screens without text instead of the fallback paywall (#4370) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Resolve workflow offerings through a single WorkflowOfferings wrapper (#4404) via Toni Rico (@tonidero)
* Add Maestro flow for developer-provided offering filtering packages (#4403) via Toni Rico (@tonidero)
* other: send fallback_original_step_id and always send blob_ref on workflow events (#4351) via Facundo Menzella (@facumenzella)

## 10.25.0
## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix(paywalls) Skip Underlines in Code Blocks (#4391) via Jacob Rakidzich (@JZDesign)
* Bound concurrent workflow asset prewarm loads to 4 (#4395) via Toni Rico (@tonidero)
### Paywallsv2
#### ✨ New Features
* FEAT(Paywalls) Enable min/max size clamps (#4379) via Jacob Rakidzich (@JZDesign)

### 🔄 Other Changes
* Paywall tester: make Checkpoints its own tab with editable custom variables (#4399) via Toni Rico (@tonidero)
* build(deps): bump fastlane-plugin-sentry from 2.6.1 to 2.8.0 (#4398) via dependabot[bot] (@dependabot[bot])
* build(deps): bump fastlane-plugin-revenuecat_internal from `c3e3afe` to `4c49d48` (#4397) via dependabot[bot] (@dependabot[bot])
* other(paywalls): extract prototype skeleton UI (#4387) via Facundo Menzella (@facumenzella)
* Paywall tester: move checkpoint options to an overflow menu and make the screen scroll (#4394) via Toni Rico (@tonidero)
* Use shared Sentry CI metadata action (#4342) via Rick (@rickvdl)
* Upload Android size analysis builds to Sentry (#4333) via Rick (@rickvdl)
* Evaluate rules against the fresher subscriber dimensions copy (#4360) via Toni Rico (@tonidero)
* other(workflows): route a branch trigger action to the step its audiences pick (#4341) via Facundo Menzella (@facumenzella)
* IAM Signature verification (#4390) via Dave DeLong (@davedelong)
* Add a presentation mode to checkpoint flows: full screen or sheet (#4346) via Toni Rico (@tonidero)
* IAM P5.4: Introduce tokens into HTTPClient (#4368) via Dave DeLong (@davedelong)
* IAM P5.3: Add TokenAPI for IAM login and logout (#4367) via Dave DeLong (@davedelong)
* IAM P5.2: Token Operations (#4365) via Dave DeLong (@davedelong)
* IAM P5.1: Improve TokenManager (#4364) via Dave DeLong (@davedelong)
* Add the subscriber_dimensions remote config topic (#4359) via Toni Rico (@tonidero)
* Support paywalls and workflows in Customer Center previews (#4378) via Monika Mateska (@MonikaMateska)
* Render Customer Center previews with iOS parity and live updates (#4376) via Monika Mateska (@MonikaMateska)
* Add isolated Customer Center preview sessions and action routing (#4375) via Monika Mateska (@MonikaMateska)
* build(deps): bump fastlane-plugin-revenuecat_internal from `9f7a03e` to `c3e3afe` (#4384) via dependabot[bot] (@dependabot[bot])
* refactor(customer-center): remove unused PromotionalOffer.androidOfferId (#4339) via Álvaro Brey (@AlvaroBrey)

## 10.24.2
## RevenueCat SDK
### 🐞 Bugfixes
* [EXTERNAL] Fix backend prices losing a micro when converted to amountMicros (#4349) by @AndroidPoet (#4350) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### 🐞 Bugfixes
* fix(paywalls): avoid locking buttons when click scope is cancelled (#4380) via Cesar de la Vega (@vegaro)
* Fix PaywallListener leak when the launching Activity is recreated or finishes (#4373) via Toni Rico (@tonidero)
### Paywallsv2
#### 🐞 Bugfixes
* Reduce recomposition work when selecting a package in Paywalls (#4383) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Update baseline profiles (#4382) via RevenueCat Git Bot (@RCGitBot)
* Adds Checkpoint ErrorPresenter API (#4274) via Toni Rico (@tonidero)
* other(workflows): pin each user to a variant in the experiment maestro flow (#4362) via Facundo Menzella (@facumenzella)

## 10.24.1
## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix paywall content clipping after footer resizes (#4363) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* feat(ads): send ad unit id to backend during reward polling (#4347) via Peter Porfy (@peterporfy)

## 10.24.0
## RevenueCat SDK
### ✨ New Features
* Track rewarded ad prompt shown and accepted events (#4352) via Drago Crnjac (@popcorn)

### 🔄 Other Changes
* Resolve the diagnostics collection decision at configure when remote config is disabled (#4353) via Toni Rico (@tonidero)
* Chore(Paywalls): Support min/max on Fill sizes only (#4280) via Jacob Rakidzich (@JZDesign)
* feat(diagnostics): support collection through SDK settings with explicit developer approval (#4322) via Toni Rico (@tonidero)

## 10.23.4
## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* Fix price formatting when paywall language lacks a storefront locale (#4268) via Josh Holtz (@joshdholtz)

### 🔄 Other Changes
* Add the sdk_settings remote config topic (#4302) via Toni Rico (@tonidero)
* Mark the developer-facing checkpoints API @InviteOnlyCheckpointsAPI (#4338) via Toni Rico (@tonidero)
* [SDK-4500] Add `is_synced` to `customer_info` purchase records (#4304) via Toni Rico (@tonidero)

## 10.23.3
## RevenueCat SDK
### 📦 Dependency Updates
* [RENOVATE] Update dependency com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk to v1.5.0 (#4331) via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update circleci-orb (#4330) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Accept underscore and digit as first character in custom variable keys (#4306) via Toni Rico (@tonidero)
### Paywallsv2
#### 🐞 Bugfixes
* Apply the package selection before tracking it (#4298) via Jaewoong Eum (@skydoves)
* fix: read paywall prices as words with TalkBack (#4327) via Facundo Menzella (@facumenzella)
* fix: announce the selected package to TalkBack (#4296) via Facundo Menzella (@facumenzella)
* fix: open paywall text links through the paywall when using TalkBack (#4326) via Facundo Menzella (@facumenzella)
* fix: keep TalkBack inside the paywall bottom sheet (#4297) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Distinguish legacy and next-gen AdMob capture methods (#4329) via Pol Miro (@polmiro)
* Update baseline profiles (#4332) via RevenueCat Git Bot (@RCGitBot)
* Bump CI images and let Renovate track the circleci/android orb (#4310) via Toni Rico (@tonidero)
* Stop running sdkmanager --update in CI (#4309) via Toni Rico (@tonidero)
* Bump CI JDK to Liberica 21.0.12.1 and retry unit tests once on JVM crash (#4319) via Toni Rico (@tonidero)

## 10.23.2
## RevenueCat SDK
### 🐞 Bugfixes
* Skip obfuscatedAccountId when the device already owns the subscription being purchased (#4308) via Toni Rico (@tonidero)

## 10.23.1
## RevenueCatUI SDK
### 🐞 Bugfixes
* fix(paywalls): don't resume workflow step pre-warm inside the composition snapshot (#4316) via Jamie Holwill (@jholwill)
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): decode localized value based on derived type (#4303) via Sufi Gaffar (@sufigaffar)

### 🔄 Other Changes
* other: only announce backend integration test successes on recovery (#4289) via Facundo Menzella (@facumenzella)

## 10.23.0
## RevenueCat SDK
### ✨ New Features
* feat(admob): add next-gen SDK support (#3958) via Pol Miro (@polmiro)
### 🐞 Bugfixes
* Treat a -1 HTTP status code as a connection error (#4270) via Toni Rico (@tonidero)
* fix: bypass app-installed HTTP response caches for API requests (#4271) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Maestro flows for workflow experiments (#4290) via Facundo Menzella (@facumenzella)
* Add signature verification failure context to diagnostics (#4288) via Toni Rico (@tonidero)
* Add trace_id to the checkpoint hit event (#4291) via Facundo Menzella (@facumenzella)
* test(admob): verify legacy adapter with latest Google Mobile Ads SDK (#4285) via Pol Miro (@polmiro)
* IAM Phase 4: Endpoints (#4273) via Dave DeLong (@davedelong)
* Chore(Paywalls): gate min/max size JSON decoding behind a build flag (#4250) via Jacob Rakidzich (@JZDesign)
* Extract signature verification failure reasons (#4279) via Toni Rico (@tonidero)
* build(deps): bump fastlane from 2.240.0 to 2.240.1 (#4286) via dependabot[bot] (@dependabot[bot])
* build(deps): bump fastlane-plugin-revenuecat_internal from `a65e499` to `9f7a03e` (#4287) via dependabot[bot] (@dependabot[bot])
* Update Google Mobile Ads Next-Gen SDK to 1.4.0 (#4283) via Pol Miro (@polmiro)
* Serve checkpoint_rules and audiences from memory on the checkpoint path (#4275) via Toni Rico (@tonidero)
* Auto-approve the next-version SNAPSHOT PR (#4284) via Álvaro Brey (@AlvaroBrey)
* Update baseline profiles (#4281) via RevenueCat Git Bot (@RCGitBot)
* build(deps): bump fastlane-plugin-revenuecat_internal from `6db1da0` to `fc64a1a` (#4277) via dependabot[bot] (@dependabot[bot])
* Present the SDK's own offering paywall through PaywallPresenter (#4255) via Toni Rico (@tonidero)
* build(deps): bump fastlane from 2.239.0 to 2.240.0 (#4269) via dependabot[bot] (@dependabot[bot])

## 10.22.1
## RevenueCat SDK
### 🐞 Bugfixes
* Do not apply a previous user's CustomerInfo after an identity change (#4257) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix crash when launching PaywallActivity on Android 13 (#4260) via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* ci: only run the release hold workflow on release branches (#4263) via Álvaro Brey (@AlvaroBrey)
* test(remote-config): verify the fallback 304 under enforced signature verification (#4264) via Toni Rico (@tonidero)

## 10.22.0
## RevenueCat SDK
### 🐞 Bugfixes
* [SDK-4499] Create the signature verifier off the configure() thread (#4244) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### ✨ New Features
* feat(paywalls): add `offer_price_with_zero` variables (#4215) via Facundo Menzella (@facumenzella)
### Paywallsv2
#### 🐞 Bugfixes
* Give downloaded fonts value equality (#4245) via Jaewoong Eum (@skydoves)

### 🔄 Other Changes
* other(workflows): decode the branch trigger action (#4256) via Facundo Menzella (@facumenzella)
* Checkpoints testing in the paywall tester: app PaywallPresenter and subscriber attributes (#4247) via Toni Rico (@tonidero)
* IAM P3.10 - Add TokenManager token refresh state machine (#4243) via Dave DeLong (@davedelong)
* IAM P3.9: Expose IAM authorization headers (#4242) via Dave DeLong (@davedelong)
* IAM P3.8: Current identity source (#4240) via Dave DeLong (@davedelong)
* IAM P3.7 - TokenManager (#4238) via Dave DeLong (@davedelong)
* ci: approve the release hold automatically when the release PR is approved (#4234) via Álvaro Brey (@AlvaroBrey)
* Checkpoint offering presenter API (#4155) via Toni Rico (@tonidero)
* docs: Link the paywall interaction event reference (#4249) via Álvaro Brey (@AlvaroBrey)
* Read the window width size class without collecting folding features (#4200) via Jaewoong Eum (@skydoves)
* Gate-focused checkpoint() API (#4151) via Toni Rico (@tonidero)
* Tell back navigation apart from close actions in checkpoint paywalls (#4185) via Toni Rico (@tonidero)
* Resolve a checkpoint workflow's offerings per step (#4179) via Toni Rico (@tonidero)
* Warn when configure app user ID differs from cached ID (#4232) via Rick (@rickvdl)
* Render the offering's own paywall when its topic workflow is an offering step (#4221) via Toni Rico (@tonidero)
* Update baseline profiles (#4233) via RevenueCat Git Bot (@RCGitBot)
* IAM P2.6: Add public Identity façade (#4230) via Dave DeLong (@davedelong)
* IAM P2.5: IdentityAuthToken (#4229) via Dave DeLong (@davedelong)
* IAM P2.4: IdentitySource (#4227) via Dave DeLong (@davedelong)
* IAM P2.3: Simple JWT parser (#4226) via Dave DeLong (@davedelong)

## 10.21.1
## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): Show the video for the current appearance after the screen is recreated (#4219) via Álvaro Brey (@AlvaroBrey)
* fix(paywalls): read visibility for Button component (#4216) via Facundo Menzella (@facumenzella)
* fix(paywalls): custom components context packages: send only current paywall packages (#4212) via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* Fade the checkpoint flow window in and out (#4208) via Toni Rico (@tonidero)
* Part 1 of IAM support (#4211) via Dave DeLong (@davedelong)
* other: report the workflow blob ref with the step experiment data (#4206) via Facundo Menzella (@facumenzella)
* Pin object key identity in the predicate fixtures (#4149) via Antonio Pallares (@ajpallares)
* Animate button content alpha in the draw phase (#4201) via Jaewoong Eum (@skydoves)

## 10.21.0
## RevenueCat SDK
### 🐞 Bugfixes
* fix: send X-Is-Sandbox header when using a Test Store API key (#4181) via Álvaro Brey (@AlvaroBrey)
* fix: floating-point rounding bug in Test Store priceString (#4164) via Will Taylor (@fire-at-will)

## RevenueCatUI SDK
### ✨ New Features
* feat(paywalls): Add onInteraction to PaywallListener (#4160) via Álvaro Brey (@AlvaroBrey)
### Paywallsv2
#### ✨ New Features
* Add window size conditions for paywall component overrides (#4193) via Josh Holtz (@joshdholtz)
* Feat(Paywalls) Support Underlined Text (#2928) via Jacob Rakidzich (@JZDesign)
#### 🐞 Bugfixes
* fix: Apply the video source to the view when the appearance changes (#4159) via Facundo Menzella (@facumenzella)
### Customer Center
#### ✨ New Features
* feat(Customer Center): purchase history  (#3997) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Remove the CheckpointListener API (#4204) via Toni Rico (@tonidero)
* other: echo step experiment params on workflow events (#4197) via Facundo Menzella (@facumenzella)
* Hoist shadow path and paint out of the draw phase (#4195) via Jaewoong Eum (@skydoves)
* Memoize Markdown parsing and paragraph text building (#4194) via Jaewoong Eum (@skydoves)
* build(deps): bump fastlane from 2.238.0 to 2.239.0 (#4196) via dependabot[bot] (@dependabot[bot])
* feat: send the checkpoint outcome on checkpoint_hit (#4150) via Cesar de la Vega (@vegaro)
* Log checkpoint rule evaluation (#4187) via Toni Rico (@tonidero)
* Update baseline profiles (#4190) via RevenueCat Git Bot (@RCGitBot)
* Chore(Paywalls): Constraints and allocations to support min/max sizes (#4171) via Jacob Rakidzich (@JZDesign)
* Treat a rule on an unsupplied dimension as a non-match (#4177) via Toni Rico (@tonidero)
* Fail rule resolution when the customer changes mid-snapshot (#4135) via Toni Rico (@tonidero)
* Remove backend predicate results from audience evaluation (#4174) via Toni Rico (@tonidero)
* Cache the backend's subscriber dimensions and evaluate rules against them (#4133) via Toni Rico (@tonidero)
* Add the customer's purchases and entitlements as rule evaluation properties (#4130) via Toni Rico (@tonidero)
* Reshape rule evaluation properties (#4126) via Toni Rico (@tonidero)
* Read the reshaped audiences topic: static default blob + backend predicate results (#4124) via Toni Rico (@tonidero)
* ci: bump external PR notifications workflow to v8 (#4176) via Álvaro Brey (@AlvaroBrey)
* ci: notify external PRs feed on PRs from outside the org (#4170) via Álvaro Brey (@AlvaroBrey)
* refactor(checkpoints): Present checkpoints in a window instead of an activity (#4087) via Toni Rico (@tonidero)
* Chore(Paywalls): Update models to support min/max sizes (#4163) via Jacob Rakidzich (@JZDesign)
* [EXTERNAL] Expose a new `DangerousSettings#forceAllowTestStoreInReleaseBuilds ` (#4131) via @cyrilmottier (#4169) via Toni Rico (@tonidero)

## 10.20.0
## RevenueCat SDK
### 🐞 Bugfixes
* Narrow consumer R8 rules (#3557) via Toni Rico (@tonidero)
* Surface attribute sync errors when fetching offerings (#4129) via Rick (@rickvdl)
* Fall back to "en" when a paywall screen omits `default_locale` (#4111) via Monika Mateska (@MonikaMateska)
* Cache web purchase redemption CustomerInfo for the initiating App User ID (#4114) via Rick (@rickvdl)

## RevenueCatUI SDK
### Paywallsv2
#### ✨ New Features
* feat(paywalls): send workflow and step identity to custom components (#4122) via Álvaro Brey (@AlvaroBrey)
* feat(paywalls): send offering and package details to custom components (#4121) via Álvaro Brey (@AlvaroBrey)
* feat(paywalls): send custom variables to custom components (#4091) via Álvaro Brey (@AlvaroBrey)
* feat(paywalls): send device context to custom components (#4084) via Álvaro Brey (@AlvaroBrey)
#### 🐞 Bugfixes
* fix(paywalls): traverse headers before body content (#3948) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Centralize remote-config staleness handling in shared primitives (#4154) via Toni Rico (@tonidero)
* Share one arity check across the strict operators (#4157) via Antonio Pallares (@ajpallares)
* Add rc.regexReplace custom operator (#4146) via Antonio Pallares (@ajpallares)
* Add rc.regexExtract custom operator (#4145) via Antonio Pallares (@ajpallares)
* Add rc.regexMatch custom operator (#4144) via Antonio Pallares (@ajpallares)
* Remove the rc.length and rc.indexOf custom operators (#4153) via Antonio Pallares (@ajpallares)
* Add rc.indexOf custom operator (#4142) via Antonio Pallares (@ajpallares)
* Allow editing custom variables in paywall-tester (#4143) via Álvaro Brey (@AlvaroBrey)
* Add rc.let custom operator (#4138) via Antonio Pallares (@ajpallares)
* Index substr by UTF-16 code unit (#4139) via Antonio Pallares (@ajpallares)
* Match the separator by code unit in rc.split (#4141) via Antonio Pallares (@ajpallares)
* Add rc.slice custom operator (#4089) via Antonio Pallares (@ajpallares)
* Unify projects used by Maestro tests (#3912) via Cesar de la Vega (@vegaro)
* Add rc.sortBy custom operator (#4088) via Antonio Pallares (@ajpallares)
* Pin UTF-16 string comparison in the predicate fixtures (#4106) via Antonio Pallares (@ajpallares)
* Update baseline profiles (#4137) via RevenueCat Git Bot (@RCGitBot)
* Clear paywall web view storage when the user logs out or switches (#4075) via Álvaro Brey (@AlvaroBrey)
* build(deps): bump fastlane-plugin-revenuecat_internal from `7dd9ab9` to `6db1da0` (#4132) via dependabot[bot] (@dependabot[bot])
* Exclude nested agent worktrees from detekt (#3865) via Cesar de la Vega (@vegaro)
* Remove the remote config session kill switch (#4112) via Toni Rico (@tonidero)
* Skip test suite on main branch pushes (#4119) via Toni Rico (@tonidero)

## 10.19.1
## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): add user context to custom web checkout URLs (#4107) via Cesar de la Vega (@vegaro)
* fix(paywalls): keep the subscribe button working after a cancelled purchase (#4071) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* fix(checkpoints): Fix checkpoint resolution config races (#4058) via Cesar de la Vega (@vegaro)
* Improve Checkpoints APIs (#4108) via Toni Rico (@tonidero)
* ci(danger): Clean up API notifications after move to main-only posts (#4101) via Álvaro Brey (@AlvaroBrey)

## 10.19.0
## RevenueCat SDK
### ✨ New Features
* feat(singular): add $singularDeviceId subscriber attribute for Singular V2 (#4072) via Guillem Corominas (@guillemcorominas)
* Add `awaitShowManageSubscriptions` (#4040) via Cesar de la Vega (@vegaro)

## RevenueCatUI SDK
### Paywallsv2
#### ✨ New Features
* feat(paywalls): warm the web_views of the current offering and every placement's (#3938) via Álvaro Brey (@AlvaroBrey)
#### 🐞 Bugfixes
* Fix(Paywalls): Avoid POSIX localizations (#4048) via Jacob Rakidzich (@JZDesign)
* Read `zero_decimal_place_countries` from workflow screens (#4061) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Rework CheckpointParams into a Builder with a Kotlin DSL (#4085) via Toni Rico (@tonidero)
* Add tolerance to flaky ImageComponentView_Preview_Margin_Padding Emerge snapshot (#4100) via Álvaro Brey (@AlvaroBrey)
* chore: don't run danger on main (#4079) via Cesar de la Vega (@vegaro)
* chore(ads): remove experimental flag from ads apis (#4068) via Peter Porfy (@peterporfy)
* Add rc.entries and rc.fromEntries custom operators (#4062) via Antonio Pallares (@ajpallares)
* Announce public API changes from main only (#4083) via Facundo Menzella (@facumenzella)
* Add rc.semverCompare custom operator (#4077) via Antonio Pallares (@ajpallares)
* Add rc.split custom operator (#4066) via Antonio Pallares (@ajpallares)
* Sort placements when prewarming paywall web views (#4074) via Álvaro Brey (@AlvaroBrey)
* Refresh the doc comments that describe an absent variable as null (#4076) via Antonio Pallares (@ajpallares)
* Raise an error for unresolved variables instead of degrading to null (#4043) via Antonio Pallares (@ajpallares)
* Set or unset subscriber attributes from the checkpoint tester (#4046) via Toni Rico (@tonidero)
* perf(paywalls): warm a paywall's first page before its later ones (#3966) via Álvaro Brey (@AlvaroBrey)
* Add rc.length operator for strings and arrays (#4050) via Antonio Pallares (@ajpallares)
* Add rc.lower and rc.upper custom operators (#4051) via Antonio Pallares (@ajpallares)
* Update baseline profiles (#4067) via RevenueCat Git Bot (@RCGitBot)
* Update sdks-common-config orb to v4.6.1 (#4063) via Antonio Pallares (@ajpallares)
* Add rc.rootVar operator for root scope access (#4049) via Antonio Pallares (@ajpallares)
* Add Scope plumbing and custom operator extension point (#4047) via Antonio Pallares (@ajpallares)
* refactor(paywalls): share one component-config lookup across asset pre-download (#4018) via Álvaro Brey (@AlvaroBrey)
* paywalls: Add webview cache warming engine (#3897) via Álvaro Brey (@AlvaroBrey)
* Validate checkpoint identifiers (#4024) via Cesar de la Vega (@vegaro)

## 10.18.1
## RevenueCat SDK
### 🐞 Bugfixes
* Don't jitter developer-initiated subscriber attribute posts in foreground (#4041) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Rename `session_id` to `app_session_id` in checkpoint events (#4039) via Cesar de la Vega (@vegaro)
* Evaluate checkpoint audiences before resolving workflows (#3971) via Cesar de la Vega (@vegaro)

## 10.18.0
## RevenueCat SDK
### ✨ New Features
* Track checkpoint hits through the analytics events pipeline (#3994) via Cesar de la Vega (@vegaro)
* Add public Purchases.showManageSubscriptions() API (#3434) via Facundo Menzella (@facumenzella)
* feat(ads): ad reward tracking with admob adapter (#3885) via Peter Porfy (@peterporfy)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* Fix product change mode in workflow paywalls (#4016) via Cesar de la Vega (@vegaro)
* Fix font scaling setting on workflow paywalls (#3977) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* build(deps): bump fastlane from 2.237.0 to 2.238.0 (#3979) via dependabot[bot] (@dependabot[bot])
* build(deps): bump fastlane-plugin-revenuecat_internal from `7fbbe66` to `7dd9ab9` (#4025) via dependabot[bot] (@dependabot[bot])
* feat(checkpoints): Add the app's subscriber attributes as a rules dimension (#3996) via Toni Rico (@tonidero)
* Announce a public API change in the SDK API feed once per PR (#3991) via Álvaro Brey (@AlvaroBrey)
* feat(checkpoints): Add date and record collection rules dimension values (#3978) via Toni Rico (@tonidero)

## 10.17.0
## RevenueCat SDK
### ✨ New Features
* feat(ads): fire reward-verification tracking events from the poll (#3884) via Peter Porfy (@peterporfy)
### 🐞 Bugfixes
* fix(paywalls): don't leave a hidden package selected by default (#3915) via Facundo Menzella (@facumenzella)
### 📦 Dependency Updates
* [RENOVATE] Update dependency revenuecat to v4.6.0 (#3973) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### ✨ New Features
* Support headless offering checkpoints (#3951) via Cesar de la Vega (@vegaro)
### 🐞 Bugfixes
* fix(paywalls): Expose compose-foundation-layout so PaywallFooter is callable without extra setup (#3961) via Álvaro Brey (@AlvaroBrey)
* Fix multi-page paywall state after dismissal (#3944) via Cesar de la Vega (@vegaro)
* fix(paywalls): Prevent an invisible leftover header from blocking taps on workflow paywalls (#3947) via Álvaro Brey (@AlvaroBrey)
### Paywallsv2
#### ✨ New Features
* feat(paywalls): Preboot the WebView engine when a paywall has a web_view component (#3904) via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* refactor(ads): expose Outcome from the reward-verification poller (#3883) via Peter Porfy (@peterporfy)
* ci(danger): fail PRs that grow a suppression baseline (#3982) via Álvaro Brey (@AlvaroBrey)
* Report public API changes on PRs and in the SDK API feed (#3976) via Álvaro Brey (@AlvaroBrey)
* feat(ads): expose AdTracker API for reward-verification events (#3892) via Peter Porfy (@peterporfy)
* feat(ads): wire-encode reward-verification events (#3891) via Peter Porfy (@peterporfy)
* feat(ads): add reward-verification event data types (#3890) via Peter Porfy (@peterporfy)
* Update baseline profiles (#3974) via RevenueCat Git Bot (@RCGitBot)
* feat(checkpoints): Add StoreDimensionProvider with store.country (#3969) via Toni Rico (@tonidero)
* Deserialize audience rules for rules engine evaluation (#3970) via Cesar de la Vega (@vegaro)
* refactor(checkpoints): Reuse CustomVariableValue for checkpoint custom variables (#3960) via Toni Rico (@tonidero)
* feat(checkpoints): Evaluate checkpoint custom variables as custom.* dimensions (#3949) via Toni Rico (@tonidero)
* build: apply the AGP 9 config migrations that already work on AGP 8 (#3963) via Álvaro Brey (@AlvaroBrey)
* build: move baseline profiles to the plugin's default source dir (#3931) via Álvaro Brey (@AlvaroBrey)
* refactor(checkpoints): Add DeviceDimensionProvider (#3943) via Toni Rico (@tonidero)

## 10.16.2
## RevenueCat SDK
### 🐞 Bugfixes
* fix: don't share a MessageDigest across coroutines in FontLoader and DefaultFileCache (#3930) via Tarek M. Ben Lechhab (@bilqisium)
* Fix misleading ui_config warnings for projects without paywalls (#3926) via Rick (@rickvdl)
* fix: Declare kotlinx-coroutines-android as a dependency (#3916) via Álvaro Brey (@AlvaroBrey)
* fix(paywalls): prewarm the current offering's workflow assets on load (#3910) via Álvaro Brey (@AlvaroBrey)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* Default missing text localizations to empty instead of fallback paywall (#3903) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* ci: install mise Ruby 3.3.0 so CI honors Gemfile.lock (#3952) via Álvaro Brey (@AlvaroBrey)
* refactor(checkpoints): Local rule evaluation foundation (#3942) via Toni Rico (@tonidero)
* refactor(paywalls): move image warming to `purchases-ui` and use a ServiceLoader to reach it (#3913) via Álvaro Brey (@AlvaroBrey)
* build: fix api-tester customEntitlementComputation variant resolution after Kover bump (#3945) via Álvaro Brey (@AlvaroBrey)
* feat(checkpoints): expose CheckpointParams customProperties as paywall custom variables (#3941) via Toni Rico (@tonidero)
* Ingest audiences config topic (#3936) via Cesar de la Vega (@vegaro)
* build: update Kover to 0.9.9 (#3932) via Álvaro Brey (@AlvaroBrey)
* build: update Metalava to 0.5.0 (#3935) via Álvaro Brey (@AlvaroBrey)
* refactor(checkpoints): Cleanup to offeringIdByWorkflowId map + custom checkpoint screen in checkpoint tester (#3919) via Toni Rico (@tonidero)
* refactor(paywalls): collect web_view assets in the existing predownload walk (#3902) via Álvaro Brey (@AlvaroBrey)
* Update baseline profiles (#3927) via RevenueCat Git Bot (@RCGitBot)
* Fix flaky cached offerings integration test and cover the fully-offline case (#3920) via Álvaro Brey (@AlvaroBrey)
* chore: stop persisting ProductEntitlementMapping.originalSource to disk (#3917) via Álvaro Brey (@AlvaroBrey)
* refactor(checkpoints): Resolve a checkpoint's workflow from its rules (#3914) via Toni Rico (@tonidero)
* Ingest checkpoint rules remote config (#3907) via Cesar de la Vega (@vegaro)
* refactor(checkpoints): Implement checkpoint use cases in `CheckpointTester` (#3900) via Toni Rico (@tonidero)
* refactor(checkpoints): Move the checkpoints API to the RevenueCatUI module (#3909) via Toni Rico (@tonidero)
* build(deps): bump fastlane-plugin-revenuecat_internal from `b4e1e7f` to `7fbbe66` (#3908) via dependabot[bot] (@dependabot[bot])
* refactor(checkpoints): Create empty `CheckpointTester` project (#3898) via Toni Rico (@tonidero)
* refactor(checkpoints): Checkpoints wiring and sample usage in paywall tester - SDK-4423 (#3863) via Toni Rico (@tonidero)
* refactor(checkpoints): Checkpoints workflow presenter UI - SDK-4423 (#3889) via Toni Rico (@tonidero)

## 10.16.1
## RevenueCat SDK
### 🐞 Bugfixes
* Stop background re-syncing /v1/config on every getOfferings for projects without paywalls (#3896) via Toni Rico (@tonidero)
* fix: avoid OutOfMemoryError when caching large offerings responses (#3872) via Álvaro Brey (@AlvaroBrey)
* fix: reduce memory reading cached responses and recover from corrupted cache entries (#3873) via Álvaro Brey (@AlvaroBrey)
* fix: make interface default methods usable from Java in all published modules (#3874) via Álvaro Brey (@AlvaroBrey)

## RevenueCatUI SDK
### Paywallsv2
#### 🐞 Bugfixes
* fix(paywalls): apply tab state rules on workflow-backed paywalls (#3875) via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* Update exit offer Maestro assertions (#3901) via Cesar de la Vega (@vegaro)
* Only error-log an unresolvable ui_config when one is published (#3894) via Toni Rico (@tonidero)
* Add missing Maestro tests for workflow paywalls (#3827) via Cesar de la Vega (@vegaro)
* refactor(checkpoints): Checkpoints core engine - SDK-4423 (#3888) via Toni Rico (@tonidero)
* Ingest empty checkpoint remote config (#3895) via Cesar de la Vega (@vegaro)
* Checkpoints public API v0 (Internally annotated APIs only) - SDK-4418 (#3887) via Toni Rico (@tonidero)
* test: cover workflow config failures before launch and after restart (#3843) via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane-plugin-revenuecat_internal from `dd577ee` to `b4e1e7f` (#3893) via dependabot[bot] (@dependabot[bot])
* Add a Maestro flow for the config kill switch tripping mid-session (#3878) via Rick (@rickvdl)
* build(deps): bump danger from 9.6.0 to 9.6.1 (#3880) via dependabot[bot] (@dependabot[bot])
* build(deps): bump fastlane-plugin-revenuecat_internal from `3421c88` to `dd577ee` (#3879) via dependabot[bot] (@dependabot[bot])
* Update baseline profiles (#3877) via RevenueCat Git Bot (@RCGitBot)
* Bound blob downloads with per-source timeouts (#3749) via Antonio Pallares (@ajpallares)
* Re-tier HTTP request timeouts around per-host memory (#3746) via Antonio Pallares (@ajpallares)
* fix(remote-config): improve logging when remote config is disabled through to killswitch (#3870) via Rick (@rickvdl)

## 10.16.0
## RevenueCat SDK
### 🐞 Bugfixes
* fix: exclude pending purchases from offline entitlements calculation (#3847) via Toni Rico (@tonidero)
### 📦 Dependency Updates
* [RENOVATE] Update dependency revenuecat to v4.5.1 (#3833) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### ✨ New Features
* feat: add onUrlOpened to PaywallListener (#3859) via Toni Rico (@tonidero)
* Add onWebCheckoutOpened to PaywallListener (#3809) via Álvaro Brey (@AlvaroBrey)
* feat(paywalls): Support Custom components (#3787) via Jacob Rakidzich (@JZDesign)
### 🐞 Bugfixes
* FIX: Web View Scroll Arbitration  (#3856) via Jacob Rakidzich (@JZDesign)
* fix(paywalls): render price for products with no billing period (#3850) via Cesar de la Vega (@vegaro)
* fix(paywalls): stop Fill content collapsing to zero under an unbounded ancestor (#3837) via Álvaro Brey (@AlvaroBrey)
### Paywallsv2
#### ✨ New Features
* Enable support for multipage paywalls (#3864) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* fix(remote-config): clear last attempt timestamp for cooldown after successful response (#3861) via Rick (@rickvdl)
* fix(maestro): tap the relabeled Continue buttons in the workflow flows (#3866) via Antonio Pallares (@ajpallares)
* Fix test value for Last-Refreshed-At header (#3862) via swehner (@swehner)
* Send workflow `trace_id` on paywall events (#3860) via Cesar de la Vega (@vegaro)
* Send workflow trace_id on transactions (#3858) via Cesar de la Vega (@vegaro)
* feat(remote-config): use the server clock for X-RC-Last-Refresh-Time (#3855) via Toni Rico (@tonidero)
* feat(remote-config): device connectivity pre-check for API source failover (#3840) via Toni Rico (@tonidero)
* feat(remote-config): send X-RC-Last-Refresh-Time on config requests (#3853) via Toni Rico (@tonidero)
* fix: render default paywall when workflow config is transiently unavailable (#3852) via Cesar de la Vega (@vegaro)
* test(remote-config): de-flake the inline workflows blob integration test (#3854) via Toni Rico (@tonidero)
* build(deps): bump fastlane-plugin-revenuecat_internal from `d392939` to `3421c88` (#3848) via dependabot[bot] (@dependabot[bot])
* refactor(remote-config): increase API failover restart interval to 2 hours (#3846) via Toni Rico (@tonidero)
* fix(paywalls): tighten web_view gesture-arbitration probe, track pointer id (#3842) via Álvaro Brey (@AlvaroBrey)
* refactor(remote-config): add API sources failover with health check endpoint support (#3812) via Toni Rico (@tonidero)
* refactor: move rules engine into core SDK as internal (#3838) via Antonio Pallares (@ajpallares)
* Update baseline profiles (#3835) via RevenueCat Git Bot (@RCGitBot)

## 10.15.1
## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix crash when a paywall component tree fails to decode (#3826) via Álvaro Brey (@AlvaroBrey)
* fix(RevenueCatUI): host web_view in a FrameLayout to prevent off-screen RenderThread crash (#3829) via Álvaro Brey (@AlvaroBrey)
* Hide autoplay web_view video until it plays (#3824) via Álvaro Brey (@AlvaroBrey)
### Paywalls_v2
#### 🐞 Bugfixes
* feat(RevenueCatUI): arbitrate web_view drag gestures with the paywall scroll (#3823) via Álvaro Brey (@AlvaroBrey)
* fix(paywalls): misc webviewComponent bug fixes and debug improvements (#3819) via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* build(deps): bump fastlane-plugin-revenuecat_internal from `b52fca5` to `d392939` (#3828) via dependabot[bot] (@dependabot[bot])
* fix(paywall-tester): make ApiKeyButton look and behave like a button (#3825) via Álvaro Brey (@AlvaroBrey)

## 10.15.0
## RevenueCat SDK
### 🐞 Bugfixes
* [EXTERNAL] Remove -dontoptimize from Amazon consumer ProGuard rules (#3646) via @tsushanth (#3815) via Álvaro Brey (@AlvaroBrey)
### 📦 Dependency Updates
* [RENOVATE] Update dependency revenuecat to v4.5.0 (#3807) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Paywalls_v2
#### ✨ New Features
* feat(RevenueCatUI): Enable tab state store and state-driven overrides (#3664) via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* Isolate paywall web_view storage in a dedicated WebView profile (#3816) via Álvaro Brey (@AlvaroBrey)
* refactor(paywalls): use kotlinx.serialization for web_view transport envelope (#3814) via Álvaro Brey (@AlvaroBrey)
* feat(paywalls): web_view Compose component, unreachable until activation (7) (#3786) via Jacob Rakidzich (@JZDesign)
* feat(paywalls): web_view JavaScript bridge (6b) (#3798) via Jacob Rakidzich (@JZDesign)
* Update baseline profiles (#3808) via RevenueCat Git Bot (@RCGitBot)
* build(deps): bump fastlane-plugin-revenuecat_internal from `dfd0b8a` to `b52fca5` (#3811) via dependabot[bot] (@dependabot[bot])
* feat(RevenueCatUI): evaluate state conditions in the override resolver (PWENG-57) (#3661) via Álvaro Brey (@AlvaroBrey)
* feat(RevenueCatUI): add presentation-session state store (PWENG-57) (#3660) via Álvaro Brey (@AlvaroBrey)
* feat(paywalls): web_view navigation policy and origin helpers (5) (#3783) via Jacob Rakidzich (@JZDesign)
* feat(paywalls): web_view transport envelope + JSON hardening (4) (#3782) via Jacob Rakidzich (@JZDesign)
* feat(paywalls): web_view schema component, not yet registered (3) (#3781) via Jacob Rakidzich (@JZDesign)
* Run Maestro workflow tests on CI (#3804) via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane-plugin-revenuecat_internal from `9b928b6` to `dfd0b8a` (#3810) via dependabot[bot] (@dependabot[bot])
* Chore: Add default size to Fit size constraints (#3778) via Jacob Rakidzich (@JZDesign)
* build(deps): bump fastlane-plugin-revenuecat_internal from `dab6765` to `9b928b6` (#3806) via dependabot[bot] (@dependabot[bot])

## 10.14.1
## RevenueCat SDK
### 🐞 Bugfixes
* fix: store ETag cache payload verbatim to avoid OOM on large responses (#3774) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* fix(remote-config): lazy-decode workflows cache to reduce memory (#3793) via Toni Rico (@tonidero)
* Eagerly prewarm offering's workflow assets (#3775) via Cesar de la Vega (@vegaro)
* fix(remote-config): Avoid redundant offerings reload on disabled paywall re-presentation (#3802) via Toni Rico (@tonidero)
* test: Remove backend golden response verification (#3801) via Toni Rico (@tonidero)
* feat(remote-config): source API base host from remote-config sources (#3715) via Antonio Pallares (@ajpallares)
* Open the default paywall for offerings without a workflow (#3790) via Cesar de la Vega (@vegaro)
* refactor(remote-config): RCContainer improvements (#3791) via bisho (@bisho)
* Add Android workflow paywall Maestro flows (local only) (#3797) via Cesar de la Vega (@vegaro)
* Trust user CAs in debug builds of paywalls tester for proxying (#3795) via Cesar de la Vega (@vegaro)
* feat(remote-config): add internal usesRemoteConfigAPISources dangerous setting (#3792) via Antonio Pallares (@ajpallares)

## 10.14.0
## RevenueCat SDK
### 🐞 Bugfixes
* Improve memory usage on ETags by making `HTTPResult` body lazy (#3764) via Cesar de la Vega (@vegaro)
* Coalesce `onPaywallConfigReady` so `getOfferings` readiness runs once (#3747) via Cesar de la Vega (@vegaro)
* Fix ui_config font/color decoding bug (#3742) via Cesar de la Vega (@vegaro)
### 📦 Dependency Updates
* [RENOVATE] Update dependency revenuecat to v4.4.0 (#3753) via RevenueCat Git Bot (@RCGitBot)
### Remote-config
#### 🐞 Bugfixes
* fix(remote-config): use a dedicated fallback endpoint (#3750) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Reset bottom sheet content identity when switching sheets (#3767) via Cesar de la Vega (@vegaro)
### Paywalls_v2
#### ✨ New Features
* [PW-870] Support transparent overlapping sticky footers (#3720) via Toni Rico (@tonidero)
#### 🐞 Bugfixes
* fix(paywalls): don't let image backgrounds affect layout size (#3730) via Toni Rico (@tonidero)

### 🔄 Other Changes
* feat(remote-config): force app_start on the first config request (#3773) via Antonio Pallares (@ajpallares)
* ci: pin automatic-bump job to Ruby 3.2.0 (#3789) via Antonio Pallares (@ajpallares)
* fix(remote-config): skip decoding paywall components under workflows to save memory (#3772) via Toni Rico (@tonidero)
* fix(remote-config): cache remote-config paywall data in memory to avoid loading flash (#3759) via Toni Rico (@tonidero)
* fix(remote-config): verify remote config signature over the decoded config element (#3788) via Toni Rico (@tonidero)
* feat(remote-config): send fetch_context on config endpoint requests (#3768) via Antonio Pallares (@ajpallares)
* Make HTTPResult visibility back to internal (#3770) via Toni Rico (@tonidero)
* fix: avoid HTTPResult copy re-parsing payload in ETag cache (#3765) via Toni Rico (@tonidero)
* fix(remote-config): throttle failed refresh attempts (#3756) via Rick (@rickvdl)
* chore(ci): api-check: show diff when api-check fails, only check api files (#3761) via Álvaro Brey (@AlvaroBrey)
* Add Ruby to mise for local dev (#3758) via Álvaro Brey (@AlvaroBrey)
* Fail fast for missing workflow mappings in paywalls (#3760) via Cesar de la Vega (@vegaro)
* Upgrade Dokka to 2.2.0 and migrate to Gradle plugin v2 DSL (#3731) via Álvaro Brey (@AlvaroBrey)
* Use mise for Java in CI (#3727) via Álvaro Brey (@AlvaroBrey)
* refactor(remote-config): Clarify prefetch remote-config blobs in the server-provided order (#3755) via Toni Rico (@tonidero)
* perf(remote-config): run /v1/config on a dedicated dispatcher to overlap getOfferings (#3751) via Toni Rico (@tonidero)
* build(deps): bump fastlane from 2.236.1 to 2.237.0 (#3744) via dependabot[bot] (@dependabot[bot])
* build(deps): bump excon from 0.112.0 to 1.5.0 (#3752) via dependabot[bot] (@dependabot[bot])
* Document why host failover ignores device-connectivity errors (#3740) via Antonio Pallares (@ajpallares)
* Update baseline profiles (#3754) via RevenueCat Git Bot (@RCGitBot)
* fix(remote-config): require all UI config fields except custom_variables (#3748) via Antonio Pallares (@ajpallares)
* fix(remote-config): require UI config for workflows (#3739) via Rick (@rickvdl)
* Drop `ENABLE_REMOTE_CONFIG`, and gate the config layer on useWorkflows (#3728) via Cesar de la Vega (@vegaro)
* Remove dead workflows code (#3736) via Cesar de la Vega (@vegaro)
* refactor(remote-config): Add `awaitTopicAndPrefetchBlobsReady` to `RemoteConfigManager` (#3732) via Toni Rico (@tonidero)
* fix(remote-config): don't sync a cold read for the previous user on identity change (#3722) via Toni Rico (@tonidero)
* Experimental IAM configuration option (#3726) via Dave DeLong (@davedelong)
* ci: Bump sdks-common-config orb version (#3734) via Toni Rico (@tonidero)

## 10.13.0
## RevenueCat SDK
### 🐞 Bugfixes
* Handle button sheet destination without an inline sheet (#3733) via Monika Mateska (@MonikaMateska)
* [EXTERNAL] fix(events): catch FileNotFoundException in openBufferedReader to prevent TOCTOU crash (#3704) contributed by @tsushanth (#3719) via Toni Rico (@tonidero)
* fix(paywalls): pre-download Paywalls V2 icons from the full base URL path (#3713) via Tarek M. Ben Lechhab (@bilqisium)

## RevenueCatUI SDK
### Paywalls_v2
#### ✨ New Features
* feat(paywalls): add state-driven paywalls data layer (PWENG-57) (#3656) via Álvaro Brey (@AlvaroBrey)

### 🔄 Other Changes
* Fall back to the offerings paywall when the workflow fetch fails (#3709) via Cesar de la Vega (@vegaro)
* Serve workflows from the config endpoint (#3716) via Cesar de la Vega (@vegaro)
* Add `WorkflowsConfigProvider` (#3723) via Cesar de la Vega (@vegaro)
* refactor(workflows): render workflows with ui_config from the config endpoint (#3721) via Cesar de la Vega (@vegaro)
* UI Config via config endpoint (#3711) via Cesar de la Vega (@vegaro)
* refactor(remote-config): Add `mergeItemsBlobData` to `RemoteConfigManager` (#3725) via Toni Rico (@tonidero)
* Rename workflow analytics events to singular (#3670) via Cesar de la Vega (@vegaro)
* Remove bc7 flavor and billingclient dimension (#3717) via Toni Rico (@tonidero)
* Add ForbiddenPublicEnum detekt rule (#3707) via Cesar de la Vega (@vegaro)
* fix(remote-config): Remote-config fixes/improvements (#3714) via Toni Rico (@tonidero)
* First pass at local encrypted storage (#3680) via Dave DeLong (@davedelong)
* refactor(remote-config): Disable in CEC mode + add observability logs (#3705) via Toni Rico (@tonidero)
* refactor(remote-config): add RemoteConfigManager read facade (topic/body) (#3703) via Toni Rico (@tonidero)
* [AUTOMATIC] Update golden test files for backend integration tests (#3706) via RevenueCat Git Bot (@RCGitBot)
* refactor(remote-config): Disable /v1/config for the session on a 4xx response (#3700) via Toni Rico (@tonidero)
* Enable Gradle build cache for local/worktree builds (#3523) via Cesar de la Vega (@vegaro)
* refactor(remote-config): Re-arm blob sources only when exhausted + in-memory blob-store index (#3698) via Toni Rico (@tonidero)
* [AUTOMATIC] Update golden test files for backend integration tests (#3701) via RevenueCat Git Bot (@RCGitBot)
* refactor(remote-config): Wire the blob fetcher into RemoteConfigManager (prefetch, re-arm, clear) (#3683) via Toni Rico (@tonidero)
* feat(remote-config): support fallback base URL for the config endpoint (#3697) via Antonio Pallares (@ajpallares)

## 10.12.0
## RevenueCat SDK
### ✨ New Features
* refactor(ads): move reward verification primitives to core (#3637) via Peter Porfy (@peterporfy)

### 🔄 Other Changes
* refactor(remote-config): perform remote config requests behind `ENABLE_REMOTE_CONFIG` flag (#3691) via Toni Rico (@tonidero)
* refactor(remote-config): Add `RemoteConfigBlobFetcher` (#3679) via Toni Rico (@tonidero)
* feat(ads): support multi grant rewards (#3657) via Peter Porfy (@peterporfy)
* [AUTOMATIC] Update golden test files for backend integration tests (#3692) via RevenueCat Git Bot (@RCGitBot)
* feat(remote-config): drive RemoteConfigSourceProvider from the topic store (#3677) via Antonio Pallares (@ajpallares)
* refactor(remote-config): prefer lowest priority number for source ordering (#3690) via Antonio Pallares (@ajpallares)
* refactor(remote-config): user-scoped invalidation (#3621) via Toni Rico (@tonidero)
* refactor(remote-config): persist the full topic index as the source of truth (#3673) via Toni Rico (@tonidero)
* build(deps): bump fastlane-plugin-revenuecat_internal from `d64c337` to `dab6765` (#3684) via dependabot[bot] (@dependabot[bot])
* test(remote-config): tolerate extra topics in production config test (#3688) via Antonio Pallares (@ajpallares)
* refactor(remote-config): Support per-element compression in RC config format (#3672) via Toni Rico (@tonidero)
* feat(remote-config): add stable content hash to ConfigTopic (#3676) via Antonio Pallares (@ajpallares)
* Remove Claude Code GitHub workflow (#3681) via Cesar de la Vega (@vegaro)
* build(deps): bump faraday from 1.10.5 to 1.10.6 (#3678) via dependabot[bot] (@dependabot[bot])
* build(deps): bump fastlane-plugin-revenuecat_internal from `70bf5c7` to `d64c337` (#3674) via dependabot[bot] (@dependabot[bot])
* feat(remote-config): add RemoteConfigSourceProvider for source failover (#3667) via Antonio Pallares (@ajpallares)
* refactor(remote-config): fix remote config signature verification + add integration tests (#3659) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#3668) via RevenueCat Git Bot (@RCGitBot)
* Update baseline profiles (#3669) via RevenueCat Git Bot (@RCGitBot)
* refactor(remote-config): inline blob store + extraction (#3615) via Toni Rico (@tonidero)
* Add WeightedSourceSelector for remote config source selection (#3643) via Antonio Pallares (@ajpallares)
* refactor(remote-config): /v1/config path, app_user_id body, refresh dedupe (#3648) via Toni Rico (@tonidero)
* refactor(remote-config): manifest persistence, request body handling (#3612) via Toni Rico (@tonidero)

## 10.11.0
## RevenueCatUI SDK
### ✨ New Features
* Preview paywalls via deep link (#3550) via Dave DeLong (@davedelong)

### 🔄 Other Changes
* fix: align rules-engine-internal with json-logic-js (undefined & missing_some) (#3634) via Antonio Pallares (@ajpallares)
* Add `presented_workflow_id` and `presented_step_id` to `/receipts` (#3603) via Cesar de la Vega (@vegaro)
* refactor(remote-config): Migrate config to opaque-manifest wire format (#3641) via Toni Rico (@tonidero)
* Emit `workflows_close` on workflow abandonment (#3626) via Facundo Menzella (@facumenzella)
* build(deps): bump nokogiri from 1.19.3 to 1.19.4 (#3638) via dependabot[bot] (@dependabot[bot])
* build(deps): bump danger from 9.5.3 to 9.6.0 (#3635) via dependabot[bot] (@dependabot[bot])
* Enable mise for JDK management (#3632) via Álvaro Brey (@AlvaroBrey)
* Normalize cache keys on `getWorkflow` to workflow id (#3604) via Cesar de la Vega (@vegaro)
* feat(workflows): drive paywall-event gating by step screen_type (#3620) via Facundo Menzella (@facumenzella)
* [AUTOMATIC] Update golden test files for backend integration tests (#3631) via RevenueCat Git Bot (@RCGitBot)
* Bump sdks-common-config orb to 4.1.0 (#3629) via Álvaro Brey (@AlvaroBrey)
* refactor(remote-config): wire-format models (#3610) via Toni Rico (@tonidero)
* refactor(remote-config): Trusted-entitlements signing for the binary remote config response (#3601) via Toni Rico (@tonidero)
* refactor(remote-config): Support RC Container Format for remote config request, remove stale implementation temporarily (#3607) via Toni Rico (@tonidero)
* refactor(remote-config): RC Container Format v1 support (#3534) via Toni Rico (@tonidero)
* Migrate update_error_codes to the outputs parameter (#3625) via Álvaro Brey (@AlvaroBrey)
* Update sdks-common-config orb to 3.21.2 (#3624) via Antonio Pallares (@ajpallares)
* [AUTOMATIC] Update golden test files for backend integration tests (#3623) via RevenueCat Git Bot (@RCGitBot)
* Report ad event capture_method (adapter vs manual) (#3616) via Pol Miro (@polmiro)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#3618) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC] Update golden test files for backend integration tests (#3617) via RevenueCat Git Bot (@RCGitBot)
* Removes stale paywall template screenshots if necessary (#3595) via JayShortway (@JayShortway)

## 10.10.0
## RevenueCatUI SDK
### ✨ New Features
* Add Slovenian support for paywalls (#3605) via Monika Mateska (@MonikaMateska)
### 🐞 Bugfixes
* Lazy-load paywall components and optimize parsing (#3589) via Alexander Repty (@alexrepty)

### 🔄 Other Changes
* chore: Add 3-day Dependabot cooldown, excluding fastlane plugin (#3609) via Toni Rico (@tonidero)
* Adds Cursor Cloud Agent environment (#3606) via JayShortway (@JayShortway)
* Add `paywall_id` and `workflow_id` to paywall events and other fixes (#3596) via Cesar de la Vega (@vegaro)
* WFL-303 | Add fallback URL for workflows (#3608) via Rosie Watson (@RosieWatson)
* build(deps): bump fastlane-plugin-revenuecat_internal from `d911a06` to `70bf5c7` (#3602) via dependabot[bot] (@dependabot[bot])
* [AUTOMATIC] Update generated error codes (#3600) via RevenueCat Git Bot (@RCGitBot)
* Fix legacy paywalls when workflows are enabled (#3598) via Cesar de la Vega (@vegaro)
* Tests for verifing paywall callbacks fire from any workflow step (#3512) via Cesar de la Vega (@vegaro)
* Danger: block manual edits to generated error codes (#3599) via Álvaro Brey (@AlvaroBrey)
* Update baseline profiles (#3554) via RevenueCat Git Bot (@RCGitBot)
* Add update-error-codes workflow (#3591) via Álvaro Brey (@AlvaroBrey)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#3597) via RevenueCat Git Bot (@RCGitBot)
* URL-encode offering IDs in `PaywallComponentsTemplatePreviewRecorder` (#3586) via JayShortway (@JayShortway)
* test(workflow): add test for trigger type mismatch in WorkflowNavigator (#3387) via Facundo Menzella (@facumenzella)

## 10.9.1
## RevenueCatUI SDK
### 🐞 Bugfixes
* fix(paywalls): clamp negative margins/padding to zero (#3559) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* build(deps): bump fastlane from 2.236.0 to 2.236.1 (#3588) via dependabot[bot] (@dependabot[bot])
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#3587) via RevenueCat Git Bot (@RCGitBot)
* Revives update-paywall-templates workflow (#3585) via JayShortway (@JayShortway)
* Add internal RulesEngine evaluate API surface (#3575) via Antonio Pallares (@ajpallares)
* Adopt generated PurchasesErrorCode (#3582) via Álvaro Brey (@AlvaroBrey)
* Inject workflows for multipage paywall preview in RC App (#3579) via Cesar de la Vega (@vegaro)
* Change multipage paywalls compiler flag to `@InternalRevenueCatAPI` `DangerousSetting` (#3573) via Cesar de la Vega (@vegaro)

## 10.9.0
## RevenueCat SDK
### ✨ New Features
* Log reward verification failure reason (#3535) via Pol Miro (@polmiro)
### 🐞 Bugfixes
* fix(test-store): don’t mention Play Store in error logs when the Test Store is used (#3538) via Rick (@rickvdl)
### Galaxy Store
#### ✨ New Features
* [Galaxy]: Add Samsung IAP billing permission to Galaxy manifest (#3539) via Will Taylor (@fire-at-will)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix paywall crash when a downloaded font file fails to load (#3568) via Toni Rico (@tonidero)
* Look for embedded paywall fonts in public/assets (#3571) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Fade the multipage paywall header during page transitions (#3525) via Cesar de la Vega (@vegaro)
* Wire workflows fetching and add cache persistence (#3508) via Cesar de la Vega (@vegaro)
* Remove workflow details fallback on 4xx errors (#3567) via Cesar de la Vega (@vegaro)
* Align paywall-rendering-validation density with iOS (#3577) via JayShortway (@JayShortway)
* Exclude rules-engine-internal from public sealed/data class detekt rules (#3581) via Antonio Pallares (@ajpallares)
* Add Danger check to discourage large PRs (#3543) via Toni Rico (@tonidero)
* Use the `log` operator to strengthen rules-engine fixtures (#3564) via Antonio Pallares (@ajpallares)
* build(deps): bump fastlane from 2.235.0 to 2.236.0 (#3570) via dependabot[bot] (@dependabot[bot])
* Add JSON Logic `log` operator (#3561) via Antonio Pallares (@ajpallares)
* Add JSON Logic iteration operators (`none`, `map`, `filter`, `reduce`) (#3553) via Antonio Pallares (@ajpallares)
* AdMob reward verification doc & test fixes (#3565) via Pol Miro (@polmiro)
* Clean up changelogs from workflows PRs (#3566) via Cesar de la Vega (@vegaro)
* AdMob reward verification (#3465) via Pol Miro (@polmiro)
* Remove workflows fallback on 4xx errors (#3562) via Cesar de la Vega (@vegaro)
* Wire workflow step lifecycle events in PaywallViewModel (#3487) via Cesar de la Vega (@vegaro)
* Replace workflows `forceStale` flag with a `forceRefresh` param (#3541) via Cesar de la Vega (@vegaro)
* Stale-while-revalidate for the workflow detail fetch (#3540) via Cesar de la Vega (@vegaro)
* Represent ±Infinity in test fixtures via test-only variables (#3556) via Antonio Pallares (@ajpallares)
* Fix `X ms is denormalized` crash in AmazonBillingTest (#3558) via Cesar de la Vega (@vegaro)
* Add JSON Logic min and max operators (#3552) via Antonio Pallares (@ajpallares)
* Remove test-galaxy CI job (#3549) via Will Taylor (@fire-at-will)
* Persist workflow detail envelopes for recovery when backend is down (#3537) via Cesar de la Vega (@vegaro)
* Add JSON Logic iteration operators (`some`, `all`) (#3551) via Antonio Pallares (@ajpallares)
* Migrate base RulesEngineInternal operator unit tests to JSON predicate fixtures (#3545) via Antonio Pallares (@ajpallares)
* Remove Samsung IAP SDK version warning log (#3546) via Will Taylor (@fire-at-will)
* Make PaywallViewModel dispatcher injectable to fix flaky tests (#3544) via Cesar de la Vega (@vegaro)

## 10.8.0
## RevenueCat SDK
### ✨ New Features
* Add presented offering context to custom paywall events (#3424) via Rick (@rickvdl)

### 🔄 Other Changes
* Fix 1px seam between sliding multipage paywall pages (#3526) via Cesar de la Vega (@vegaro)
* Add Workflows list endpoint (#3509) via Cesar de la Vega (@vegaro)
* refactor: extract Offering.presentedOfferingContext() helper and apply across SDK (#3513) via Rick (@rickvdl)
* Add JSON Logic string + array operators (#3485) via Antonio Pallares (@ajpallares)
* Add ForbiddenPublicSealedClass detekt rule (#3503) via Toni Rico (@tonidero)
* Update baseline profiles (#3519) via RevenueCat Git Bot (@RCGitBot)
* build(deps): bump fastlane-plugin-revenuecat_internal from `af7bb5c` to `ce6a7ef` (#3515) via dependabot[bot] (@dependabot[bot])
* Add JSON Logic comparison operators (<, <=, >, >=) (#3484) via Antonio Pallares (@ajpallares)
* Add JSON Logic arithmetic operators (+, -, *, /, %) (#3483) via Antonio Pallares (@ajpallares)
* Add WorkflowEvent model and backend serialization (#3486) via Cesar de la Vega (@vegaro)
* RulesEngine: add JSON Logic predicate evaluator (#3482) via Antonio Pallares (@ajpallares)
* Add :rules-engine-internal skeleton module (#3478) via Antonio Pallares (@ajpallares)

## 10.7.0
## RevenueCat SDK
### Galaxy Store
#### ✨ New Features
* [Galaxy Store]: Upgrade Samsung IAP SDK to version 6.5.2 + use Maven distribution (#3492) via Will Taylor (@fire-at-will)

### 🔄 Other Changes
* Add BuildConfig to RevenueCat to gate workflow prewarming (#3505) via Facundo Menzella (@facumenzella)
* Remove `workflow_trigger` interaction event (#3467) via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane from 2.234.0 to 2.235.0 (#3506) via dependabot[bot] (@dependabot[bot])
* [Galaxy Store]: Remove @Experimental annotations from Galaxy Module (#3494) via Will Taylor (@fire-at-will)
* Update baseline profiles (#3504) via RevenueCat Git Bot (@RCGitBot)

## 10.6.1
## RevenueCat SDK
### 🐞 Bugfixes
* Fix RTL layout issues in paywall components (#3493) via Tarek M. Ben Lechhab (@bilqisium)

### 🔄 Other Changes
* Rebuild workflow step states on color scheme change (#3419) via Cesar de la Vega (@vegaro)
* Update baseline profiles (#3490) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC] Update golden test files for backend integration tests (#3491) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC] Update golden test files for backend integration tests (#3479) via RevenueCat Git Bot (@RCGitBot)

## 10.6.0
## RevenueCat SDK
### 📦 Dependency Updates
* [RENOVATE] Update dependency gradle to v8.14.5 (#3459) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fix preload VideoComponent fallback override images (#3449) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Add `close_workflow` button action (#3453) via Cesar de la Vega (@vegaro)
* Pre-warm image cache for workflow step states (#3447) via Cesar de la Vega (@vegaro)
* Select blob source by priority and weighted random (#3458) via Toni Rico (@tonidero)
* [AUTOMATIC] Update golden test files for backend integration tests (#3473) via RevenueCat Git Bot (@RCGitBot)
* Clean up unreferenced topic files after successful remote-config refresh (#3439) via Toni Rico (@tonidero)
* Cache remote config response in memory with TTL and persist to disk (#3457) via Toni Rico (@tonidero)
* build(deps): bump fastlane from 2.233.1 to 2.234.0 (#3463) via dependabot[bot] (@dependabot[bot])
* Update codelabs links (#3460) via Jaewoong Eum (@skydoves)
* Add RemoteConfigManager and TopicFetcher (#3437) via Toni Rico (@tonidero)
* Add exit offers support to workflows (#3452) via Cesar de la Vega (@vegaro)
* Update baseline profiles (#3461) via RevenueCat Git Bot (@RCGitBot)
* Add network scaffolding for remote config endpoint (#3435) via Toni Rico (@tonidero)
* test: cover singleStepFallbackId == initialStepId edge case (#3445) via Facundo Menzella (@facumenzella)

## 10.5.0
## RevenueCat SDK
### 🐞 Bugfixes
* fix: url encode query prameters (#3451) via Jacob Rakidzich (@JZDesign)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix: dismiss was called before onPurchaseComplete callback invocation (#3353) via Jacob Rakidzich (@JZDesign)
### Paywallv2
#### ✨ New Features
* feat: Allow disabling of automatic font scaling (#3438) via Jacob Rakidzich (@JZDesign)

### 🔄 Other Changes
* Propagate default package across workflow steps (#3431) via Cesar de la Vega (@vegaro)
* Extract `PaywallComponentsImagePreDownloader` (#3448) via Cesar de la Vega (@vegaro)
* Simplify `WorkflowTransitionState` with explicit from/to step fields (#3441) via Cesar de la Vega (@vegaro)

## 10.4.0
## RevenueCat SDK
### ✨ New Features
* Add optional support for setting obfuscated account id to product changes (#3428) via Mark Villacampa (@MarkVillacampa)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fix paywall layout direction for RTL locale overrides (PWENG-39) (#3425) via Monika Mateska (@MonikaMateska)
* Apply ripple shape clip on a sibling Box to avoid clipping content (#3395) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Add slide transition to workflow paywalls (#3418) via Cesar de la Vega (@vegaro)
* Workflow state & ViewModel infrastructure (#3416) via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane-plugin-revenuecat_internal from `21e02ec` to `af7bb5c` (#3442) via dependabot[bot] (@dependabot[bot])
* Abstract workflow page transition animation behind sealed class  (#3430) via Cesar de la Vega (@vegaro)
* Add `single_step_fallback_id` field to `PublishedWorkflow` (#3436) via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane-plugin-revenuecat_internal from `2d11430` to `21e02ec` (#3429) via dependabot[bot] (@dependabot[bot])
* Generalize `PaywallComponentsScaffold` for workflow reuse (#3417) via Cesar de la Vega (@vegaro)
* perf: pre-warm workflow paywall step states off-thread (#3420) via Cesar de la Vega (@vegaro)
* Update baseline profiles (#3427) via RevenueCat Git Bot (@RCGitBot)
* build(deps): bump fastlane-plugin-revenuecat_internal from `d24ab26` to `2d11430` (#3426) via dependabot[bot] (@dependabot[bot])
* Replace unauthenticated SDKMAN install with SHA-pinned orb command (#3407) via Rick (@rickvdl)
* Auto load paywall in paywall tester via local.properties (#3405) via Cesar de la Vega (@vegaro)

## 10.3.1
## RevenueCat SDK
### 🐞 Bugfixes
* Fix component paywall crash with root vertical overflow (#3404) via Monika Mateska (@MonikaMateska)

### 🔄 Other Changes
* refactor: extract shared PaywallComponentsScaffold for reuse across paywall variants (#3408) via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane from 2.233.0 to 2.233.1 (#3406) via dependabot[bot] (@dependabot[bot])

## 10.3.0
## RevenueCat SDK
### ✨ New Features
* Unified StoreReplacementMode API (#3234) via Will Taylor (@fire-at-will)
* Add placement and targeting context to paywall events (#3253) via Dan Pannasch (@dpannasch)
### 🐞 Bugfixes
* Fix null Placements when offering_ids_by_placement is absent (#3254) via Dan Pannasch (@dpannasch)

### 🔄 Other Changes
* Wire multipage workflow navigation into PaywallViewModel (#3381) via Cesar de la Vega (@vegaro)
* Add `triggerType` to `WorkflowTrigger` (#3393) via Cesar de la Vega (@vegaro)
* Extract private function `NavigateTo.toPaywallAction` (#3392) via Cesar de la Vega (@vegaro)
* Bump revenucatui-tests gradle cache key (#3391) via Toni Rico (@tonidero)
* Create `WorkflowTriggerType` and `WorkflowTriggerActionType` (#3386) via Cesar de la Vega (@vegaro)
* Update baseline profiles (#3390) via RevenueCat Git Bot (@RCGitBot)
* Plumb `componentId` through buttons on workflow interactions (#3380) via Cesar de la Vega (@vegaro)
* Add `ButtonComponent.Action.Workflow` (#3385) via Cesar de la Vega (@vegaro)
* Add `componentId` to `ButtonCoomponentStyle` (#3384) via Cesar de la Vega (@vegaro)
* Migrate all suspendCoroutine usages to suspendCancellableCoroutine (#3365) via Jaewoong Eum (@skydoves)
* Add `WorkflowNavigator` for multipage workflow step navigation (#3379) via Cesar de la Vega (@vegaro)
* build(deps): bump fastlane-plugin-revenuecat_internal from `b822f01` to `d24ab26` (#3383) via dependabot[bot] (@dependabot[bot])
* Add `id` field to `ButtonComponent` (#3377) via Cesar de la Vega (@vegaro)
* Add CI workflows for generating Baseline Profiles (#3372) via Jaewoong Eum (@skydoves)
* add min sdk level for paywalls and customer center (#2465) via Muhammad-Sharif Moustafa (@mshmoustafa)

## 10.2.1
## RevenueCat SDK
### 🐞 Bugfixes
* fix: move Google BillingClient connection off the main thread (#3369) via Toni Rico (@tonidero)
* [EXTERNAL] fix(google): guard showInAppMessages against BillingClient runtime crashes (#3367) by @matteinn (#3368) via Monika Mateska (@MonikaMateska)

### 🔄 Other Changes
* Add Workflows network layer (#3300) via Cesar de la Vega (@vegaro)
* Fix `revenuecat.useWorkflowsEndpoint` compiler flag (#3374) via Cesar de la Vega (@vegaro)
* Create paywall from workflow response. Add `USE_WORKFLOWS_ENDPOINT` BuildConfig (#3350) via Cesar de la Vega (@vegaro)
* Refactor: Remove unnecessary lint suppressions (#3373) via cursor[bot] (@cursor[bot])
* Bump fastlane-plugin-revenuecat_internal from `a1eed48` to `b822f01` (#3371) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.232.2 to 2.233.0 (#3370) via dependabot[bot] (@dependabot[bot])
* Attempt to fix `AssertionError` "ms is denormalized" in `QueryPurchasesUseCaseTest` (#3361) via Cesar de la Vega (@vegaro)
* Update baseline profiles (#3296) via Jaewoong Eum (@skydoves)
* fix: reduce precision for flaky HeaderDirectHeroImage snapshot (#3362) via Cesar de la Vega (@vegaro)
* Fix test failures reported twice (#3360) via Cesar de la Vega (@vegaro)
* refactor: extract `updateStateFromOffering` in `PaywallViewModel` (#3359) via Cesar de la Vega (@vegaro)
* [Fix] Include parent tabs component_name in tab-control switch interaction events (#3358) via Monika Mateska (@MonikaMateska)
* Refactor: Remove unnecessary lint suppressions (#3348) via cursor[bot] (@cursor[bot])
* fix: always upload CI test results even when tests fail (#3357) via Cesar de la Vega (@vegaro)
* refactor: extract `RevenueCatDialogScaffold` (#3355) via Cesar de la Vega (@vegaro)
* Fix Slack notifications for nightly integration tests (#3354) via Toni Rico (@tonidero)
* UI events for paywall component interactions (#3287) via Monika Mateska (@MonikaMateska)
* Bump fastlane-plugin-revenuecat_internal from `20911d1` to `a1eed48` (#3351) via dependabot[bot] (@dependabot[bot])

## 10.2.0
## RevenueCat SDK
### ✨ New Features
* feat(ads): add possibility to update fullscreen content callback (#3325) via Peter Porfy (@peterporfy)
* feat(ads): placement override at show time (#3318) via Peter Porfy (@peterporfy)
### 🐞 Bugfixes
* fix(customer-center): prefer active entitlement when decorating subsc… (#3313) via Guilherme (@GuilhermeMota93)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* Add new HeaderComponent (#3290) via Cesar de la Vega (@vegaro)

## 10.1.2
## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix paywall crash when cached font files are evicted (#3341) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Cleaner Offerings list in Paywall tester (#3319) via Cesar de la Vega (@vegaro)
* Add 9.29.1 hotfix release to changelog (#3340) via Cesar de la Vega (@vegaro)

## 10.1.1
## RevenueCat SDK
### 🐞 Bugfixes
* [Galaxy]: Cache already acknowledged purchase tokens (#3333) via Will Taylor (@fire-at-will)

### 🔄 Other Changes
* Refactor: Remove unnecessary lint suppressions (#3331) via cursor[bot] (@cursor[bot])
* Refactor: Remove unnecessary lint suppressions (#3330) via cursor[bot] (@cursor[bot])
* Refactor: Remove unnecessary lint suppressions (#3323) via cursor[bot] (@cursor[bot])
* Bump fastlane-plugin-revenuecat_internal from `894bb1b` to `20911d1` (#3334) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `ceecf91` to `894bb1b` (#3326) via dependabot[bot] (@dependabot[bot])

## 10.1.0
## RevenueCat SDK
### ✨ New Features
* [Galaxy]: Support OTP Purchases (#3267) via Will Taylor (@fire-at-will)

### 🔄 Other Changes
* Match iOS casing for Test Store purchase button labels (#3314) via Antonio Pallares (@ajpallares)
* Update CODEOWNERS default owner to @RevenueCat/sdk (#3322) via Antonio Pallares (@ajpallares)
* Add pull to refresh to Paywall in paywall tester (#3316) via Cesar de la Vega (@vegaro)
* Refactor: Remove unnecessary lint suppressions (#3317) via cursor[bot] (@cursor[bot])

## 10.0.2
## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* PW-1178 | Support package-level visibility via visible property and overrides (#3279) via Facundo Menzella (@facumenzella)

## 10.0.1
### 🔄 Other Changes
* [EXTERNAL] Allow the use of Test Store in release builds using the uiPreview dangerous setting for the RC Mobile app (#3307) via @bcapps (#3308) via Antonio Pallares (@ajpallares)
* Refresh paywall from screen in paywall tester (#3305) via Cesar de la Vega (@vegaro)
* Bump addressable from 2.8.8 to 2.9.0 (#3304) via dependabot[bot] (@dependabot[bot])

## 10.0.0
## RevenueCat SDK
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrect as consumables, RevenueCat will consume these purchases. This means that customers won't be able to restore them from version 10.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions. Please see more information in our [docs](https://www.revenuecat.com/docs/known-store-issues/play-billing-library/restore-consumable-purchases-bc8)

### 💥 Breaking Changes
This release updates to Billing Library 8.3.0 with min SDK supported of Android 6 (API 23), previously min was 21. It also removes a previous workaround used to be able to restore consumed one time products which is not available anymore.

* Update to Billing Library 8.3.0 (#3256) via Toni Rico (@tonidero)
* Revert AIDL workaround for consumed consumables (#3255) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Bump fastlane-plugin-revenuecat_internal from `6289be1` to `ceecf91` (#3301) via dependabot[bot] (@dependabot[bot])
* Increase targetSdkVersion to 36 (#2446) via Toni Rico (@tonidero)
* [AUTOMATIC] Update golden test files for backend integration tests (#3302) via RevenueCat Git Bot (@RCGitBot)
* Bump fastlane-plugin-revenuecat_internal from `5d6e93f` to `6289be1` (#3299) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `f11fe40` to `5d6e93f` (#3294) via dependabot[bot] (@dependabot[bot])

## 9.29.1
## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* PW-1178 | Support package-level visibility via visible property and overrides (#3279) via Facundo Menzella (@facumenzella)

## 9.29.0
## RevenueCat SDK
### ✨ New Features
* Use Amazon deep link for Amazon subscription management (#3291) via Cesar de la Vega (@vegaro)
* Introduce purchases codegen package (#3163) via Jaewoong Eum (@skydoves)
### 🐞 Bugfixes
* Fix Test Store Purchase dialog not cancelling purchase on outside tap (#3289) via Antonio Pallares (@ajpallares)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fix mixed currencies in paywall price variables (PW-133) (#3119) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Add docs for the codegen plugin (#3288) via Jaewoong Eum (@skydoves)
* Run integration tests against all backend environments (#3278) via Toni Rico (@tonidero)
* Use merge queue for release PR merging (#3281) via Antonio Pallares (@ajpallares)
* ci: warn when pre-built material-icons are imported in :ui:revenuecatui (#3282) via Facundo Menzella (@facumenzella)

## 9.28.1
## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix: Crash on fallback paywall due to missing dependency  (#3283) via Jacob Rakidzich (@JZDesign)
### Paywallv2
#### 🐞 Bugfixes
* PW-1152 Fix PaywallDialog dismissal after first toggle interaction (#3277) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* feat: configure API keys and test variables via local.properties (#3271) via Toni Rico (@tonidero)

## 9.28.0
## RevenueCat SDK
### 🐞 Bugfixes
* [EXTERNAL] fix: ensure activity is attached before showing in-app messages (#3274) contributed by @matteinn (#3275) via Toni Rico (@tonidero)
* Ensure MediaPlayer has dedicated thread owner that is not the main thread (#3148) via Jacob Rakidzich (@JZDesign)
* Fix heartbeat monitor and Slack notifications for nightly integration tests (#3259) via Rick (@rickvdl)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* Feat: Restore gating in paywalls UI (#3171) via Jacob Rakidzich (@JZDesign)

### 🔄 Other Changes
* security: pin GitHub Actions to SHA hashes (#3272) via Alfonso Embid-Desmet (@alfondotnet)
* Bump activesupport from 8.0.2 to 8.0.4.1 (#3270) via dependabot[bot] (@dependabot[bot])
* Merge release PR after deploy (#3269) via Antonio Pallares (@ajpallares)
* Require PR approval before release tagging (#3268) via Antonio Pallares (@ajpallares)
* Bump json from 2.18.1 to 2.19.2 (#3261) via dependabot[bot] (@dependabot[bot])
* feat(ads): update admob sample app (#3264) via Peter Porfy (@peterporfy)
* feat(ads): add vanilla-ad-tracker-sample (#3263) via Peter Porfy (@peterporfy)
* [Purchase Tester]: Persist appUserId on login screen across app launches (#3266) via Will Taylor (@fire-at-will)

## 9.27.0
## RevenueCat SDK
### ✨ New Features
* Add onPromotionalOfferSuccess to CustomerCenterListener (#3185) via Cesar de la Vega (@vegaro)
### 🐞 Bugfixes
* Set null as a default value for transitionType of the carousel component (#3245) via Monika Mateska (@MonikaMateska)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Offer variables fall back to product values when no discount phase (#3087) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* fix(ads): remove mrec ad format (#3243) via Peter Porfy (@peterporfy)
* Fix flaky PurchasesFallbackURLTest (#3250) via Toni Rico (@tonidero)
* Bump fastlane-plugin-revenuecat_internal from `3e8c384` to `9a6911b` (#3251) via dependabot[bot] (@dependabot[bot])

## 9.26.1
## RevenueCatUI SDK
### Customer Center
#### 🐞 Bugfixes
* CC-628: Refresh Customer Center after returning from manage subscriptions (#3152) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Remove experimental annotation from trackCustomPaywallImpression (#3241) via Rick (@rickvdl)

## 9.26.0
## RevenueCat SDK
### 🐞 Bugfixes
* Fix & Standardize Galaxy Date Parsing Edge Cases (#3216) via Will Taylor (@fire-at-will)
* Fix addSuccessfullyPostedToken for new purchases in PostPendingTransactionsHelper (#3239) via Facundo Menzella (@facumenzella)
* [Galaxy]: Fix race condition when fetching Galaxy products (#3213) via Will Taylor (@fire-at-will)
* Fixes double padding in PaywallActivity on Android 15+ when `edgeToEdge` parameter is false (#3227) via Cesar de la Vega (@vegaro)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix bold text not rendering in Markdown lists (#3228) via Cesar de la Vega (@vegaro)
* Fix: Clear in-memory offerings cache on locale override to prevent stale paywall data (#3225) via Antonio Pallares (@ajpallares)
### Paywallv2
#### ✨ New Features
* Feature: Update default paywall (#3133) via Jacob Rakidzich (@JZDesign)
#### 🐞 Bugfixes
* Fix V2 paywall safe area in landscape mode (#3221) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Run integration tests on all branches (#3242) via Toni Rico (@tonidero)
* Migrate Firebase Test Lab jobs to CircleCI emulators (#3238) via Toni Rico (@tonidero)
* Run metalava on galaxy module in test-galaxy job (#3235) via Will Taylor (@fire-at-will)
* Add offering_id to custom paywall impression event (#3230) via Rick (@rickvdl)
* Cache isAutoRenewing to detect subscription changes without syncPurchases (#3198) via Facundo Menzella (@facumenzella)
* Bump fastlane-plugin-revenuecat_internal from `e146447` to `3e8c384` (#3233) via dependabot[bot] (@dependabot[bot])

## 9.25.0
## RevenueCat SDK
### ✨ New Features
* Expose trackCustomPaywallImpression as experimental public API (#3199) via Rick (@rickvdl)

### 🔄 Other Changes
* [EXTERNAL] Migrate deprecated kotlinOptions to compilerOptions (#3219) contributed by @AlexanderTalledo (#3223) via Toni Rico (@tonidero)

## 9.24.0
## RevenueCat SDK
### ✨ New Features
* [EXPERIMENTAL]: Beta Galaxy Store Support (#2903) via Will Taylor (@fire-at-will)
### 🐞 Bugfixes
* Skip installation on GCP CLI in run-firebase-test (#3218) via Will Taylor (@fire-at-will)
* Fix reduced timeouts being used for HTTP requests when a proxy URL is configured (#3188) via Rick (@rickvdl)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix missing ripple effect in View-based paywall wrappers (#3206) via Toni Rico (@tonidero)
### Paywallv2
#### ✨ New Features
* Rules v0 Integration branch (#3117) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [Galaxy]: Add promotionEligibilities comment (#3214) via Will Taylor (@fire-at-will)
* [EXTERNAL] Migrate deprecated buildDir to layout API (#3202) contributed by @AlexanderTalledo (#3212) via Toni Rico (@tonidero)
* Remove automatic Claude code review workflow (#3211) via Cesar de la Vega (@vegaro)
* Remove unused convention plugin (#3195) via Toni Rico (@tonidero)
* [EXTERNAL] Integrate convention plugins into Version Catalogs (#3181) contributed by @AlexanderTalledo (#3194) via Toni Rico (@tonidero)
* [EXTERNAL] Migrate androidx cardview dependency to version catalogs (#3192) contributed by @AlenxanderTalledo (#3193) via Toni Rico (@tonidero)
* Improve AdMob adapter test coverage (#3204) via Pol Miro (@polmiro)
* Bump fastlane-plugin-revenuecat_internal from `f5c099b` to `e146447` (#3197) via dependabot[bot] (@dependabot[bot])
* Fix integration tests (#3196) via Toni Rico (@tonidero)

## 9.23.1
## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fix default value for `productChangeConfig` (#3153) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Add elapsed_millis to FLUSH_COMPLETED debug event (#3184) via Toni Rico (@tonidero)
* Add priority flush with rate limiting and queuing (#3179) via Rick (@rickvdl)
* Bypass billing in preview mode (#3162) via Monika Mateska (@MonikaMateska)

## 9.23.0
## RevenueCat SDK
### ✨ New Features
* [CIA-5346] Appstack integration to android sdk (#3150) via Damian Rubio (@DamianRubio)
* Create `PaywallPurchaseContext` to `PurchaseLogic` for product changes and offers (#3129) via Cesar de la Vega (@vegaro)
* [EXTERNAL] feat: introduce awaitCanMakePayments (#3136) contributed by @TheRogue76 (#3141) via Toni Rico (@tonidero)
### 🐞 Bugfixes
* Fix missing uiPreviewMode mock in integration test (#3164) via Rick (@rickvdl)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix: Low res video only on first paywall view (#3120) via Jacob Rakidzich (@JZDesign)
### Customer Center
#### 🐞 Bugfixes
* Fix cancellation URI in Customer Center (#3151) via Cesar de la Vega (@vegaro)
### Paywallv2
#### 🐞 Bugfixes
* Fix PaywallResult.Cancelled for successful MY_APP purchases (#3138) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Add internal trackCustomPaywallImpression method (#3167) via Rick (@rickvdl)
* Bump fastlane-plugin-revenuecat_internal from `8cd957f` to `f5c099b` (#3176) via dependabot[bot] (@dependabot[bot])
* Update sdks-common-config orb to 3.13.0 (#3173) via Antonio Pallares (@ajpallares)
* Add FLUSH_COMPLETED and FLUSH_SKIPPED_NO_EVENTS debug events (#3166) via Toni Rico (@tonidero)
* Add `paywall_tester_track` parameter to `manual-paywall-tester-release` (#3169) via Cesar de la Vega (@vegaro)
* Return mock CustomerInfo in preview mode (#3161) via Monika Mateska (@MonikaMateska)
* Disable attribution, diagnostics, and caching in preview mode (#3160) via Monika Mateska (@MonikaMateska)
* Add X-UI-Preview-Mode header to HTTP requests in preview mode (#3159) via Monika Mateska (@MonikaMateska)
* Paywall Tester - Helper to clear paywall file cache (#3154) via Jacob Rakidzich (@JZDesign)
* Use fixed user ID and block login/logout in preview mode (#3158) via Monika Mateska (@MonikaMateska)
* Bump fastlane-plugin-revenuecat_internal from `afc9219` to `ea6276c` (#3122) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.232.1 to 2.232.2 (#3155) via dependabot[bot] (@dependabot[bot])
* Add uiPreviewMode flag to DangerousSettings (#3144) via Monika Mateska (@MonikaMateska)

## 9.22.2
## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Gracefully handle orphan `text_lid` instead of falling back to legacy paywall (#3101) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Add PR labels to AGENTS.md (#3139) via Toni Rico (@tonidero)
* Pass custom PurchaseLogic to PaywallActivityLauncher in RCTTester (#3137) via Toni Rico (@tonidero)
* Add .claude/ to .gitignore and guardrails to AGENTS.md (#3123) via Facundo Menzella (@facumenzella)

## 9.22.1
## RevenueCat SDK
### 🐞 Bugfixes
* Fix PaywallActivity not dismissing after purchase/restore with MY_APP (#3124) via Toni Rico (@tonidero)
### 📦 Dependency Updates
* [RENOVATE] Update dependency com.google.android.gms:play-services-ads to v23.6.0 (#3125) via RevenueCat Git Bot (@RCGitBot)

### 🔄 Other Changes
* Avoids consuming purchases by default (#3003) via JayShortway (@JayShortway)
* Bump nokogiri from 1.19.0 to 1.19.1 (#3121) via dependabot[bot] (@dependabot[bot])
* Add CI lane to publish RCT Tester to internal Google Play testing track (#3116) via Rick (@rickvdl)
* [AUTOMATIC] Update golden test files for backend integration tests (#3118) via RevenueCat Git Bot (@RCGitBot)
* Capture AdMob responseInfo at load time in ad callbacks (#3115) via Pol Miro (@polmiro)
* [AUTOMATIC] Update golden test files for backend integration tests (#3114) via RevenueCat Git Bot (@RCGitBot)
* Fix deployment of bc7 library flavors (#3107) via Toni Rico (@tonidero)
* Adjust tracker entrypoints (#3105) via Pol Miro (@polmiro)
* Enable Renovate for google-mobile-ads (play-services-ads) (#3103) via Pol Miro (@polmiro)

## 9.22.0
## RevenueCat SDK
### ✨ New Features
* Add PurchaseLogic support to PaywallView (#3099) via Rick (@rickvdl)

### 🔄 Other Changes
* Add debugEventListener to track internal SDK debug events (#3100) via Toni Rico (@tonidero)
* Add AdMob adapter library with example app (#3097) via Pol Miro (@polmiro)
* RCT Tester app: Implement purchase logic for communicating with billing client directly (#3094) via Rick (@rickvdl)
* Add explicit public visibility modifiers to API declarations (#3088) via Jaewoong Eum (@skydoves)
* Bump fastlane-plugin-revenuecat_internal from `e6454e3` to `afc9219` (#3098) via dependabot[bot] (@dependabot[bot])
* RCT Tester app: Properly handle purchasesAreCompletedBy myApp by acknowledging purchases through billing client (#3093) via Rick (@rickvdl)
* RCT Tester app: Add initial app (#3083) via Rick (@rickvdl)
* [EXPERIMENTAL] Support `PaywallListener` and `PurchaseLogic` when using PaywallActivity (#3084) via Toni Rico (@tonidero)
* Bump faraday from 1.10.4 to 1.10.5 (#3095) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.232.0 to 2.232.1 (#3089) via dependabot[bot] (@dependabot[bot])
* Add CLAUDE.md and AGENTS.md (#3082) via Cesar de la Vega (@vegaro)

## 9.21.0
## RevenueCat SDK
### 🐞 Bugfixes
* Send `PresentedOfferingContext` info when `PurchasesAreCompletedBy.MY_APP` and using paywalls (#3078) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* Add customVariables support to all PaywallActivityLauncher methods and PaywallView (#3075) via Facundo Menzella (@facumenzella)
* Add support for promotional offers in paywalls (#3063) via Cesar de la Vega (@vegaro)
* Add support for product changes in paywalls (#3062) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Bump fastlane from 2.231.1 to 2.232.0 (#3080) via dependabot[bot] (@dependabot[bot])

## 9.20.2
## RevenueCatUI SDK
### Customer Center
#### 🐞 Bugfixes
* CC-628: Refresh Customer Center UI after subscription cancellation (#3061) via Facundo Menzella (@facumenzella)
### Paywallv2
#### 🐞 Bugfixes
* Improve carousel performance with videos (#3070) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Make networkName nullable in ad event data types (#3076) via Pol Miro (@polmiro)
* Remove networkName from AdFailedToLoad event (#3074) via Pol Miro (@polmiro)

## 9.20.1
## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Video's fallback image has double border (#3071) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Rename `MultipleIntroOffers` override to `MultiplePhaseOffers` (#3069) via Cesar de la Vega (@vegaro)
* Add LeakCanary (#3068) via Rick (@rickvdl)
* Avoid posting stored metadata in pending transactions (#3065) via Toni Rico (@tonidero)
* [AUTOMATIC] Update golden test files for backend integration tests (#3066) via RevenueCat Git Bot (@RCGitBot)

## 9.20.0
## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* Add custom variables support for v2 paywalls (#3020) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* [AUTOMATIC] Update golden test files for backend integration tests (#3060) via RevenueCat Git Bot (@RCGitBot)
* Add loading placeholder for the customer center (#3053) via Jaewoong Eum (@skydoves)

## 9.19.4
### 🔄 Other Changes
* Add internal API to debug tracked events (#3054) via Toni Rico (@tonidero)
* [ADS-1] feat: add ad_format to AdTracker events (#3050) via Peter Porfy (@peterporfy)

## 9.19.3
## RevenueCat SDK
### 📦 Dependency Updates
* [RENOVATE] Update dependency gradle to v8.14.4 (#3048) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fix gradient overlay to cover full viewport instead of image bounds (#3017) via Facundo Menzella (@facumenzella)
* [MON-1823] Fix paywall price variables not showing on initial load (#3044) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Add `payload_version` to POST /receipt (#3045) via Toni Rico (@tonidero)

## 9.19.2
## RevenueCat SDK
### 🐞 Bugfixes
* Make sure countdown component works when there's no package context (#3036) via Cesar de la Vega (@vegaro)
* Fix paywall data misattributions (#3032) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Add `sdk_originated` to POST /receipt (#3034) via Toni Rico (@tonidero)
* Finish activities instead of crashing when not launched through SDK (#3040) via Antonio Pallares (@ajpallares)
* Bump fastlane from 2.231.0 to 2.231.1 (#3035) via dependabot[bot] (@dependabot[bot])
* Update CLAUDE code review workflow reference (#3030) via Cesar de la Vega (@vegaro)
* Bump fastlane from 2.230.0 to 2.231.0 (#3028) via dependabot[bot] (@dependabot[bot])
* Ignore new headers in golden backend test snapshots (#3029) via Toni Rico (@tonidero)
* Add Claude Code GitHub Workflow (#3011) via Cesar de la Vega (@vegaro)
* Send `paywall_id` in paywall events (#3018) via Toni Rico (@tonidero)
* Add retry mechanism to purchases integration tests (#3024) via Toni Rico (@tonidero)

## 9.19.1
## RevenueCat SDK
### 🐞 Bugfixes
* Fixes incorrect lifecycle transitions in `CompatComposeView` (#3006) via JayShortway (@JayShortway)
* Fixes `showInAppMessages` NPE when the Activity has no content View (#3004) via JayShortway (@JayShortway)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Synchronize `cacheDirectory` lazy property to fix `NullPointerException` on `UnsafeLazyImpl`  (#3019) via Cesar de la Vega (@vegaro)
### Customer Center
#### 🐞 Bugfixes
* Simplify determining paid price in Customer Center (#2600) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Improve accuracy of transactions origin Part 6: Cleanup, Do not cache user id (#3012) via Toni Rico (@tonidero)
* Properly cleanup new shared preferences files between tests (#3016) via Toni Rico (@tonidero)
* [AUTOMATIC] Update golden test files for backend integration tests (#3015) via RevenueCat Git Bot (@RCGitBot)
* Improve accuracy of transactions origin Part 5: Cleanup (#3002) via Toni Rico (@tonidero)
* Improve accuracy of transactions origin Part 4: Post remaining transaction metadata when syncing purchases (#2993) via Toni Rico (@tonidero)
* Improve accuracy of transactions origin Part 3: Merge cached data when posting receipts + Cache amazon data (#2989) via Toni Rico (@tonidero)
* Improve accuracy of transactions origin Part 2: Store transaction metadata (#2988) via Toni Rico (@tonidero)
* Improve accuracy of transactions origin Part 1: Refactor to allow caching transaction metadata (#2987) via Toni Rico (@tonidero)
* [AUTOMATIC] Update golden test files for backend integration tests (#3010) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC] Update golden test files for backend integration tests (#3008) via RevenueCat Git Bot (@RCGitBot)
* Track exit offers (#2975) via Cesar de la Vega (@vegaro)

## 9.19.0
## RevenueCat SDK
### ✨ New Features
* Add Solar Engine integration support (#2994) via Lim Hoang (@limdauto)

### 🔄 Other Changes
* Incrase firebase tests timeout (#2997) via Toni Rico (@tonidero)
* [AUTOMATIC] Update golden test files for backend integration tests (#2998) via RevenueCat Git Bot (@RCGitBot)

## 9.18.1
## RevenueCat SDK
### 📦 Dependency Updates
* [RENOVATE] Update dependency gradle to v8.14.3 (#2977) via RevenueCat Git Bot (@RCGitBot)

### 🔄 Other Changes
* Bump uri from 1.0.3 to 1.0.4 (#2984) via dependabot[bot] (@dependabot[bot])
* [AUTOMATIC] Update golden test files for backend integration tests (#2985) via RevenueCat Git Bot (@RCGitBot)
* Add better error message when opening SimulatedStoreErrorDialogActivity from non-supported sources (#2980) via Toni Rico (@tonidero)
* [AUTOMATIC] Update golden test files for backend integration tests (#2978) via RevenueCat Git Bot (@RCGitBot)
* Bump fastlane-plugin-revenuecat_internal from `76a3a08` to `e6454e3` (#2976) via dependabot[bot] (@dependabot[bot])
* Improve error messages when displaying `CustomerCenterActivity` or `PaywallActivity` from other sources (#2974) via Toni Rico (@tonidero)
* Fix SDK size testing app version (#2973) via Toni Rico (@tonidero)
* Add size testing app and related CI tasks (#2956) via Toni Rico (@tonidero)

## 9.18.0
## RevenueCatUI SDK
### 🐞 Bugfixes
* Retry creation of font folder (#2965) via Cesar de la Vega (@vegaro)
### Paywallv2
#### ✨ New Features
* Add exit offers support to PaywallActivity and PaywallDialog (#2938) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Improve event tracking reliability (#2968) via Toni Rico (@tonidero)
* Use @ExperimentalPreviewRevenueCatPurchasesAPI for non subscription tracking API (#2962) via Pol Miro (@polmiro)

## 9.17.1
## RevenueCat SDK
### 🐞 Bugfixes
* Remove deprecated API usage (#2957) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fix crash when context.cacheDir is null in FontLoader (#2961) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Bump fastlane from 2.229.1 to 2.230.0 (#2951) via dependabot[bot] (@dependabot[bot])

## 9.17.0
## RevenueCat SDK
### ✨ New Features
* Adds `setAppsFlyerConversionData` to conveniently track AppsFlyer conversion data (#2931) via JayShortway (@JayShortway)
### 🐞 Bugfixes
* Make close() method also clear the shared instance of the SDK (#2940) via Toni Rico (@tonidero)
* Fix purchase callback not firing for DEFERRED product changes with baePlanId in oldProductId (#2937) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* [AUTOMATIC] Update golden test files for backend integration tests (#2949) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC] Update golden test files for backend integration tests (#2944) via RevenueCat Git Bot (@RCGitBot)
* Adds `.kotlin` to `.gitignore` (#2941) via JayShortway (@JayShortway)
* Dont use reflection to instantiate AmazonOfferingParser (#2934) via Will Taylor (@fire-at-will)

## 9.16.0

### 🔄 Other Changes
* Add AIDL to query purchase history inapp products (#2872) via Toni Rico (@tonidero)

## 9.15.5
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### 📦 Dependency Updates
* [RENOVATE] Update build-dependencies to v8.13.2 (#2929) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix `IllegalStateException`: No `ViewModelStoreOwner` was provided via `LocalViewModelStoreOwner` in `CompatComposeView` (#2912) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Change AdFailedToLoad mediatorErrorCode type from Long to Int (#2924) via Pol Miro (@polmiro)
* Change paywall preview recorder name template (#2923) via Toni Rico (@tonidero)
* Don't use reflection to instantiate AmazonDeviceIdentifiersFetcher (#2919) via Will Taylor (@fire-at-will)

## 9.15.4
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fix custom schemes on paywall purchase buttons (#2914) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Bump fastlane-plugin-revenuecat_internal from `efca663` to `76a3a08` (#2915) via dependabot[bot] (@dependabot[bot])

## 9.15.3
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### 🐞 Bugfixes
* Fix missing events tracking by removing delay to flush when backgrounding app (#2907) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Update Golden File for Galaxy Store (#2902) via Will Taylor (@fire-at-will)
* Improve log message for no products of specific store in any offerings (#2897) via Antonio Pallares (@ajpallares)

## 9.15.2
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fix exception when buttons are hidden (#2889) via Cesar de la Vega (@vegaro)
* Fixes `ConcurrentModificationException` in `FontLoader` (#2885) via JayShortway (@JayShortway)

### 🔄 Other Changes
* Add extra non subscription events (#2892) via Toni Rico (@tonidero)
* Show redacted Test Api key in alert when detected in Release build (#2891) via Antonio Pallares (@ajpallares)
* Remove data binding purchase tester + Update AGP (#2887) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2828) via RevenueCat Git Bot (@RCGitBot)
* Remove unused `BuildConfig. ENABLE_VIDEO_COMPONENT ` (#2884) via Toni Rico (@tonidero)
* Configure build logic and restructure gradle files (#2827) via Jaewoong Eum (@skydoves)

## 9.15.1
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix ANR when initializing FontLoader (#2819) via Cesar de la Vega (@vegaro)
### Paywallv2
#### 🐞 Bugfixes
* Fix `Template7CustomPackagesTestData` (#2875) via Cesar de la Vega (@vegaro)
* Fix predownloading of fonts if first offering doesn't have paywall components (#2873) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Extract parameters for non paid revenue tracking API to use objects (#2871) via Toni Rico (@tonidero)
* Bump fastlane from 2.229.0 to 2.229.1 (#2869) via dependabot[bot] (@dependabot[bot])

## 9.15.0
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### 🐞 Bugfixes
* Restore Purchases config automatically in CustomerCenter (#2867) via Facundo Menzella (@facumenzella)
* Handle error reading `errorStream` in some devices (#2865) via Toni Rico (@tonidero)
* [MON-1122] Revert variable rounding logic to not round up (#2857) via Pol Piella Abadia (@polpielladev)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Select default package on Sheet dismissal (#2861) via Cesar de la Vega (@vegaro)
### Customer Center
#### ✨ New Features
* CC-581 | Allow for support ticket creation (#2810) via Rosie Watson (@RosieWatson)

### 🔄 Other Changes
* Bump fastlane-plugin-revenuecat_internal from `7328ea7` to `efca663` (#2864) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.228.0 to 2.229.0 (#2863) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `083ced9` to `7328ea7` (#2862) via dependabot[bot] (@dependabot[bot])
* Runs plugin actions from correct directory (#2858) via JayShortway (@JayShortway)
* Flush multiple event batches (#2842) via Toni Rico (@tonidero)
* Add file size limit to events tracking files (#2841) via Toni Rico (@tonidero)
* Make events manager be supported in Android < 24 (#2854) via Toni Rico (@tonidero)
* Add non paid revenue reporting infra (#2728) via Toni Rico (@tonidero)
* Fix backend integration tests (#2860) via Toni Rico (@tonidero)
* Track `connection_error_reason` property in diagnostics (#2855) via Toni Rico (@tonidero)
* Uses some git+GitHub lanes from Fastlane plugin (#2856) via JayShortway (@JayShortway)
* Add client side timeout logic for endpoints that support fallback URLs (#2807) via Toni Rico (@tonidero)
* [EXTERNAL] Fix deprecation warnings in examples module (#2852) contributed by @gojoel (#2853) via Toni Rico (@tonidero)
* Bump fastlane-plugin-revenuecat_internal from `9f78bb9` to `083ced9` (#2848) via dependabot[bot] (@dependabot[bot])

## 9.14.1
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


### 🔄 Other Changes
* Add BC7 version of the SDKs  (#2839) via Toni Rico (@tonidero)

## 9.14.0
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* Add `countFrom` support for `CountdownComponent` (#2844) via Cesar de la Vega (@vegaro)
* Countdown Paywalls component (#2837) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Bump fastlane-plugin-revenuecat_internal from `1e3e3fd` to `9f78bb9` (#2840) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `9362b21` to `1e3e3fd` (#2836) via dependabot[bot] (@dependabot[bot])
* [AUTOMATIC] Update golden test files for backend integration tests (#2830) via RevenueCat Git Bot (@RCGitBot)
* Adds slack alert and heartbeat monitor to backend integration tests (#2826) via JayShortway (@JayShortway)
* Bump fastlane-plugin-revenuecat_internal from `525d48c` to `9362b21` (#2825) via dependabot[bot] (@dependabot[bot])
* Add internal `Offerings` and `ProductEntitlementMapping` source information (#2802) via Toni Rico (@tonidero)
* Add job to update golden test files for backend integration tests manually (#2824) via Toni Rico (@tonidero)

## 9.13.0
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### 🐞 Bugfixes
* [Purchase Tester]: Fix toggling "Base Item" box sometimes programmatically enabling other "Buy Option" boxes (#2812) via Will Taylor (@fire-at-will)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* Add hook to delay payment screens (#2753) via Jacob Rakidzich (@JZDesign)
* Video Background (#2786) via Jacob Rakidzich (@JZDesign)
### Customer Center
#### 🐞 Bugfixes
* Fix dark mode in CustomerCenterView (#2817) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Fix integration tests (#2821) via Toni Rico (@tonidero)
* Add internal CustomerInfo source properties (#2796) via Toni Rico (@tonidero)

## 9.12.2
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### 🐞 Bugfixes
* Hotfix video component crash onPause (#2804) via Jacob Rakidzich (@JZDesign)
* Normalize product ids (#2797) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Adds `TestStoreErrorDialogActivity` (#2809) via JayShortway (@JayShortway)
* Update golden test files to have tests pass again (#2813) via Toni Rico (@tonidero)
* Wrap error when connecting to BillingClient (#2801) via Toni Rico (@tonidero)
* Use new fortress us-east-1 base url (#2805) via Toni Rico (@tonidero)
* Support fortress us-east-2 integration tests (#2793) via Toni Rico (@tonidero)
* Add test backend environment parameter to integration tests (#2792) via Toni Rico (@tonidero)
* Unify integration tests jobs (#2791) via Toni Rico (@tonidero)
* Update CHANGELOG to reflect where changes actually happened in 9.12.0 and 9.12.1 (#2798) via Toni Rico (@tonidero)
* Add extra request logging (#2794) via Toni Rico (@tonidero)
* Fix golden backend integration tests (#2795) via Toni Rico (@tonidero)

## 9.12.1
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### 🐞 Bugfixes
* Remove GOOGLE_PRODUCT_MISSING_INFINITELY_RECURRING_BILLING_PHASE log message (#2767) via Will Taylor (@fire-at-will)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Invalidate CustomerInfo cache when opening a WPB in paywalls (#2785) via Toni Rico (@tonidero)
* FIX: Video component - felt slow on first appearance (#2784) via Jacob Rakidzich (@JZDesign)
* Add package fallback to tab selection when there's no default selected (#2782) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Add golden tests for requests and responses in backend integration tests (#2781) via Toni Rico (@tonidero)
* Unlock entitlements from add-ons in offline entitlements mode (#2776) via Will Taylor (@fire-at-will)
* Add fallback URL integration tests (#2769) via Toni Rico (@tonidero)
* [SDK-4152] Use static fallback urls (#2780) via Antonio Pallares (@ajpallares)
* Skip tests not supported in fortress (#2783) via Toni Rico (@tonidero)
* Keep cache logic similar to iOS + ensure path extension is on file (#2750) via Jacob Rakidzich (@JZDesign)
* Use cached offerings on network errors (#2772) via Toni Rico (@tonidero)
* [EXTERNAL] Update Emerge snapshots to best/latest practices (#2777) by @rbro112 (#2779) via Toni Rico (@tonidero)
* Change ForceServerErrorStrategy to be a `fun interface` to simplify instantiation (#2773) via Toni Rico (@tonidero)
* Stores backend integration test result on CircleCI (#2771) via JayShortway (@JayShortway)
* Change test server down mechanism to use new server down endpoint (#2765) via Toni Rico (@tonidero)
* [CAT-2067 EXPERIMENTAL]: Add-On Subscription Options (#2763) via Will Taylor (@fire-at-will)
* Avoids the `PaywallComponentsTemplate_Preview` from being rendered by Emerge (#2761) via JayShortway (@JayShortway)
* Handle error building `QueryProductDetailsParams` in some devices (#2764) via Toni Rico (@tonidero)
* Add more proper error message when using test store API key in release builds (#2762) via Toni Rico (@tonidero)

## 9.12.0
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### ✨ New Features
* Add webCheckoutURL property to Offering and Package (#2747) via Toni Rico (@tonidero)
### 🐞 Bugfixes
* Use the fallback endpoint in more failure scenarios (#2754) via JayShortway (@JayShortway)
* Protect against developers excluding blockstore dependency (#2745) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* Add support for Web Purchase buttons in paywalls (#2751) via Toni Rico (@tonidero)
### Customer Center
#### 🐞 Bugfixes
* Add elevation to surfaces in Customer Center to fix default appearance (#2741) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [Experimental]: Support Multi-Line Subscriptions (#2668) via Will Taylor (@fire-at-will)
* Add PurchaseButtonComponent WPL field deserialization (#2749) via Toni Rico (@tonidero)
* Bump fastlane-plugin-revenuecat_internal from `25c7fb8` to `525d48c` (#2748) via dependabot[bot] (@dependabot[bot])
* Add extra message test store dialog (#2746) via Toni Rico (@tonidero)

## 9.11.0
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### ✨ New Features
* Adds new experimental `storefrontLocale` APIs. (#2726) via JayShortway (@JayShortway)

## RevenueCatUI SDK
### Customer Center
#### 🐞 Bugfixes
* Fixes more Icons crashing with `NoClassDefFoundError` when using Material 1.4.0 (#2732) via Cesar de la Vega (@vegaro)

## 9.10.0
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### ✨ New Features
* Turn on Video Component (#2725) via Jacob Rakidzich (@JZDesign)

## RevenueCatUI SDK
### Customer Center
#### 🐞 Bugfixes
* Fix potential `NoClassDefFoundError` crash finding `Icons` caused by material3 1.4.0  (#2727) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Add test store maestro test (#2711) via Toni Rico (@tonidero)
* Finalize video component to include a checksum, and optimize memory usage for large file downloads (#2717) via Jacob Rakidzich (@JZDesign)

## 9.9.0
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### ✨ New Features
* Add support for the Test Store (#2710) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Customer Center
#### ✨ New Features
* Add Customer Center per-view listener for hybrids (#2713) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Add `TestStoreSimulatedPurchaseError` error code (#2716) via Toni Rico (@tonidero)
* Bump fastlane-plugin-revenuecat_internal from `3f7fffc` to `25c7fb8` (#2721) via dependabot[bot] (@dependabot[bot])
* Disable offline entitlements in test store (#2718) via Toni Rico (@tonidero)

## 9.8.1
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### 🐞 Bugfixes
* Fix deadlock in `allowSharingPlayStoreAccount` (#2707) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Add E2E Test app for integration tests (#2715) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2714) via RevenueCat Git Bot (@RCGitBot)
* Bump fastlane-plugin-revenuecat_internal from `a8770fd` to `3f7fffc` (#2712) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `e555afb` to `a8770fd` (#2708) via dependabot[bot] (@dependabot[bot])
* Correct Opt In for FileRepository (#2709) via Jacob Rakidzich (@JZDesign)
* Paywalls -> Video Component (#2680) via Jacob Rakidzich (@JZDesign)
* Update fastlane-plugin-revenuecat_internal to e555afb (#2705) via Cesar de la Vega (@vegaro)
* Revert kotlinCompilerExtensionVersion for MagicWeatherCompose and CustomEntitlementComputationSample (#2701) via Jaewoong Eum (@skydoves)
* [EXTERNAL] Fix incorrect exception use in test (#2674) via @nikit19 (#2703) via Toni Rico (@tonidero)

## 9.8.0
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### ✨ New Features
* Add Airbridge device ID subscriber attribute (#2696) via Lim Hoang (@limdauto)
* Enable Test Store (#2685) via Antonio Pallares (@ajpallares)

## RevenueCatUI SDK
### ✨ New Features
* Expose `launch` and `launchIfNeeded` to Java (#2695) via Cesar de la Vega (@vegaro)
### Customer Center
#### 🐞 Bugfixes
* Fix Expired badge in Customer Center dark mode (#2693) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Add CODEOWNERS (#2664) via Facundo Menzella (@facumenzella)
* Adds new tab ID properties to `TabsComponent`. (#2577) via JayShortway (@JayShortway)
* Bump fastlane-plugin-revenuecat_internal from `401d148` to `7508f17` (#2697) via dependabot[bot] (@dependabot[bot])
* Reimplement placeholder with Modifier.Node (#2677) via Jaewoong Eum (@skydoves)
* Remove unused kotlinCompilerExtensionVersion (#2691) via Jaewoong Eum (@skydoves)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2667) via RevenueCat Git Bot (@RCGitBot)

## 9.7.2
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCat SDK
### 🐞 Bugfixes
* Fix promo offer button CTA in Customer Center (#2682) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Bump fastlane-plugin-revenuecat_internal from `a6dc551` to `401d148` (#2683) via dependabot[bot] (@dependabot[bot])
* Bump rexml from 3.4.1 to 3.4.2 (#2676) via dependabot[bot] (@dependabot[bot])

## 9.7.1
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.


## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fix bundled font families when using assets folder (#2672) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Add 8.24.0 CHANGELOG to main (#2662) via Toni Rico (@tonidero)
* Bump fastlane-plugin-revenuecat_internal from `489faef` to `a6dc551` (#2673) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `7d97553` to `489faef` (#2671) via dependabot[bot] (@dependabot[bot])
* File Repository (#2634) via Jacob Rakidzich (@JZDesign)

## 9.7.0
## RevenueCatUI SDK
### Customer Center
#### ✨ New Features
* Display Virtual Currencies in Customer Center (#2652) via Will Taylor (@fire-at-will)

## 9.6.0
## RevenueCat SDK
### ✨ New Features
* Add `RevenueCatBackupAgent` (#2625) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Fix CoroutineCreationDuringComposition lint error on AGP 8.13.0 (#2659) via Cesar de la Vega (@vegaro)
* Support setting null offering id on PaywallView (#2658) via Toni Rico (@tonidero)

## 9.5.0
## RevenueCat SDK
### ✨ New Features
* Add preferred UI locale override for RevenueCat UI components (#2620) via Josh Holtz (@joshdholtz)

### 🔄 Other Changes
* Improve thread safety of setting paywalls preferred locale (#2655) via Josh Holtz (@joshdholtz)
* Remove validation for no packages on paywalls (#2653) via Josh Holtz (@joshdholtz)
* Video Component Models (dark code) (#2646) via Jacob Rakidzich (@JZDesign)
* [EXTERNAL] docs: fixed a typo on documentation about `Purchases.awaitPurchase` by @matteinn in #2593 (#2651) via Toni Rico (@tonidero)
* Add warning with 9.x issues to all versions since 9.0.0 in CHANGELOG (#2650) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2647) via RevenueCat Git Bot (@RCGitBot)
* Delete CLAUDE.md (#2648) via Cesar de la Vega (@vegaro)
* MON-1193 flatten Transition JSON structure after chatting more thoroughly with team (#2641) via Jacob Rakidzich (@JZDesign)

## 9.4.0
## RevenueCat SDK
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

### ✨ New Features
* Add option to disable automatic ID collection when setting attribution network IDs at configuration time (#2643) via Toni Rico (@tonidero)
### 🐞 Bugfixes
* Handle payment pending errors when restoring properly (#2635) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* MON-1193 Support delayed close button (Component Transitions) (#2623) via Jacob Rakidzich (@JZDesign)
#### 🐞 Bugfixes
* Fix PaywallDialog going over screen size on Android 35+ (#2642) via Toni Rico (@tonidero)
### Customer Center
#### ✨ New Features
* Add button_text to ScreenOffering (#2638) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Chore: Update detekt yml file (#2637) via Jacob Rakidzich (@JZDesign)
* Update CHANGELOG for version 8.23.0 release (#2636) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2633) via RevenueCat Git Bot (@RCGitBot)

## 9.3.2
## RevenueCat SDK
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

### 🐞 Bugfixes
* Fix embedded font family loading (#2624) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Fix integration tests shared preferences file (#2629) via Toni Rico (@tonidero)
* Migrate RC SharedPreferences data to a separate file (#2621) via Toni Rico (@tonidero)
* Add annotation experimental library to debug builds (#2617) via Toni Rico (@tonidero)

## 9.3.1
## RevenueCat SDK
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

### 🐞 Bugfixes
* Use `Block store` to backup anonymous user ids across installations (#2595) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Fixes price formatting discrepancies on Paywalls for `{{ product.price_per_[day|week|month|year] }}` (#2604) via JayShortway (@JayShortway)

### 🔄 Other Changes
* Revert dokka 2 and gradle 9 update (#2618) via Toni Rico (@tonidero)
* Introduce runtime annotations library and add stability annotations for increasing UI performances (#2608) via Jaewoong Eum (@skydoves)
* Override presented offering context paywalls without offering (#2612) via Toni Rico (@tonidero)
* Add APIs for hybrid SDKs to set presentedOfferingContext (#2610) via Toni Rico (@tonidero)
* Bump Baseline Profiles to 1.4.0 and update profiles (#2611) via Jaewoong Eum (@skydoves)
* Migrate deprecated kotlinOptions to compilerOptions (#2607) via Jaewoong Eum (@skydoves)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2613) via RevenueCat Git Bot (@RCGitBot)
* Migrate amazon & debugview modules to KTS (#2327) via Jaewoong Eum (@skydoves)
* Update to Dokka 2.0.0 (#2609) via Toni Rico (@tonidero)
* Add log when restoring purchases finds no purchases with some troubleshooting (#2599) via Toni Rico (@tonidero)

## 9.3.0
## RevenueCat SDK
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

### 📦 Dependency Updates
* [RENOVATE] Update dependency gradle to v9 (#2589) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Customer Center
#### ✨ New Features
* Show a subscribe button in customer center when there are no subscriptions (#2596) via Facundo Menzella (@facumenzella)
#### 🐞 Bugfixes
* Fix title and price of non-Google purchases in Customer Center (#2576) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2598) via RevenueCat Git Bot (@RCGitBot)
* Add alias users backend call (#2594) via Toni Rico (@tonidero)
* Rename TestStore to SimulatedStore (#2591) via Toni Rico (@tonidero)
* Fail configure call if using test api key in release builds (#2590) via Toni Rico (@tonidero)
* Support test store (#2554) via Toni Rico (@tonidero)
* Fix insets in Paywall Tester (#2584) via Cesar de la Vega (@vegaro)
* Add 8.22.1 to CHANGELOG (#2582) via Toni Rico (@tonidero)
* Add warning on V9 CHANGELOG (#2586) via Toni Rico (@tonidero)
* Change metalava job to diff dump generated dump files (#2585) via Toni Rico (@tonidero)

## 9.2.0
## RevenueCat SDK
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

### 🐞 Bugfixes
* Add lifetime badge to customer center (#2565) via Cesar de la Vega (@vegaro)
### Customer Center
#### ✨ New Features
* Introduce custom actions for customer center (#2572) via Facundo Menzella (@facumenzella)

## RevenueCatUI SDK
### ✨ New Features
* Add support for az-AZ locale (#2575) via Franco Correa (@francocorreasosa)
### Customer Center
#### 🐞 Bugfixes
* Display latest expired subscription if no active subscriptions (#2564) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Expose getStorefront APIs in CustomEntitlementComputation flavor (#2579) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2578) via RevenueCat Git Bot (@RCGitBot)
* Add missing dokka-hide-internal tests to CI and fix reported number of tests  (#2569) via Cesar de la Vega (@vegaro)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2574) via RevenueCat Git Bot (@RCGitBot)
* Convert WebBilling products into TestStoreProducts (#2573) via Toni Rico (@tonidero)
* Add WebBillingGetProducts endpoint (#2571) via Toni Rico (@tonidero)
* Remove TestStoreProduct purchase check (#2570) via Toni Rico (@tonidero)
* Improve 9.0.0 changelog (#2568) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2567) via RevenueCat Git Bot (@RCGitBot)
* Parallel test jobs (#2549) via Cesar de la Vega (@vegaro)

## 9.1.2
## RevenueCat SDK
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

### 🐞 Bugfixes
* Resubscribe if cancelled (#2487) via Cesar de la Vega (@vegaro)
### Virtual Currency
#### 🐞 Bugfixes
* Update VC Caching Log Message (#2552) via Will Taylor (@fire-at-will)

## RevenueCatUI SDK
### Customer Center
#### 🐞 Bugfixes
* Update design of No Active subscriptions screen in Customer Center (#2559) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2561) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2560) via RevenueCat Git Bot (@RCGitBot)
* Bump danger from 9.5.1 to 9.5.3 (#2556) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.227.2 to 2.228.0 (#2557) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `9a29f63` to `7d97553` (#2558) via dependabot[bot] (@dependabot[bot])
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2555) via RevenueCat Git Bot (@RCGitBot)
* Bump nokogiri from 1.18.8 to 1.18.9 (#2553) via dependabot[bot] (@dependabot[bot])
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2551) via RevenueCat Git Bot (@RCGitBot)
* Fix paywall tester so customer center doesn't close when changing to dark mode (#2550) via Cesar de la Vega (@vegaro)

## 9.1.1
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

### 🔄 Other Changes
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2544) via RevenueCat Git Bot (@RCGitBot)
* Expose Virtual Currency Constructors with @InternalRevenueCatAPI (#2543) via Will Taylor (@fire-at-will)
* Expose API key validation result to BillingFactory (#2542) via Toni Rico (@tonidero)

## 9.1.0
## RevenueCat SDK
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

### Virtual Currency
#### ✨ New Features
* Virtual Currency Support (#2519) via Will Taylor (@fire-at-will)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* PaywallActivityLauncher: Add `edgeToEdge` parameter to display paywall in full screen (#2530) via Toni Rico (@tonidero)
#### 🐞 Bugfixes
* Remove logic to avoid repurchasing already subscribed products (#2492) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Dont run VC tests on load shedder integration tests (#2538) via Will Taylor (@fire-at-will)
* Introduces `CompatComposeView` to handle scenarios where the view tree is not set up (#2527) via JayShortway (@JayShortway)

## 9.0.1
## RevenueCat SDK
> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

### 🐞 Bugfixes
* Fix upgrades/downgrades after BC8 update (#2532) via Toni Rico (@tonidero)
### 📦 Dependency Updates
* [RENOVATE] Update build-dependencies (#2515) via RevenueCat Git Bot (@RCGitBot)
* [RENOVATE] Update build-dependencies (#2472) via RevenueCat Git Bot (@RCGitBot)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* Make PaywallActivity not consume insets in Android 16+ (#2520) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Add CLAUDE.md (#2522) via Cesar de la Vega (@vegaro)
* Update kotlin version in README (#2524) via Cesar de la Vega (@vegaro)
* Increase compile/target SDK version to 35 (#2525) via Toni Rico (@tonidero)
* Fix snapshot deployment (#2526) via Toni Rico (@tonidero)
* Update CircleCI android orb (#2521) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2517) via RevenueCat Git Bot (@RCGitBot)
* Improve v9 migration docs (#2514) via Toni Rico (@tonidero)
* Bump AGP to 8.10.1 and Gradle to 8.14.2 (#2440) via Jaewoong Eum (@skydoves)
* Fixes compilation of the CEC sample app. (#2512) via JayShortway (@JayShortway)

## 9.0.0
## RevenueCat SDK

> [!WARNING]  
> If you don't have any login system in your app, please make sure your one-time purchase products have been correctly configured in the RevenueCat dashboard as either consumable or non-consumable. If they're incorrectly configured as consumables, RevenueCat will consume these purchases. This means that users won't be able to restore them from version 9.0.0 onward.
> Non-consumables are products that are meant to be bought only once, for example, lifetime subscriptions.

This release updates the SDK to use Google Play Billing Library 8. This version of the Billing Library removed APIs to query for expired subscriptions and consumed one-time products, aside from other improvements. You can check the full list of changes here: https://developer.android.com/google/play/billing/release-notes#8-0-0

Additionally, we've also updated Kotlin to 2.0.21 and our new minimum version is Kotlin 1.8.0+. If you were using an older version of Kotlin, you will need to update it.

Regarding API changes, we've also removed data classes from our public APIs. This means that for classes that were previously data classes, the `copy` function and `componentN` functions (destructuring declarations) have been removed. `equals` and `hashCode` functions still work as before.

### Play Billing Library 8: No expired subscriptions or consumed one-time products

Play Billing Library 8 removed the ability to query for expired subscriptions and consumed one-time products. This means that the RevenueCat SDK will no longer be able to send purchase information from these purchases. There are 2 cases where this can have an impact:
- If you have consumed one time purchases in Google Play that need to be restored (for example, in order to grant a lifetime entitlement). In these cases, the SDK will not be able to find these purchases and will not be able to restore them and grant the entitlements. This can especially be a problem if you're using anonymous ids and don't have your own account system. Please make sure your products are correctly configured as non-consumables in the RevenueCat dashboard to avoid consuming them in the first place if you intend to make them behave as lifetime purchases.
- (Only relevant if you recently integrated RevenueCat before upgrading to v9, and do not (yet) have all your transactions imported). The SDK will not be able to send purchase information from these expired subscriptions and consumed one time purchases to our backend, so we might miss this data in our customer profile/targeting. We can still ingest historical data from these purchases through a backend historical import. See [docs](https://www.revenuecat.com/docs/migrating-to-revenuecat/migrating-existing-subscriptions). This case doesn't affect developers that have all transactions in RevenueCat, which is true for the vast majority.

### Bumped minimum Kotlin version

RevenueCat SDK v9 bumps Kotlin to 2.0.21, with a minimum Kotlin version of 1.8.0.

### Using the SDK with your own IAP code (previously Observer Mode)

Using the SDK with your own IAP code is still supported in v9. Other than updating the SDK version, there are no changes required. Just make sure the version of the Play Billing Library is also version 8.0.0+.

### 💥 Breaking Changes
* Removes data classes from public API (#2498) via JayShortway (@JayShortway)
* Marks `PaywallData` and `PaywallColor` as `InternalRevenueCatAPI`. (#2507) via JayShortway (@JayShortway)
* BC8 migration (#2506) via Toni Rico (@tonidero)
* Update to kotlin 2.0.21 while keeping language compatibility (#2493) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Update CustomEntitlementComputation sample app kotlin version (#2510) via Toni Rico (@tonidero)
* Fix `Switch` component previews (#2509) via Toni Rico (@tonidero)
* Add V9 migration guide (#2508) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2499) via RevenueCat Git Bot (@RCGitBot)

## 8.25.0
## RevenueCat SDK
> [!NOTE]  
> This release brings all non-breaking changes between SDK versions 9.6.0 and 9.11.0 to major 8, so developers that don't/can't use major 9, can still get the latest updates. meant to be bought only once, for example, lifetime subscriptions.

### ✨ New Features
* Adds new experimental `storefrontLocale` APIs. (#2726) via JayShortway (@JayShortway)
* Turn on Video Component (#2725) via Jacob Rakidzich (@JZDesign)
* Add support for the Test Store (#2710) via Toni Rico (@tonidero)
* Add Airbridge device ID subscriber attribute (#2696) via Lim Hoang (@limdauto)
* Enable Test Store (#2685) via Antonio Pallares (@ajpallares)
### 🐞 Bugfixes
* Fix deadlock in `allowSharingPlayStoreAccount` (#2707) via Cesar de la Vega (@vegaro)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* Expose `launch` and `launchIfNeeded` to Java (#2695) via Cesar de la Vega (@vegaro)
#### 🐞 Bugfixes
* Fix bundled font families when using assets folder (#2672) via Toni Rico (@tonidero)
### Customer Center
#### ✨ New Features
* Add Customer Center per-view listener for hybrids (#2713) via Facundo Menzella (@facumenzella)
* Display Virtual Currencies in Customer Center (#2652) via Will Taylor (@fire-at-will)
#### 🐞 Bugfixes
* Fixes more Icons crashing with `NoClassDefFoundError` when using Material 1.4.0 (#2732) via Cesar de la Vega (@vegaro)
* Fix potential `NoClassDefFoundError` crash finding `Icons` caused by material3 1.4.0  (#2727) via Cesar de la Vega (@vegaro)
* Fix Expired badge in Customer Center dark mode (#2693) via Cesar de la Vega (@vegaro)
* Fix promo offer button CTA in Customer Center (#2682) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Add test store maestro test (#2711) via Toni Rico (@tonidero)
* Finalize video component to include a checksum, and optimize memory usage for large file downloads (#2717) via Jacob Rakidzich (@JZDesign)
* Add `TestStoreSimulatedPurchaseError` error code (#2716) via Toni Rico (@tonidero)
* Bump fastlane-plugin-revenuecat_internal from `3f7fffc` to `25c7fb8` (#2721) via dependabot[bot] (@dependabot[bot])
* Disable offline entitlements in test store (#2718) via Toni Rico (@tonidero)
* Add E2E Test app for integration tests (#2715) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2714) via RevenueCat Git Bot (@RCGitBot)
* Bump fastlane-plugin-revenuecat_internal from `a8770fd` to `3f7fffc` (#2712) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `e555afb` to `a8770fd` (#2708) via dependabot[bot] (@dependabot[bot])
* Correct Opt In for FileRepository (#2709) via Jacob Rakidzich (@JZDesign)
* Paywalls -> Video Component (#2680) via Jacob Rakidzich (@JZDesign)
* Update fastlane-plugin-revenuecat_internal to e555afb (#2705) via Cesar de la Vega (@vegaro)
* [EXTERNAL] Fix incorrect exception use in test (#2674) via @nikit19 (#2703) via Toni Rico (@tonidero)
* Add CODEOWNERS (#2664) via Facundo Menzella (@facumenzella)
* Adds new tab ID properties to `TabsComponent`. (#2577) via JayShortway (@JayShortway)
* Bump fastlane-plugin-revenuecat_internal from `401d148` to `7508f17` (#2697) via dependabot[bot] (@dependabot[bot])
* Reimplement placeholder with Modifier.Node (#2677) via Jaewoong Eum (@skydoves)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2667) via RevenueCat Git Bot (@RCGitBot)
* Bump fastlane-plugin-revenuecat_internal from `a6dc551` to `401d148` (#2683) via dependabot[bot] (@dependabot[bot])
* Bump rexml from 3.4.1 to 3.4.2 (#2676) via dependabot[bot] (@dependabot[bot])
* Add 8.24.0 CHANGELOG to main (#2662) via Toni Rico (@tonidero)
* Bump fastlane-plugin-revenuecat_internal from `489faef` to `a6dc551` (#2673) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `7d97553` to `489faef` (#2671) via dependabot[bot] (@dependabot[bot])
* File Repository (#2634) via Jacob Rakidzich (@JZDesign)

## 8.24.0
## RevenueCat SDK
> [!NOTE]  
> This release brings all non-breaking changes between SDK versions 9.4.0 and 9.6.0 to major 8, so developers that don't/can't use major 9, can still get the latest updates.

### ✨ New Features
* Add `RevenueCatBackupAgent` (#2625) via Toni Rico (@tonidero)
* Add preferred UI locale override for RevenueCat UI components (#2620) via Josh Holtz (@joshdholtz)
* Add option to disable automatic ID collection when setting attribution network IDs at configuration time (#2643) via Toni Rico (@tonidero)
### 🐞 Bugfixes
* Handle payment pending errors when restoring properly (#2635) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* MON-1193 Support delayed close button (Component Transitions) (#2623) via Jacob Rakidzich (@JZDesign)
#### 🐞 Bugfixes
* Fix PaywallDialog going over screen size on Android 35+ (#2642) via Toni Rico (@tonidero)
### Customer Center
#### ✨ New Features
* Add button_text to ScreenOffering (#2638) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Fix CoroutineCreationDuringComposition lint error on AGP 8.13.0 (#2659) via Cesar de la Vega (@vegaro)
* Support setting null offering id on PaywallView (#2658) via Toni Rico (@tonidero)
* Improve thread safety of setting paywalls preferred locale (#2655) via Josh Holtz (@joshdholtz)
* Remove validation for no packages on paywalls (#2653) via Josh Holtz (@joshdholtz)
* MON-1193 flatten Transition JSON structure after chatting more thoroughly with team (#2641) via Jacob Rakidzich (@JZDesign)

## 8.23.0
> [!NOTE]  
> This release brings all non-breaking changes between SDK versions 9.0.0 and 9.3.2 to major 8, so developers that don't/can't use major 9, can still get the latest updates.

## RevenueCat SDK
### ✨ New Features
* Virtual Currency Support (#2519) via Will Taylor (@fire-at-will)
### 🐞 Bugfixes
* Use `Block store` to backup anonymous user ids across installations (#2595) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* Add support for az-AZ locale (#2575) via Franco Correa (@francocorreasosa)
* PaywallActivityLauncher: Add `edgeToEdge` parameter to display paywall in full screen (#2530) via Toni Rico (@tonidero)
#### 🐞 Bugfixes
* Fixes price formatting discrepancies on Paywalls for `{{ product.price_per_[day|week|month|year] }}` (#2604) via JayShortway (@JayShortway)
* Remove logic to avoid repurchasing already subscribed products (#2492) via Toni Rico (@tonidero)
* Make PaywallActivity not consume insets in Android 16+ (#2520) via Toni Rico (@tonidero)

### Customer Center
#### ✨ New Features
* Show a subscribe button in customer center when there are no subscriptions (#2596) via Facundo Menzella (@facumenzella)
* Introduce custom actions for customer center (#2572) via Facundo Menzella (@facumenzella)
#### 🐞 Bugfixes
* Fix title and price of non-Google purchases in Customer Center (#2576) via Cesar de la Vega (@vegaro)
* Add lifetime badge to customer center (#2565) via Cesar de la Vega (@vegaro)
* Display latest expired subscription if no active subscriptions (#2564) via Cesar de la Vega (@vegaro)
* Resubscribe if cancelled (#2487) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Override presented offering context paywalls without offering (#2612) via Toni Rico (@tonidero)
* Add APIs for hybrid SDKs to set presentedOfferingContext (#2610) via Toni Rico (@tonidero)
* Bump Baseline Profiles to 1.4.0 and update profiles (#2611) via Jaewoong Eum (@skydoves)
* Migrate deprecated kotlinOptions to compilerOptions (#2607) via Jaewoong Eum (@skydoves)
* Migrate amazon & debugview modules to KTS (#2327) via Jaewoong Eum (@skydoves)
* Add log when restoring purchases finds no purchases with some troubleshooting (#2599) via Toni Rico (@tonidero)
* Add alias users backend call (#2594) via Toni Rico (@tonidero)
* Rename TestStore to SimulatedStore (#2591) via Toni Rico (@tonidero)
* Fail configure call if using test api key in release builds (#2590) via Toni Rico (@tonidero)
* Support test store (#2554) via Toni Rico (@tonidero)
* Fix insets in Paywall Tester (#2584) via Cesar de la Vega (@vegaro)
* Change metalava job to diff dump generated dump files (#2585) via Toni Rico (@tonidero)
* Expose getStorefront APIs in CustomEntitlementComputation flavor (#2579) via Toni Rico (@tonidero)
* Add missing dokka-hide-internal tests to CI and fix reported number of tests  (#2569) via Cesar de la Vega (@vegaro)
* Convert WebBilling products into TestStoreProducts (#2573) via Toni Rico (@tonidero)
* Add WebBillingGetProducts endpoint (#2571) via Toni Rico (@tonidero)
* Remove TestStoreProduct purchase check (#2570) via Toni Rico (@tonidero)
* Parallel test jobs (#2549) via Cesar de la Vega (@vegaro)
* Update VC Caching Log Message (#2552) via Will Taylor (@fire-at-will)
* Update design of No Active subscriptions screen in Customer Center (#2559) via Cesar de la Vega (@vegaro)
* Bump danger from 9.5.1 to 9.5.3 (#2556) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.227.2 to 2.228.0 (#2557) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `9a29f63` to `7d97553` (#2558) via dependabot[bot] (@dependabot[bot])
* Bump nokogiri from 1.18.8 to 1.18.9 (#2553) via dependabot[bot] (@dependabot[bot])
* Fix paywall tester so customer center doesn't close when changing to dark mode (#2550) via Cesar de la Vega (@vegaro)
* Expose Virtual Currency Constructors with @InternalRevenueCatAPI (#2543) via Will Taylor (@fire-at-will)
* Expose API key validation result to BillingFactory (#2542) via Toni Rico (@tonidero)
* Dont run VC tests on load shedder integration tests (#2538) via Will Taylor (@fire-at-will)
* Introduces `CompatComposeView` to handle scenarios where the view tree is not set up (#2527) via JayShortway (@JayShortway)
* Increase compile/target SDK version to 35 (#2525) via Toni Rico (@tonidero)
* Fix snapshot deployment (#2526) via Toni Rico (@tonidero)
* Update CircleCI android orb (#2521) via Toni Rico (@tonidero)
* Fixes compilation of the CEC sample app. (#2512) via JayShortway (@JayShortway)
* Update CustomEntitlementComputation sample app kotlin version (#2510) via Toni Rico (@tonidero)
* Fix `Switch` component previews (#2509) via Toni Rico (@tonidero)

## 8.22.1
### 🔄 Other Changes
* Expose getStorefront APIs in CustomEntitlementComputation flavor (#2579)

## 8.22.0
## RevenueCat SDK
### ✨ New Features
* feat(purchases): Add setPostHogUserId() method to Purchases API (#2495) via Hussain Mustafa (@hussain-mustafa990)
### 🐞 Bugfixes
* Improves button progress indicator size calculation. (#2485) via JayShortway (@JayShortway)

### 🔄 Other Changes
* Revert "BC8 migration (#2477)" (#2501) via Toni Rico (@tonidero)
* Add codelab instructions on README file (#2489) via Jaewoong Eum (@skydoves)
* Use collectAsStateWithLifecycle instead of collectAsState in Compose (#2488) via Jaewoong Eum (@skydoves)
* Improve Composable stabilities (#2478) via Jaewoong Eum (@skydoves)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2486) via RevenueCat Git Bot (@RCGitBot)
* BC8 migration (#2477) via Toni Rico (@tonidero)
* Fixes building sample apps with SNAPSHOT dependencies (#2483) via JayShortway (@JayShortway)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2484) via RevenueCat Git Bot (@RCGitBot)

## 8.21.0
## RevenueCat SDK
### ✨ New Features
* Add `managementURL` to `SubscriptionInfo` (#2468) via Cesar de la Vega (@vegaro)
### 🐞 Bugfixes
* Use subscription's managementURL instead of CustomerInfo's in Customer Center (#2473) via Cesar de la Vega (@vegaro)
* Issue when loading promotional offers when products are missing base plans (#2471) via Cesar de la Vega (@vegaro)
* Purchases the right package when a purchase button is inside a package component (#2469) via JayShortway (@JayShortway)
* fix potential infinite loop in paywalls (#2462) via Antonio Pallares (@ajpallares)

## RevenueCatUI SDK
### Customer Center
#### ✨ New Features
* Support multi purchases in Customer Center (#2431) via Cesar de la Vega (@vegaro)
#### 🐞 Bugfixes
* Use Material TopAppBar in Customer Center (#2459) via Cesar de la Vega (@vegaro)
* Redo navigation in Customer Center (#2458) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Migrates publishing to Maven Central Portal. (#2476) via JayShortway (@JayShortway)
* Introduce the Compose compiler metrics option for the ui package (#2474) via Jaewoong Eum (@skydoves)
* Update workflows/issue-notifications.yml@v2 (#2475) via Josh Holtz (@joshdholtz)
* Configure Renovate (#2470) via RevenueCat Git Bot (@RCGitBot)
* Add GitHub Issue Action Ack (#2467) via Josh Holtz (@joshdholtz)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2448) via RevenueCat Git Bot (@RCGitBot)
* Improve paywall error logs (#2461) via Toni Rico (@tonidero)
* [EXTERNAL] Improve logger performance with message lambdas (#2456) via @landarskiy (#2460) via JayShortway (@JayShortway)
* [Paywalls] Ignores `sheet.background` property in schema (#2451) via JayShortway (@JayShortway)

## 8.20.0
## RevenueCat SDK
### 🐞 Bugfixes
* Fixes `OutOfMemoryError` caused by printing large `Offerings` objects. (#2452) via JayShortway (@JayShortway)
* [Paywalls] Margin no longer decreases icon size (#2447) via JayShortway (@JayShortway)
* `getOfferings()` returns fresh Offerings and Products when the locale has changed (#2438) via JayShortway (@JayShortway)

## RevenueCatUI SDK
### Customer Center
#### ✨ New Features
* Redo Customer Center subscription card and action buttons (#2430) via Cesar de la Vega (@vegaro)
#### 🐞 Bugfixes
* Clean up paths logic in Customer Center (#2439) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [Paywalls] Tab toggle supports gradient colors (#2453) via JayShortway (@JayShortway)
* Introduce Baseline Profiles for increasing SDK startup performance (#2437) via Jaewoong Eum (@skydoves)
* Support spaces in template IDs when recording Paywall screenshots (#2449) via JayShortway (@JayShortway)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2444) via RevenueCat Git Bot (@RCGitBot)
* Use script instead of gradle for metalava apiDump and apiCheck (#2445) via Cesar de la Vega (@vegaro)
* Clean up `ExperimentalPreviewRevenueCatPurchasesAPI` (#2434) via Cesar de la Vega (@vegaro)
* Remove assertion on strings in Customer Center test (#2433) via Cesar de la Vega (@vegaro)
* Some Metalava updates (#2442) via JayShortway (@JayShortway)
* [Paywalls] Ensures bottom window insets are applied to the sheet. (#2441) via JayShortway (@JayShortway)
* [Paywalls] Buttons can now open sheets (#2436) via JayShortway (@JayShortway)
* [Paywalls] Correctly deserializes the `Sheet` destination in Button components (#2435) via JayShortway (@JayShortway)
* Include commit hash in commit message for paywall-rendering-validation (#2432) via Antonio Pallares (@ajpallares)
* Update `PaywallTester` colors (#2429) via Cesar de la Vega (@vegaro)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2426) via RevenueCat Git Bot (@RCGitBot)
* Bump fastlane from 2.227.1 to 2.227.2 (#2392) via dependabot[bot] (@dependabot[bot])

## 8.19.2
## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* [Paywalls] Fix Bold text in Markdown on higher Weights Text composables (#2421) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Add coroutines dependency to core SDK (#2423) via Toni Rico (@tonidero)
* [Paywalls] Add `font_weight_int` to `TextComponent` (#2419) via Toni Rico (@tonidero)
* [Paywalls V2] Downloadable fonts (#2414) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2412) via RevenueCat Git Bot (@RCGitBot)
* Use new resource format for cross validation screenshots and fix lint (#2413) via Josh Holtz (@joshdholtz)

## 8.19.1
## RevenueCatUI SDK
### Customer Center
#### 🐞 Bugfixes
* Fix display of wrong product information when not using entitlements (#2415) via Cesar de la Vega (@vegaro)

## 🔄 Other Changes
* Update Java in .sdkmanrc to 21.0.6 (#2395) via Cesar de la Vega (@vegaro)

## 8.19.0
## RevenueCat SDK
### ✨ New Features
* Add Paddle Store Type (#2353) via Will Taylor (@fire-at-will)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* [Paywalls V2] Support missing packages in paywalls (#2408) via Toni Rico (@tonidero)

### 🔄 Other Changes
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2410) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2407) via RevenueCat Git Bot (@RCGitBot)

## 8.18.0
## RevenueCat SDK
### 🐞 Bugfixes
* Fix `Transaction` `isSandbox` parsing (#2404) via Toni Rico (@tonidero)
* Fix downgrade of constraint layout version (#2396) via Cesar de la Vega (@vegaro)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* [Paywalls v2] The `ButtonComponentView`'s progress indicator now takes margin into account (#2401) via JayShortway (@JayShortway)
* Correctly translates variables when a fuzzy match is required. (#2402) via JayShortway (@JayShortway)
### Customer Center
#### ✨ New Features
* Add support for cross product promotional offers (#2385) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2403) via RevenueCat Git Bot (@RCGitBot)
* [Paywalls V2] Support stroke color and width in Carousel indicator (#2398) via Toni Rico (@tonidero)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2400) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2397) via RevenueCat Git Bot (@RCGitBot)
* Use SideEffect for refreshing vm states inside InternalPaywall (#2393) via Jaewoong Eum (@skydoves)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2394) via RevenueCat Git Bot (@RCGitBot)
* Bump nokogiri from 1.18.6 to 1.18.8 (#2371) via dependabot[bot] (@dependabot[bot])
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2390) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2388) via RevenueCat Git Bot (@RCGitBot)

## 8.17.1
## RevenueCat SDK
### 🐞 Bugfixes
* Handles configuring while the device is locked (#2077) via JayShortway (@JayShortway)
* [EXTERNAL] fix: Optional property deserialisation error (#2376) by @thomas-coldwell (#2377) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* [Paywalls v2] Avoid image cropping when combining single-sided margin with Fixed size constraint (#2380) via JayShortway (@JayShortway)

### 🔄 Other Changes
* Fix pre commit hook (#2384) via Cesar de la Vega (@vegaro)
* Fixes pre-commit script (#2386) via JayShortway (@JayShortway)
* Update pre-commit hooks rule for checking metalava (#2378) via Jaewoong Eum (@skydoves)
* [Paywalls v2] Adds design as reviewer of the paywall template screenshot PRs. (#2383) via JayShortway (@JayShortway)
* [Diagnostics] add host parameter to http_request_performed event (#2369) via Antonio Pallares (@ajpallares)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2381) via RevenueCat Git Bot (@RCGitBot)
* Use fallback API hosts when receiving server down response (#2368) via Antonio Pallares (@ajpallares)
* Fixes a typo: matalava -> metalava. (#2375) via JayShortway (@JayShortway)
* Introduce Metalava for tracking the public API surfaces (#2370) via Jaewoong Eum (@skydoves)
* Add Purchases Coroutine extensions for Result (#2358) via Jaewoong Eum (@skydoves)
* [Paywalls v2] Supports purchase buttons inside packages (#2372) via JayShortway (@JayShortway)
* [Paywalls v2] Adds some more tests asserting top window insets behavior. (#2374) via JayShortway (@JayShortway)
* Do not fail the build if `local.properties` does not exist. (#2373) via JayShortway (@JayShortway)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2342) via RevenueCat Git Bot (@RCGitBot)
* [Paywalls V2] Avoids re-parsing the component tree to handle window insets (#2258) via JayShortway (@JayShortway)
* Migrate Constants to local.properties for the custom entitlement sample project (#2357) via Jaewoong Eum (@skydoves)
* Adjusts precision of some Emerge Snapshots (#2348) via JayShortway (@JayShortway)
* [Paywalls v2] Records and pushes template screenshots to paywall-rendering-validation (#2365) via JayShortway (@JayShortway)
* Remove redundant Kotlin bom dependencies (#2363) via Jaewoong Eum (@skydoves)

## 8.17.0
## RevenueCat SDK
### ✨ New Features
* Add async storefront country code apis (#2361) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### Customer Center
#### 🐞 Bugfixes
* Product name truncation issue in Customer Center on Android (#2364) via Cesar de la Vega (@vegaro)

## 8.16.1
## RevenueCat SDK
### 🐞 Bugfixes
* Add missing response fields to `CustomerInfo`. Including transaction Prices (#2128) via Cesar de la Vega (@vegaro)

## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* [Paywalls v2] Fixes timeline layout when width is Fit (#2354) via JayShortway (@JayShortway)
* [Paywalls V2] Improves fuzzy matching locale when the region doesn't match (#2355) via JayShortway (@JayShortway)
* [Paywalls V2] Norwegian Bokmål and Norwegian Nynorsk fall back to Norwegian. (#2329) via JayShortway (@JayShortway)
### Customer Center
#### 🐞 Bugfixes
* Clean up on restoring functionality in customer center (#2316) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [Paywalls v2] Adds the unsupported Background type to the error message (#2350) via JayShortway (@JayShortway)
* [Paywalls v2] Uses a fixed date for template previews to avoid daily changes. (#2351) via JayShortway (@JayShortway)
* [Paywalls v2] Adds a default case to `Background` and `ButtonComponent` (#2347) via JayShortway (@JayShortway)
* [Paywalls v2] Improves `PaywallComponentsTemplatePreviewRecorder` stability (#2352) via JayShortway (@JayShortway)
* [Paywalls v2] Adds a default case to most enums and sealed types (#2346) via JayShortway (@JayShortway)
* Adds `EnumDeserializerWithDefault` and `SealedDeserializerWithDefault` (#2345) via JayShortway (@JayShortway)
* [Paywalls V2] Renders template previews in a fixed resolution using Paparazzi (#2214) via JayShortway (@JayShortway)
* Bump fastlane from 2.227.0 to 2.227.1 (#2344) via dependabot[bot] (@dependabot[bot])
* Migrate root gradle file to KTS (#2343) via Jaewoong Eum (@skydoves)
* Migrate tester modules to KTS format (#2340) via Jaewoong Eum (@skydoves)
* Introduce purchases-bom package (#2339) via Jaewoong Eum (@skydoves)
* [AUTOMATIC][Paywalls V2] Updates paywall-preview-resources submodule (#2338) via RevenueCat Git Bot (@RCGitBot)
* [Diagnostics] Removes Android 7 requirement (#2335) via JayShortway (@JayShortway)
* [Paywalls v2] Fixes `update-paywall-preview-resources-submodule` CI job (#2337) via JayShortway (@JayShortway)
* Make purchases module to transitive dependency for the ui module (#2334) via Jaewoong Eum (@skydoves)
* Migrate settings.gradle to KTS and add the dependency resolutions (#2328) via Jaewoong Eum (@skydoves)

## 8.16.0
## RevenueCat SDK
### 📦 Dependency Updates
* Remove redundant kotlin stdlib dependencies (#2310) via Jaewoong Eum (@skydoves)
### Customer Center
#### 🐞 Bugfixes
* fix: Check eligible for promo offers (#2325) via Facundo Menzella (@facumenzella)

## RevenueCatUI SDK
### Paywallv2
#### ✨ New Features
* [Paywalls v2] Supports custom fonts in `assets/fonts` (#2320) via JayShortway (@JayShortway)
#### 🐞 Bugfixes
* [Paywalls v2] Ignores already-consumed window insets. (#2326) via JayShortway (@JayShortway)
### Customer Center
#### 🐞 Bugfixes
* Reload customer center after successful promo (#2317) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Fix PurchasesIntegrationTest  (#2330) via Cesar de la Vega (@vegaro)
* Migrate Groovy to KTS for purchases-ui module (#2323) via Jaewoong Eum (@skydoves)
* Add `X-Is-Backgrounded` header to all requests (#2321) via Toni Rico (@tonidero)
* Clean up libs.versions.toml (#2318) via Jaewoong Eum (@skydoves)
* feat: Change default copy for web_subscription_manage #4921 (#2298) via Facundo Menzella (@facumenzella)
* Improve Korean translation (#2319) via Jaewoong Eum (@skydoves)
* [Paywalls V2] Renders images in template previews (#2311) via JayShortway (@JayShortway)
* [Paywalls V2] Removes Git LFS and adds submodule for paywall preview resources (#2315) via JayShortway (@JayShortway)
* [Paywalls V2] Make `radialGradient` use bigger size for radius calculation (#2314) via Toni Rico (@tonidero)
* Migrate purchases Gradle module to KTS (#2313) via Jaewoong Eum (@skydoves)
* Attempts to have Emerge Snapshots handle merge queue branches. (#2309) via JayShortway (@JayShortway)
* [AUTOMATIC][Paywalls V2] Updates Compose previews of all templates (#2306) via RevenueCat Git Bot (@RCGitBot)
* Use coil-base instead of coil-compose for purchases package (#2307) via Jaewoong Eum (@skydoves)
* Fix load shedder backend integration tests (#2308) via Toni Rico (@tonidero)
* [Paywalls V2] Fixes the update-paywall-templates job (#2305) via JayShortway (@JayShortway)
* [Paywalls V2] Adjusts CI to support images in template previews (#2302) via JayShortway (@JayShortway)
* [Diagnostics] Sync diagnostics if file reaches lower limit (#2304) via Toni Rico (@tonidero)
* Wrap Billing client crash with ours with more information (#2296) via Toni Rico (@tonidero)

## 8.15.1
## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* [Paywalls V2] Fuzzy-matches language without region (#2287) via JayShortway (@JayShortway)
* [Paywalls V2] Avoids adding spurious digits to per-period prices (#2277) via JayShortway (@JayShortway)

### 🔄 Other Changes
* [Diagnostics] Add Google event missing properties (#2294) via Antonio Pallares (@ajpallares)
* [Diagnostics] add `PURCHASE_STARTED` and `PURCHASE_RESULT` events (#2291) via Antonio Pallares (@ajpallares)
* [Diagnostics] add GET_CUSTOMER_INFO_STARTED and GET_CUSTOMER_INFO_RESULT events (#2289) via Antonio Pallares (@ajpallares)
* Bump fastlane-plugin-revenuecat_internal from `05ef095` to `9a29f63` (#2281) via dependabot[bot] (@dependabot[bot])
* [Diagnostics] Add amazon event missing properties (#2290) via Toni Rico (@tonidero)
* Bump fastlane from 2.226.0 to 2.227.0 (#2257) via dependabot[bot] (@dependabot[bot])
* [Diagnostics] Add restore purchases events (#2288) via Toni Rico (@tonidero)
* [Diagnostics] Add sync purchases started and result events (#2286) via Toni Rico (@tonidero)
* [Diagnostics] Add `amazon_purchase_attempt` event (#2285) via Toni Rico (@tonidero)
* [Diagnostics] add GET_PRODUCTS_STARTED and GET_PRODUCTS_RESULT events (#2283) via Antonio Pallares (@ajpallares)
* Bump nokogiri from 1.17.2 to 1.18.4 (#2284) via dependabot[bot] (@dependabot[bot])
* [AUTOMATIC][Paywalls V2] Updates Compose previews of all templates (#2282) via RevenueCat Git Bot (@RCGitBot)
* [Diagnostics] add `GET_OFFERINGS_STARTED` and `GET_OFFERINGS_RESULT` events (#2280) via Antonio Pallares (@ajpallares)
* [Diagnostics] Add google purchase started and update received events (#2279) via Toni Rico (@tonidero)
* Downgrades Emerge Snapshots SDK to 1.3.0. (#2278) via JayShortway (@JayShortway)
* [Diagnostics] add `is_retry` to `http_request_performed` event (#2276) via Antonio Pallares (@ajpallares)
* [Diagnostics] Tracks BillingClient connected/disconnected events. (#2267) via JayShortway (@JayShortway)
* [Diagnostics] add `no_entitlement_mapping_available` reason to error_entering_offline_entitlements_mode` event (#2274) via Antonio Pallares (@ajpallares)

## 8.15.0
## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix landscape mode in Paywalls v1 Template 3 (#2265) via Josh Holtz (@joshdholtz)
### Customer Center
#### ✨ New Features
* feat: Introduce `CustomerCenterView` for hybrid usage (#2170) via Cesar de la Vega (@vegaro)
* Add `onManagementOptionSelected` to `CustomerCenterListener` (#2270) via Cesar de la Vega (@vegaro)
### Paywallv2
#### 🐞 Bugfixes
* [Paywalls V2] Ignores missing font alias if it's blank. (#2271) via JayShortway (@JayShortway)
* [Paywalls V2] Fixes badges not being overriden (#2266) via JayShortway (@JayShortway)

### 🔄 Other Changes
* [Diagnostics] Add play_store_version and play_services_version to all google events (#2269) via Toni Rico (@tonidero)
* [Diagnostics] Add `id` and `app_session_id` to events (#2268) via Toni Rico (@tonidero)
* Uploads Paparazzi screenshots to Emerge. (#2232) via JayShortway (@JayShortway)

## 8.14.3
### 🔄 Other Changes
* Allows configuring `showInAppMessagesAutomatically` and `pendingTransactionsForPrepaidPlansEnabled` in customEntitlementComputation mode (#2260) via JayShortway (@JayShortway)
* [Paywalls V2] Tweaks the `MissingPackage` error message. (#2256) via JayShortway (@JayShortway)
* [Paywalls V2] Avoids re-parsing the component tree to find packages and tabs (#2252) via JayShortway (@JayShortway)
* [EXTERNAL] Set metaspace size to avoid "Daemon disappeared" failures (#2237) contributed by @runningcode (#2255) via Toni Rico (@tonidero)
* [Paywalls V2] Timeline component fixes (#2253) via Toni Rico (@tonidero)
* Updates Gemfile.lock (#2254) via RevenueCat Git Bot (@RCGitBot)
* Update fastlane plugin (#2251) via Toni Rico (@tonidero)
* [Paywalls V2] Refactors `StyleFactory` (#2247) via JayShortway (@JayShortway)
* Add refresh button to PaywallTester app (#2244) via Toni Rico (@tonidero)

## 8.14.2
## RevenueCatUI SDK
### Paywallv2
#### 🐞 Bugfixes
* [Paywalls V2] Considers script when matching locales (#2245) via JayShortway (@JayShortway)

### 🔄 Other Changes
* [Paywalls V2] Reorganizes stack arrangement logic (#2238) via JayShortway (@JayShortway)

## 8.14.1
## RevenueCat SDK
### 🐞 Bugfixes
* fix: Remove API dependency with Coil (#2229) via Toni Rico (@tonidero)
* Set default interfaces compiler flag to `all-compatibility` (#2227) via Cesar de la Vega (@vegaro)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Prevent Paywalls V1 Template 7 from defaulting empty badge to showing percent off (#2222) via Josh Holtz (@joshdholtz)
* Fixes inconsistent package ordering on tiered paywalls (template 7) (#2221) via JayShortway (@JayShortway)
### Paywallv2
#### 🐞 Bugfixes
* Fix background painting outside composable (#2236) via Toni Rico (@tonidero)
* [Paywalls V2] Avoids the theme from influencing the text color (#2235) via JayShortway (@JayShortway)
* [Paywalls V2] Handles potential locale id inconsistency between strings and variables (#2234) via JayShortway (@JayShortway)
* [Paywalls V2] Disable all buttons when any action is in progress (#2219) via JayShortway (@JayShortway)
* [Paywalls V2] Fixes locales without region and `X-Preferred-Locales` (#2230) via JayShortway (@JayShortway)
* [Paywalls V2] Fix CarouselComponent peek (#2228) via Toni Rico (@tonidero)
### Customer Center
#### 🐞 Bugfixes
* Fix `CustomerCenterActivity` colors on dark mode (#2225) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [AUTOMATIC][Paywalls V2] Updates Compose previews of all templates (#2233) via RevenueCat Git Bot (@RCGitBot)
* [AUTOMATIC][Paywalls V2] Updates Compose previews of all templates (#2226) via RevenueCat Git Bot (@RCGitBot)

## 8.14.0
## RevenueCat SDK
### ✨ New Features
* Add `hasPaywall` property to `Offering` (#2212) via Antonio Pallares (@ajpallares)
### 🐞 Bugfixes
* Fix empty options in NoActive subscriptions screen (#2168) via Cesar de la Vega (@vegaro)

## RevenueCatUI SDK
### Customer Center
#### ✨ New Features
* Create `CustomerCenterListener` (#2199) via Cesar de la Vega (@vegaro)
#### 🐞 Bugfixes
* Reload Customer Center after a successful restore (#2203) via Cesar de la Vega (@vegaro)
* Fixes CustomerCenter state not refreshing when reopening (#2202) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* Improves PaywallsTester multi-API-key support (#2218) via JayShortway (@JayShortway)
* [EXTERNAL] Bump Emerge Gradle Plugin and Snaphsots version (#2211) via @runningcode (#2217) via JayShortway (@JayShortway)
* [AUTOMATIC][Paywalls V2] Updates Compose previews of all templates (#2207) via RevenueCat Git Bot (@RCGitBot)
* [Paywalls V2] Enables template previews again (#2215) via JayShortway (@JayShortway)
* Adds support for switching between 2 API keys to PaywallsTester (#2213) via JayShortway (@JayShortway)
* Adds a `LocalPreviewImageLoader` `CompositionLocal`. (#2201) via JayShortway (@JayShortway)
* Logs from RevenueCatUI are now tagged with `[Purchases]` too. (#2206) via JayShortway (@JayShortway)
* [Paywalls V2] Ignores template previews for now. (#2209) via JayShortway (@JayShortway)
* [Paywalls V2] Some more template previews optimizations (#2208) via JayShortway (@JayShortway)
* chore: Delete key from customer center survey event (#2204) via Facundo Menzella (@facumenzella)
* [Paywalls V2] Extract ImageLoader to use a single one (#2146) via Toni Rico (@tonidero)
* [Paywalls V2] Adds progress indicator to buttons (#2198) via JayShortway (@JayShortway)
* Avoids triggering "unscheduled" workflows when triggering workflows via the CircleCI API (#2200) via JayShortway (@JayShortway)
* [Paywalls V2] Adds a note on publishing to the missing paywall error. (#2193) via JayShortway (@JayShortway)
* Adds X-Kotlin-Version header. (#2197) via JayShortway (@JayShortway)
* [Paywalls V2] Adds docs on ignored arguments for Paywalls V2 in more places. (#2195) via JayShortway (@JayShortway)
* chore: Add backend integration test for events (#2189) via Facundo Menzella (@facumenzella)
* [Paywalls V2] Adds CI job to update template previews (#2192) via JayShortway (@JayShortway)

## 8.13.0
## RevenueCatUI SDK
### Customer Center
#### ✨ New Features
* Creates a `ShowCustomerCenter ` contract for displaying as an Activity (#2181) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [Paywalls V2] Adds template previews (#2184) via JayShortway (@JayShortway)
* Removes Intent.FLAG_ACTIVITY_NEW_TASK when starting CustomerCenterActivity (#2190) via Cesar de la Vega (@vegaro)
* chore: Introduce preview for no active subscriptions (#2188) via Facundo Menzella (@facumenzella)
* [Paywalls V2] Allow manual scrolling if auto-advance is enabled (#2182) via Toni Rico (@tonidero)
* [Paywalls V2] Adds `visible` property to all components (#2172) via JayShortway (@JayShortway)

## 8.12.2
## RevenueCatUI SDK
#### 🐞 Bugfixes
* Fix issue with release minification with Emerge's annotation  (#2176) via Toni Rico (@tonidero)
### Customer Center
#### 🐞 Bugfixes
* fix: Track customer center events (#2178) via Facundo Menzella (@facumenzella)

### 🔄 Other Changes
* Enable paywall tester minification (#2177) via Toni Rico (@tonidero)

## 8.12.1
## RevenueCatUI SDK
### Customer Center
#### 🐞 Bugfixes
* Fix promotional offer not being displayed (#2173) via Cesar de la Vega (@vegaro)
* Fix back button dismissing the Customer Center (#2171) via Cesar de la Vega (@vegaro)

## 8.12.0
## RevenueCat SDK
### 🐞 Bugfixes
* fix: Add prepaid as a period type (#2141) via Greenie (@greenietea)

## RevenueCatUI SDK
### Paywalls v2
#### ✨ New Features
* [Paywalls V2] Adds support for Paywalls V2! (#2127) via JayShortway (@JayShortway)
### Customer Center
#### ✨ New Features
* Adds support for  `CustomerCenter` (#2156) via Cesar de la Vega (@vegaro)

### 🔄 Other Changes
* [Paywalls V2] Deprecate PaywallFooter in favor of OriginalTemplatePaywallFooter (#2111) via Toni Rico (@tonidero)
* feat: Filter CANCEL from help path if lifetime (#2140) via Facundo Menzella (@facumenzella)
* fix: Localize Restore Purchases Dialog (#2139) via Facundo Menzella (@facumenzella)
* fix: Hide contact support if there's no email (#2135) via Facundo Menzella (@facumenzella)
* feat: Track IMPRESSION and SURVER_OPTION_CHOSEN for CustomerCenter (#2124) via Facundo Menzella (@facumenzella)
* fix: Use TextButton instead of outline for Promotionals (#2138) via Facundo Menzella (@facumenzella)
* Rename carousel slide to page (#2144) via Josh Holtz (@joshdholtz)
* [Paywalls V2] Make border draw on top of the image overlay (#2165) via Toni Rico (@tonidero)
* [Paywalls V2] Gradients Reloaded: Makes linear gradients match CSS even more closely (#2166) via JayShortway (@JayShortway)
* [Paywalls V2] Fix wrong spacers in Stack when some children are Fill (#2164) via Toni Rico (@tonidero)
* chore: Unify Json encoding with JsonHelper (#2160) via Facundo Menzella (@facumenzella)
* [Paywalls V2] Fixes the top system bar padding being applied to all children in a vertical container (#2162) via JayShortway (@JayShortway)
* [Paywalls V2] Refactor to use a single ImageLoader singleton in RevenueCatUI (#2161) via Toni Rico (@tonidero)
* [Paywalls V2] Apply stack margins to overlay badges (#2158) via Toni Rico (@tonidero)
* [Paywalls V2] Disables the click handler for the selected package (#2159) via JayShortway (@JayShortway)
* [Paywalls V2] Change stack distribution system to use spacers instead of custom arrangements (#2154) via Toni Rico (@tonidero)
* [Paywalls V2] Fixes empty stacks not showing up. (#2157) via JayShortway (@JayShortway)
* Explicitly sets the `defaults` flavor as the default. (#2155) via JayShortway (@JayShortway)
* Updates on no active purchases screen (#2150) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Fix issue with sizing of stacks with nested badges (#2152) via Toni Rico (@tonidero)
* [Paywalls V2] Fix issue with shadows overlapping long edgeToEdge badges (#2149) via Toni Rico (@tonidero)
* [Paywalls V2] Adjusts the convex/concave offset to 10% of the image height (#2151) via JayShortway (@JayShortway)
* [Paywalls V2] Fixes variables for multi month periods (#2148) via JayShortway (@JayShortway)
* [Paywalls V2] Correctly handles variables for lifetime products (#2145) via JayShortway (@JayShortway)
* [Paywalls V2] Add shadows to badge previews (#2147) via Toni Rico (@tonidero)
* [Paywalls V2] Predownload paywall low res images (#2143) via Toni Rico (@tonidero)
* [Paywalls V2] Makes linear gradients consistent with CSS (#2142) via JayShortway (@JayShortway)
* [Paywalls V2] Adds edge-to-edge support (#2137) via JayShortway (@JayShortway)
* [Paywalls V2] Make root stack component use all the available space by default (#2136) via Toni Rico (@tonidero)
* [Paywalls V2] Avoids a crash if a package is missing (#2130) via JayShortway (@JayShortway)
* [Paywalls V2] Fix stack clipping issues (#2126) via Toni Rico (@tonidero)
* fix: Address typo and wrong doc for CustomerCenter events (#2133) via Facundo Menzella (@facumenzella)
* [Paywalls V2] Fix merge conflict (#2134) via Toni Rico (@tonidero)
* [Paywalls V2] Actually ignores the font provider for V2. (#2129) via JayShortway (@JayShortway)
* Rename `PromotionalOfferView` to `PromotionalOfferScreen` (#2132) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Support background images in StackComponent, CarouselComponent, TabsComponent (#2131) via Toni Rico (@tonidero)
* [Paywalls V2] Support scroll orientation in StackComponent (#2108) via Toni Rico (@tonidero)
* [Paywalls V2] Correctly selects packages on tabs (#2122) via JayShortway (@JayShortway)
* Revamp UI in Customer Center (#2123) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Remove cursive as a generic font (#2118) via Josh Holtz (@joshdholtz)
* Publishes PaywallsTester to Internal testing track on every commit to `main` (#2100) via JayShortway (@JayShortway)
* Fixes `X` in promo offer not dismissing the promo (#2110) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Published version of PaywallTester now uses the Paywalls V2 Alpha RC project (#2093) via JayShortway (@JayShortway)
* [Paywalls V2] New overrides structure (#2120) via Toni Rico (@tonidero)
* [Paywalls V2] Adds `TabsComponent` samples and tests (#2115) via JayShortway (@JayShortway)
* Ignores `RestorePurchasesDialog` previews using `IgnoreEmergeSnapshot` (#2116) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Adds `TabsComponentView` (#2114) via JayShortway (@JayShortway)
* Fixes "View field header collides with a variable" data binding error in PurchaseTester (#2119) via JayShortway (@JayShortway)
* feat: Add support for tracking customer center events (#2117) via Facundo Menzella (@facumenzella)
* [Paywalls V2] Adds `TabsComponentStyle` (#2113) via JayShortway (@JayShortway)
* [Paywalls V2] Adds deserialization of `TabsComponent` (#2101) via JayShortway (@JayShortway)
* [Paywalls V2] Implements Variables V2 (#2099) via JayShortway (@JayShortway)
* refactor: Introduce EventsManager to track events for different features (#2096) via Facundo Menzella (@facumenzella)
* Rename to Web Billing (#2094) via Antonio Borrero Granell (@antoniobg)
* [Paywalls V2] Fixes shadows drawing behind transparent components (#2112) via JayShortway (@JayShortway)
* Fix title not being reset after closing Feedback Survey (#2109) via Cesar de la Vega (@vegaro)
* Support for opening custom urls in Customer Center (#2107) via Cesar de la Vega (@vegaro)
* Prices in accept promotional offer button (#2104) via Cesar de la Vega (@vegaro)
* Customer Center use remote appearance config (#2102) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Use original paywall fallback when trying to use Footer modes in a Components paywall (#2106) via Toni Rico (@tonidero)
* [Paywalls V2] Add more `ImageComponentView` preview tests (#2103) via Toni Rico (@tonidero)
* [Paywalls V2] Add CarouselComponent page indicator animation (#2105) via Toni Rico (@tonidero)
* [Paywalls V2] Add `CarouselComponentView` (#2095) via Toni Rico (@tonidero)
* [Paywalls V2] Add `CarouselComponent` infrastructure (#2092) via Toni Rico (@tonidero)
* [Paywalls V2] Adds new price calculations needed for Variables V2 (#2098) via JayShortway (@JayShortway)
* [Paywalls V2] Preparation for Variables V2 (#2097) via JayShortway (@JayShortway)
* Promotional offers (#2011) via Cesar de la Vega (@vegaro)
* [Paywalls V2] No longer provides the entire `UiConfig` to `StyleFactory` (#2091) via JayShortway (@JayShortway)
* [Paywalls V2] Adds support for custom fonts (#2090) via JayShortway (@JayShortway)
* feat: Add basic customer center events (#2075) via Facundo Menzella (@facumenzella)
* Add support to manage non-Google purchases in Customer Center (#2067) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Add `TimelineComponentView` (#2083) via Toni Rico (@tonidero)
* [Paywalls V2] Process `TimelineComponent` overrides and state (#2082) via Toni Rico (@tonidero)
* [Paywalls V2] Cleans up after implementing color aliases (#2087) via JayShortway (@JayShortway)
* [Paywalls V2] Implements color aliases for backgrounds (#2086) via JayShortway (@JayShortway)
* `PaywallTesterApp` is no longer wrapped in a `Surface` (#2089) via JayShortway (@JayShortway)
* [Paywalls V2] Implements color aliases for shadows (#2085) via JayShortway (@JayShortway)
* [Paywalls V2] Implements color aliases for borders (#2084) via JayShortway (@JayShortway)
* [Paywalls V2] Implements color aliases for `TextComponent` (#2080) via JayShortway (@JayShortway)
* [Paywalls V2] Add `TimelineComponent` network parsing (#2047) via Toni Rico (@tonidero)
* [Paywalls V2] Implements color aliases for `ImageComponent` (#2079) via JayShortway (@JayShortway)
* [Paywalls V2] Implements color aliases for `IconComponent`  (#2078) via JayShortway (@JayShortway)
* Build `SubscriptionDetailsView` using `CustomerInfo` (#2057) via Cesar de la Vega (@vegaro)
* Some Material 3 updates to the `ManageSubscriptionsView` (#2072) via JayShortway (@JayShortway)
* [Paywalls V2] Implements color aliases for `StackComponent` (#2076) via JayShortway (@JayShortway)
* Fixes compilation of `IconComponentView`. (#2073) via JayShortway (@JayShortway)
* [Paywalls V2] Make `edgeToEdge` top/bottom badge extend to entire stack background (#2070) via Toni Rico (@tonidero)
* [Paywalls V2] Parses `UiConfig` (#2068) via JayShortway (@JayShortway)
* [Paywalls V2] Add `IconComponent` (#2071) via Toni Rico (@tonidero)
* [Paywalls V2] Badge: Handle main stack border width correctly in overlay and nested badge styles (#2069) via Toni Rico (@tonidero)
* [Paywalls V2] Add `edgeToEdge` badge trailing/leading style layout (#2054) via Toni Rico (@tonidero)
* [Paywalls V2] Adds support for fallback components (#2064) via JayShortway (@JayShortway)

## 8.11.0
## RevenueCat SDK
### ✨ New Features
* Add `subscriptionsByProductIdentifier` to `CustomerInfo` (#2052) via Cesar de la Vega (@vegaro)
### 🐞 Bugfixes
* Fix `OwnershipType` enum serialization (#2061) via Cesar de la Vega (@vegaro)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Allow repurchasing custom packages (#2044) via Toni Rico (@tonidero)

### 🔄 Other Changes
* [Paywalls V2] Do not attempt to purchase if currently subscribed (#2062) via JayShortway (@JayShortway)
* [Trusted Entitlements] Enable `Trusted Entitlements` by default (#2050) via Toni Rico (@tonidero)
* [Trusted Entitlements] Do not clear CustomerInfo upon enabling Trusted Entitlements (#2049) via Toni Rico (@tonidero)
* [Paywalls V2] Removes `MaskShape.Pill` in favor of `MaskShape.Circle`. (#2063) via JayShortway (@JayShortway)
* [Paywalls V2] Font sizes are integers now. (#2059) via JayShortway (@JayShortway)
* [Paywalls V2] Handles intro offer eligibility overrides (#2058) via JayShortway (@JayShortway)
* [Paywalls V2] Implements `Convex` and `Concave` image masks (#2055) via JayShortway (@JayShortway)
* [Paywalls V2] Add new `ImageComponent` properties (#2056) via Toni Rico (@tonidero)
* [Paywalls V2] Add `Badge`'s `nested` style layout (#2041) via Toni Rico (@tonidero)
* [Paywalls V2] Add `Badge`'s `edgeToEdge` `Top`/`Bottom` alignment style layout (#2039) via Toni Rico (@tonidero)
* [Paywalls V2] Various `PaywallViewModel` fixes and tests (#2051) via JayShortway (@JayShortway)
* [Paywalls V2] Fixes minimum spacing when distribution is `SPACE_BETWEEN`, `SPACE_AROUND` or `SPACE_EVENLY` (#2053) via JayShortway (@JayShortway)
* [Paywalls V2] Correctly determines when to show or hide decimals for prices (#2048) via JayShortway (@JayShortway)
* [Paywalls V2] `TextComponentView` uses the correct `Package` for variable values (#2042) via JayShortway (@JayShortway)
* [Paywalls V2] Adds Custom Tabs to support in-app browser URL destinations (#2035) via JayShortway (@JayShortway)
* Update `agp` to 8.8.0 (#2045) via Toni Rico (@tonidero)
* [Paywalls V2] Add `Badge`'s `overlay` style layout (#2009) via Toni Rico (@tonidero)
* [Paywalls V2] Implements all button actions (#2034) via JayShortway (@JayShortway)
* Convert error message property into computed property (#2038) via Toni Rico (@tonidero)

## 8.10.8
## RevenueCat SDK
### 📦 Dependency Updates
* Updates the Play Billing Library to 7.1.1. (#2032) via JayShortway (@JayShortway)

### 🔄 Other Changes
* [Paywalls V2] Fixes click consumption in text buttons (#2033) via JayShortway (@JayShortway)
* [Paywalls V2] Handles gradient percentages in the 0..100 range (#2030) via JayShortway (@JayShortway)
* [Paywalls V2] Add `Badge` property to StackComponent (#2003) via Toni Rico (@tonidero)
* [Paywalls V2] Improves image previews (#2029) via JayShortway (@JayShortway)
* Make `PurchasesError` `java.io.Serializable` (#2031) via Toni Rico (@tonidero)
* [Paywalls V2] Fixes `ImageComponentView` size when axes are Fit and Fixed (#2024) via JayShortway (@JayShortway)
* [Paywalls V2] Image backgrounds support `fit_mode` and `color_overlay` (#2021) via JayShortway (@JayShortway)
* [Paywalls V2] Fixes various rendering issues (#2020) via JayShortway (@JayShortway)
* [Paywalls V2] Fixes various deserialization issues (#2018) via JayShortway (@JayShortway)
* [Paywalls V2] Simplifies validation of `PaywallComponentsData` (#2017) via JayShortway (@JayShortway)
* [Paywalls V2] Moves click handling from `ButtonComponentStyle` to `ButtonComponentView` (#2016) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `PackageComponentView` (#2014) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `ImageComponentState` and override functionality (#2012) via JayShortway (@JayShortway)

## 8.10.7
## RevenueCat SDK
### 🐞 Bugfixes
* improvements for fr translations (#2019) via Andy Boedo (@aboedo)

### 🔄 Other Changes
* Feedback Surveys (#2010) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Fixes previews (#2015) via JayShortway (@JayShortway)
* [Paywalls V2] Moves validation logic to the Loading phase (#2007) via JayShortway (@JayShortway)
* Add Cancel subscriptions support  (#2008) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Localizations are kept in a NonEmptyMap (#2001) via JayShortway (@JayShortway)
* [Paywalls V2] `TextComponentState` handles locale changes (#2000) via JayShortway (@JayShortway)
* [Paywalls V2] Some minor cleanup (#1994) via JayShortway (@JayShortway)
* [Paywalls V2] `StackComponentView` handles overrides with `StackComponentState` (#1993) via JayShortway (@JayShortway)
* Customer Center restores [CC-2] (#1999) via Cesar de la Vega (@vegaro)
* [Paywalls V2] Add more image component previews to test parent being smaller than image size (#2004) via Toni Rico (@tonidero)
* [Paywalls V2] Add `PurchaseButtonComponent` support (#2002) via Toni Rico (@tonidero)
* Build Customer Center from JSON (#1998) via Cesar de la Vega (@vegaro)
* Fix missing import after PR merge conflict (#1997) via Toni Rico (@tonidero)
* [Paywalls V2] Add `StickyFooterComponentView` (#1991) via Toni Rico (@tonidero)
* [Paywalls V2] `TextComponentView` handles overrides with `TextComponentState` (#1989) via JayShortway (@JayShortway)

## 8.10.6
## RevenueCat SDK
### 📦 Dependency Updates
* Bump fastlane from 2.225.0 to 2.226.0 (#1973) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `3b1e7cf` to `4ee8579` (#1980) via dependabot[bot] (@dependabot[bot])

### 🔄 Other Changes
* [Paywalls V2] Fixes previews of `ButtonComponentView`, `StackComponentView` and `TextComponentView` (#1992) via JayShortway (@JayShortway)
* [Paywalls V2] Adds a `FLAG_PAYWALL_COMPONENTS` build flag (#1990) via JayShortway (@JayShortway)
* [Paywalls V2] Moves more state to `PaywallState` (#1988) via JayShortway (@JayShortway)
* [PaywallsV2] Improve `ButtonComponentView` to handle disabling the button and add `PurchasePackage` action (#1984) via Toni Rico (@tonidero)
* [Paywalls V2] `TextComponentStyle` no longer needs a Composable context (#1986) via JayShortway (@JayShortway)
* Make web redemption link APIs stable (#1985) via Toni Rico (@tonidero)
* [WEB-1757] Handle new backend error codes that may show in the redemption endpoint (#1987) via Toni Rico (@tonidero)
* [Paywalls V2] Stack background, borders and shadows update depending on the theme (#1982) via JayShortway (@JayShortway)
* [Paywalls V2] Fixes `TextComponentView`'s  font size (#1981) via JayShortway (@JayShortway)
* [Paywalls V2] Various minor fixes (#1979) via JayShortway (@JayShortway)
* [Paywalls V2] Adds support to PaywallsTester (#1978) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `PaywallComponentsData` to `Offering` (#1977) via JayShortway (@JayShortway)
* Parse web redemption link strings more defensively (#1976) via Toni Rico (@tonidero)
* Add web redemption parse method for strings to support hybrids (#1972) via Toni Rico (@tonidero)

## 8.10.5
## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix multi-tier template to allow optional header image (#1971) via Josh Holtz (@joshdholtz)

### 🔄 Other Changes
* [Paywalls V2] Adds first version of `LoadedPaywallComponents` (#1970) via JayShortway (@JayShortway)
* [Paywalls V2] Add `ButtonComponentView` (#1963) via Toni Rico (@tonidero)
* [Paywalls V2] Adds `PaywallState.Loaded.Components` (#1969) via JayShortway (@JayShortway)
* [Paywalls V2] Adds image background tests (#1967) via JayShortway (@JayShortway)
* [Paywalls V2] `TextComponentView` updates when the theme changes (#1966) via JayShortway (@JayShortway)
* [Paywalls V2] Adds a `StyleFactory` (#1965) via JayShortway (@JayShortway)
* [EXTERNAL] fix: update polish translations (#1919) via @radko93 (#1964) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `ImageComponentView` (#1959) via Toni Rico (@tonidero)
* WebPurchaseRedemption: Rename `AlreadyRedeemed` result to `PurchaseBelongsToOtherUser` (#1962) via Toni Rico (@tonidero)
* [Paywalls V2] Extends support for blurred shadows to all Android versions (#1957) via JayShortway (@JayShortway)

## 8.10.4
## RevenueCat SDK
### 🐞 Bugfixes
* Paywalls: Update Finnish "restore" localization (#1918) via Jeffrey Bunn (@Jethro87)

### 🔄 Other Changes
* [Paywalls V2] Adds `StackComponentView` (#1956) via JayShortway (@JayShortway)
* Avoid generating documentation for symbols annotated with `@InternalRevenueCatAPI` (#1958) via JayShortway (@JayShortway)
* [Paywalls V2] Preparation for `StackComponentView` (#1954) via JayShortway (@JayShortway)
* [Paywalls V2] Adds borders and image backgrounds (#1953) via JayShortway (@JayShortway)
* [Paywalls V2] Adds support for shadows (#1952) via JayShortway (@JayShortway)
* [Paywalls V2] Adds override system via `PresentedPartial` (#1948) via JayShortway (@JayShortway)
* Add reachability tests to integration tests (#1955) via Toni Rico (@tonidero)
* [Paywalls V2] Add support for markdown in text component (#1951) via Toni Rico (@tonidero)
* Modify intent extension API to parse redemption links to mimick iOS (#1949) via Toni Rico (@tonidero)
* [Paywalls V2] Adds `TextComponentView` (#1941) via JayShortway (@JayShortway)

## 8.10.3
## RevenueCat SDK
### 🐞 Bugfixes
* Uses `Sequence` instead of `Stream` to avoid errors due to unavailable Java 8 APIs (#1943) via JayShortway (@JayShortway)

### 🔄 Other Changes
* Increase integration test timeout (#1946) via Toni Rico (@tonidero)
* Removes `@RequiresApi(N)` from `FileHelper` and related classes (#1944) via JayShortway (@JayShortway)
* [Paywalls V2] Minimizes Java API (#1942) via JayShortway (@JayShortway)
* [Paywalls V2] Makes `TextComponent` public (#1939) via JayShortway (@JayShortway)
* Introduces an `@InternalRevenueCatAPI` annotation (#1938) via JayShortway (@JayShortway)
* [Paywalls V2] Moves any non-component file to a new `common` package. (#1937) via JayShortway (@JayShortway)
* [Paywalls V2] `LocalizationKey` is an inline value class now. (#1936) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `PaywallComponentsData` (#1935) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `StickyFooterComponent` (#1934) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `PurchaseButtonComponent` (#1933) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `PackageComponent` (#1932) via JayShortway (@JayShortway)
* Ensure the correct error message is shown when failing to open a Uri in paywalls (#1922) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `ButtonComponent` (#1931) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `StackComponent` (#1930) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `ComponentOverrides` (#1929) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `ImageComponent` (#1928) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `TextComponent` (#1927) via JayShortway (@JayShortway)
* [Paywalls V2] Adds all enum properties (#1926) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `SizeConstraints`, `Size`, `Padding` and `Shadow` properties (#1925) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `CornerRadiuses`, `Shape` and `MaskShape` properties (#1924) via JayShortway (@JayShortway)
* [Paywalls V2] Adds `ImageUrls` and `ColorInfo` properties (#1923) via JayShortway (@JayShortway)

## 8.10.2
## RevenueCat SDK
### 🐞 Bugfixes
* Catch `NoSuchMethodError` on Ads library (#1914) via Cesar de la Vega (@vegaro)

## 8.10.1
## RevenueCatUI SDK
### 🐞 Bugfixes
* Handle `IllegalArgumentException` when opening a Uri in the paywalls (#1904) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Create sample web purchase redemption app (#1908) via Toni Rico (@tonidero)
* Add extra error cases for web purchases redemptions (#1899) via Toni Rico (@tonidero)
* Use new web redemption endpoint (#1903) via Toni Rico (@tonidero)

## 8.10.0
## RevenueCat SDK
### ✨ New Features
* Add `tenjinAnalyticsInstallationId` setter property (#1897) via Toni Rico (@tonidero)
### 🐞 Bugfixes
* [Fix] Consider a network error as not successfully synced for paywall events (#1900) via Mark Villacampa (@MarkVillacampa)

### 🔄 Other Changes
* [Paywalls] Synchronize paywall events on app backgrounding and after a purchase (#1901) via Mark Villacampa (@MarkVillacampa)
* Dispatcher catches and rethrows Throwable instead of Exception to avoid swallowing errors (#1894) via JayShortway (@JayShortway)

## 8.9.0
## RevenueCat SDK
### ✨ New Features
* [Experimental] Web purchase redemption (#1889) via Toni Rico (@tonidero)
### 🐞 Bugfixes
* Keeps the org.json package. (#1891) via JayShortway (@JayShortway)
### 📦 Dependency Updates
* Bump rexml from 3.3.8 to 3.3.9 (#1892) via dependabot[bot] (@dependabot[bot])
* Bump danger from 9.5.0 to 9.5.1 (#1885) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.224.0 to 2.225.0 (#1884) via dependabot[bot] (@dependabot[bot])

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix application of modifiers in `Markdown` component (#1893) via Toni Rico (@tonidero)

### 🔄 Other Changes
* [CI] Allow publishing snapshot releases manually from branches (#1888) via Toni Rico (@tonidero)
* Detekt auto-fixes (#1886) via Toni Rico (@tonidero)

## 8.8.2
### 🔄 Other Changes
* Adds X-Is-Debug-Build header (#1873) via JayShortway (@JayShortway)

## 8.8.1
## RevenueCat SDK
### 🐞 Bugfixes
* Save SDK configuration on paywall activity so it can reconfigure automatically (#1872) via Toni Rico (@tonidero)
### 📦 Dependency Updates
* Bump fastlane from 2.223.1 to 2.224.0 (#1870) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `5b2e35c` to `3b1e7cf` (#1865) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.222.0 to 2.223.1 (#1860) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `55a0455` to `5b2e35c` (#1858) via dependabot[bot] (@dependabot[bot])

### 🔄 Other Changes
* [CustomerCenter] Fix help path deserializing when unknown type (#1869) via Toni Rico (@tonidero)
* [CustomerCenter] Create `CustomerCenter` composable and view model with some initial UI (#1867) via Toni Rico (@tonidero)
* [CustomerCenter] Add networking layer and models (#1859) via Toni Rico (@tonidero)
* [CustomerCenter] Adds SubscriptionDetailsView (#1863) via JayShortway (@JayShortway)

## 8.8.0
## RevenueCat SDK
### ✨ New Features
* Add `kochava` integration (#1844) via Toni Rico (@tonidero)

## RevenueCatUI SDK
### 🐞 Bugfixes
* Fix multiple paywalls display issues (#1854) via Toni Rico (@tonidero)
* Fix interaction not disabled during purchases (#1850) via Toni Rico (@tonidero)
* Fix crash if activity finished while calculating presentation logic (#1846) via Toni Rico (@tonidero)

### 🔄 Other Changes
* Adds some more test cases validating {{ total_price_and_per_month }} for quarterly packages.  (#1853) via JayShortway (@JayShortway)
* Converts CustomEntitlementComputationSample's Gradle files to Kotlin (#1852) via JayShortway (@JayShortway)
* Converts MagicWeatherCompose's Gradle files to Kotlin (#1851) via JayShortway (@JayShortway)
* [EXTERNAL] Wireup Emerge gradle plugin config for PR snapshot diffs (#1841) by @rbro112 (#1843) via Toni Rico (@tonidero)
* Bump fastlane-plugin-revenuecat_internal from `5140dbc` to `55a0455` (#1845) via Cesar de la Vega (@vegaro)

## 8.7.2
### Bugfixes
* Fixes a Paywall Template 7 crash when none of the tiers have any available products. (#1834) via JayShortway (@JayShortway)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `85e1c83` to `5140dbc` (#1835) via dependabot[bot] (@dependabot[bot])
### Other Changes
* [EXTERNAL] Add Emerge snapshot testing (#1785) by @rbro112 (#1831) via Toni Rico (@tonidero)

## 8.7.1
### Bugfixes
* [EXTERNAL] Fixes Amazon subscription period parsing (#1813) by @tessmerandre (#1828) via Toni Rico (@tonidero)
### Other Changes
* [Diagnostics] Send backend_error_code in http request failures if available (#1825) via Toni Rico (@tonidero)

## 8.7.0
### New Features
* Paywalls can use custom in-app purchase/restore code (#1777) via James Borthwick (@jamesrb1)
### Bugfixes
* [Paywalls] Add spacing between paragraphs and make text go full width so text align applies (#1824) via Josh Holtz (@joshdholtz)
### Dependency Updates
* Bump rexml from 3.3.4 to 3.3.6 (#1823) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `4c4b8ce` to `85e1c83` (#1812) via dependabot[bot] (@dependabot[bot])
* Adds Detekt rules for Compose. Updates detekt to 1.23.6. (#1822) via JayShortway (@JayShortway)
### Other Changes
* Converts MagicWeather's Gradle files to Kotlin (#1821) via JayShortway (@JayShortway)

## 8.6.0
### Dependency updates
* Update `compose-bom` to 2024.08.00 (#1817) via Toni Rico (@tonidero)
### Other Changes
* Update debug view snapshot tests (#1819) via Toni Rico (@tonidero)

## 8.5.0
### New Features
* [Paywalls] Add default locale (#1809) via Josh Holtz (@joshdholtz)
* Support to round+truncate prices displayed on paywalls for backend-specified countries (#1806) via James Borthwick (@jamesrb1)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `d5f0742` to `4c4b8ce` (#1807) via dependabot[bot] (@dependabot[bot])
* Bump danger from 9.4.3 to 9.5.0 (#1802) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Publish paywall tester on each release (#1803) via Toni Rico (@tonidero)

## 8.4.0
### New Features
* Adds pricePerPeriod functions to PricingPhase (#1789) via JayShortway (@JayShortway)
### Dependency Updates
* Bump rexml from 3.2.9 to 3.3.2 (#1788) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.221.1 to 2.222.0 (#1797) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Adds the baseline file to the Detekt IntelliJ plugin settings. (#1798) via JayShortway (@JayShortway)
* Adds the Detekt IntelliJ plugin settings to version control. (#1796) via JayShortway (@JayShortway)
* Diagnostics: Remove unused anonymizer (#1795) via Toni Rico (@tonidero)

## 8.3.1
### RevenueCatUI
* [Paywalls] Fix `RemoteImage` flicker on activity changes (#1791) via Toni Rico (@tonidero)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `5f55466` to `d5f0742` (#1787) via dependabot[bot] (@dependabot[bot])
* Updates Gradle (8.9), AGP (8.5.1) and maven.publish (0.28.0) (#1783) via JayShortway (@JayShortway)

## 8.3.0
### RevenueCatUI
* Added new paywall template to support multiple tiered subscriptions (#1720) via Josh Holtz (@joshdholtz)

## 8.2.1
### Bugfixes
* Attempt to fix ANRs by moving some tasks during configure to background (#1772) via Cesar de la Vega (@vegaro)
* Use trimmed API key (#1768) via Toni Rico (@tonidero)
### Other Changes
* Remove leftovers `ExperimentalPreviewRevenueCatUIPurchasesAPI` (#1778) via Cesar de la Vega (@vegaro)
* Update migration docs adding back support for `DEFERRED` upgrades (#1774) via Toni Rico (@tonidero)
* Add 7.12.0 to CHANGELOG (#1769) via Toni Rico (@tonidero)

## 8.2.0
### New Features
* Add `DEFERRED` replacement mode (#1751) via Toni Rico (@tonidero)
### Bugfixes
* Use correct product context with `DEFERRED` purchases (#1766) via Toni Rico (@tonidero)
* Call callbacks on `DEFERRED` purchases (#1764) via Toni Rico (@tonidero)
### Dependency Updates
* Bump fastlane from 2.221.0 to 2.221.1 (#1758) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Adds .aiexclude (#1762) via JayShortway (@JayShortway)

## 8.1.0
### New Features
* `Amazon`: Add getAmazonLWAConsentStatus method to support Quick Subscribe (#1666) via Mark Villacampa (@MarkVillacampa)
### Bugfixes
* Makes `ITEM_NOT_OWNED` message more clear when restoring and acknowledging/consuming (#1757) via Cesar de la Vega (@vegaro)
* Support ISO8601-2 period durations (#1756) via Toni Rico (@tonidero)
* Paywalls: Add bottom padding when there are no buttons in footer (#1750) via Toni Rico (@tonidero)
### Dependency Updates
* Bump fastlane from 2.220.0 to 2.221.0 (#1755) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Update test lane to require active entitlements (#1754) via Toni Rico (@tonidero)
* SDK-3482 Updates various orbs and images (#1752) via JayShortway (@JayShortway)
* Update observermode docs URLs (#1721) via JayShortway (@JayShortway)
* Remove unneeded Android Lollipop version checks (#1749) via Toni Rico (@tonidero)

## 8.0.0
For a full migration guide check [v8-MIGRATION.md](migrations/v8-MIGRATION.md)

### Breaking Changes
* Support BC7 (#1737) via Toni Rico (@tonidero)

#### New APIs:
- `SubscriptionOption.installmentInfo` which contains information about installment plans you might want to display in your paywall.
- `PurchasesConfiguration.pendingTransactionsForPrepaidPlansEnabled` allows to enable pending prepaid subscriptions.

#### Breaking changes
- Increase min Sdk to 21. This was increased in BC7
- Increase min kotlin version to 1.7.0
- Remove `UpgradeInfo`
- Remove all `purchasePackage` and `purchaseProduct` methods using `UpgradeInfo`. If you want to perform upgrades/downgrades, please migrate to use the `purchase(PurchaseParams)` method, which has options to perform that operation.

### Other Changes
* Bump kotlin to 1.8 (#1726)

## 7.12.0
### New features
* Add `DEFERRED` replacement mode (#1751) via Toni Rico (@tonidero)
### Bugfixes
* Call callbacks on DEFERRED purchases (#1764) via Toni Rico (@tonidero)
* Use correct product context with DEFERRED purchases (#1766) via Toni Rico (@tonidero)

## 7.11.1
### Behavior Changes
* Stops collecting the ANDROID_ID. (#1729) via JayShortway (@JayShortway)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `8ec0072` to `5f55466` (#1722) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Diagnostics: sync only on first activity foregrounded (#1728) via Toni Rico (@tonidero)
* Adds 6.9.8 to the changelog. (#1731) via JayShortway (@JayShortway)
* Remove internal ObserverMode mentions (#1710) via JayShortway (@JayShortway)
* Deprecate observerMode in favor of purchasesAreCompletedBy (#1708) via JayShortway (@JayShortway)
* Set INFORMATIONAL trusted entitlements mode as the default in the purchase tester app (#1716) via Toni Rico (@tonidero)
* Remove `force-release-without-waiting-for-tests` job (#1719) via Cesar de la Vega (@vegaro)
* Fix purchase tester offerings not reloading (#1715) via Toni Rico (@tonidero)

## 7.11.0
### New Features
* Support non consumable products (#1697) via Toni Rico (@tonidero)
### Bugfixes
* Fix non-consumables not getting acknowledged (#1709) via Cesar de la Vega (@vegaro)
* Fix bad copy in log message (#1702) via Andy Boedo (@aboedo)
### Dependency Updates
* Bump amazon SDK version to 3.0.5 (#1713) via Mark Villacampa (@MarkVillacampa)
* Bump rexml from 3.2.6 to 3.2.8 (#1701) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `dd5e21f` to `8ec0072` (#1696) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Fix offline integration tests (#1704) via Toni Rico (@tonidero)
* Do not consume IAPs when backend returns 4xx errors (#1699) via Toni Rico (@tonidero)
* Update fastlane plugin and fix docs index path (#1695) via Toni Rico (@tonidero)
* Add trigger_bump lane (#1692) via Cesar de la Vega (@vegaro)

## 7.10.1
### Bugfixes
* Checks if callback has already been called in `canMakePayments` (#1690) via Cesar de la Vega (@vegaro)
* `Paywalls`: Update Norwegian "restore" localization (#1688) via Josh Holtz (@joshdholtz)
### Other Changes
* Make clearing diagnostics file happen during tracking (#1685) via Toni Rico (@tonidero)
* Add new diagnostics events for diagnostics (#1684) via Toni Rico (@tonidero)

## 7.10.0
### New Features
* Update BillingClient version to 6.2.1 (#1680) via Cesar de la Vega (@vegaro)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `f88dcd4` to `dd5e21f` (#1686) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `1e62420` to `f88dcd4` (#1681) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Only update docs index on latest stable releases (#1676) via Toni Rico (@tonidero)

## 7.9.0
### New Features
* Paywalls: Allow closed button color to be configured (#1674) via Josh Holtz (@joshdholtz)
### Other Changes
* Add offline entitlements diagnostics events (#1671) via Toni Rico (@tonidero)

## 7.8.2
### Dependency Updates
* Bump fastlane from 2.219.0 to 2.220.0 (#1668) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Add store entry for External Purchases API (#1664) via Mark Villacampa (@MarkVillacampa)
* Remove confusing placements error log (#1670) via Toni Rico (@tonidero)
* Improve diagnostics data tracking (#1651) via Toni Rico (@tonidero)

## 7.8.1
### Other Changes
* Update android executor to a non-deprecated tag (#1659) via Cesar de la Vega (@vegaro)
* Add `RC_BILLING` store  (#1657) via Toni Rico (@tonidero)

## 7.8.0
### New Features
* Create AssetFont (#1650) via Cesar de la Vega (@vegaro)

## 7.7.3
### RevenueCatUI
* Add space to title in Template 5 (#1652) via Cesar de la Vega (@vegaro)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `9c82c7a` to `8d4d9b1` (#1647) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Correctly support RGBA colors (#1649) via Toni Rico (@tonidero)
* Create android test apps to test Android SDK regressions (#1648) via Toni Rico (@tonidero)

## 7.7.2
### Other Changes
* Revert to previous androidx core version (1.8.0) (#1640) via Toni Rico (@tonidero)
* Add 6.9.7 to changelog (#1639) via Cesar de la Vega (@vegaro)

## 7.7.1
### Bugfixes
* Fix amazon zero price (#1634) via Cesar de la Vega (@vegaro)

## 7.7.0
### New Features
* Make `PresentedOfferingContext` public (#1630) via Josh Holtz (@joshdholtz)
* New `syncAttributesAndOfferingsIfNeeded` method (#1626) via Josh Holtz (@joshdholtz)
* Add targeting to `PresentedOfferingContext` (#1628) via Josh Holtz (@joshdholtz)
* Add `getCurrentOffering(forPlacement: String)` to `Offerings` (#1604) via Josh Holtz (@joshdholtz)
### Other Changes
* Paywalls: Improve reliability in case the state changes from loaded to a different state (#1620) via Toni Rico (@tonidero)

## 7.6.0
### New Features
* Add setDisplayDismissButton to PaywallView (#1608) via Cesar de la Vega (@vegaro)
### Bugfixes
* Fix runtime crash when using amazon and targetting android 14 (#1622) via Toni Rico (@tonidero)
* Paywalls: No-op on all view model methods in the Loading paywall screen (#1617) via Toni Rico (@tonidero)
* Fix safe insets on full screen (#1613) via Cesar de la Vega (@vegaro)
### Other Changes
* Change default paywall background with a lower quality image (#1623) via Toni Rico (@tonidero)
* Fix load shedder integration tests (#1618) via Cesar de la Vega (@vegaro)
* Refactor `presentedOfferingIdentifier` into `presentedOfferingContext` object (#1612) via Toni Rico (@tonidero)
* [External] Update russian and kazakh translations (#1577 by @janbolat) (#1616) via Toni Rico (@tonidero)

## 7.5.2
### RevenueCatUI
* Paywalls: Call `PaywallDialog` dismiss handler after successful restore if needed (#1610) via Toni Rico (@tonidero)

## 7.5.1
### Bugfixes
* Fix serialization proguard rules (#1606) via Cesar de la Vega (@vegaro)
* Fix paywall POST receipt data for paywall revision (#1605) via Josh Holtz (@joshdholtz)
### Other Changes
* `Paywalls`: add test coverage for locales with different region (#1600) via NachoSoto (@NachoSoto)

## 7.5.0
### New Features
* [EXTERNAL] Exposing fontprovider setter in `PaywallView` and `PaywallFooterView` by @Jjastiny (#1589) via Toni Rico (@tonidero)
### RevenueCatUI
* `Paywalls`:  add 4 new variables (#1599) via NachoSoto (@NachoSoto)
### Bugfixes
* Catch Exception instead of only IllegalArgumentException when decoding paywallData (#1601) via Cesar de la Vega (@vegaro)
* Revert making PaywallFooterView an AbstractComposeView (#1598) via Cesar de la Vega (@vegaro)
* Add missing forwarding to `PaywallListener.onPurchaseCancelled` (#1590) via Cesar de la Vega (@vegaro)
### Dependency Updates
* Bump danger from 9.4.2 to 9.4.3 (#1597) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Update CHANGELOG with 6.9.6 release notes (#1596) via Toni Rico (@tonidero)

## 7.4.1
### RevenueCatUI
* `Paywalls`: fix template 5 title alignment (#1585) via NachoSoto (@NachoSoto)
* `Paywalls`: replace `TextAlign.Left` with `TextAlign.Start` to better support RTL (#1584) via NachoSoto (@NachoSoto)
* Paywall views: Support updating options state after initial layout (#1582) via Toni Rico (@tonidero)
* `Paywalls`: improve `PaywallData.configForLocale()` disambiguation (#1579) via NachoSoto (@NachoSoto)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `e6ba247` to `9c82c7a` (#1583) via dependabot[bot] (@dependabot[bot])
### Other Changes
* `OfferingsFactory`: debug logs when creating `Offerings` (#1576) via NachoSoto (@NachoSoto)
* `Paywalls`: log error when creating `PaywallState.Error` (#1574) via NachoSoto (@NachoSoto)

## 7.4.0
### New Features
* Add name property to StoreProduct (#1567) via Toni Rico (@tonidero)
### RevenueCatUI
* Fix paywall product name variable to not include app name (#1569) via Toni Rico (@tonidero)
### Bugfixes
* Use activity instead of context to calculate window size (#1570) via Toni Rico (@tonidero)
### Other Changes
* `VariableProcessor`: fix tests (#1572) via NachoSoto (@NachoSoto)

## 7.3.6
### RevenueCatUI
* `Paywalls`: improve template 5 layout for long product names (#1564) via NachoSoto (@NachoSoto)

## 7.3.5
### Bugfixes
* Revert google ads library bump to remove `AD_ID` permission (#1561) via Toni Rico (@tonidero)

## 7.3.4
### RevenueCatUI
* `Paywalls`: improve error display (#1558) via NachoSoto (@NachoSoto)
* Fix paywall dialog composable sizing issues (#1556) via Toni Rico (@tonidero)
* `Paywalls`: improve landscape layout on all templates (#1551) via NachoSoto (@NachoSoto)
### Bugfixes
* Fix AmazonConfiguration for Java projects (#1554) via Cesar de la Vega (@vegaro)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `0ddee10` to `e6ba247` (#1557) via dependabot[bot] (@dependabot[bot])

## 7.3.3
### Bugfixes
* Fix NullPointerException issues getting advertising id (#1550) via Toni Rico (@tonidero)
### Dependency Updates
* Bump fastlane from 2.218.0 to 2.219.0 (#1549) via dependabot[bot] (@dependabot[bot])

## 7.3.2
### RevenueCatUI
* PaywallActivityLauncher: Add callback indicating whether the paywall was displayed when presented conditionally to an entitlement identifier (#1542) via Toni Rico (@tonidero)
* Report restore errors when using PaywallActivityLauncher (#1544) via Toni Rico (@tonidero)
* Remove scroll in Template 2 and 5 in Footer mode (#1545) via Cesar de la Vega (@vegaro)
### Bugfixes
* Opens PaywallFooterView (#1541) via Cesar de la Vega (@vegaro)
### Dependency Updates
* Bump fastlane from 2.217.0 to 2.218.0 (#1543) via dependabot[bot] (@dependabot[bot])

## 7.3.1
### RevenueCatUI
* `Paywalls`: `PurchaseCancelledError` sends `onPurchaseCancelled` instead of an error (#1538) via NachoSoto (@NachoSoto)
* Paywalls: add Chinese from mainland China (#1537) via Andy Boedo (@aboedo)

## 7.3.0
### RevenueCatUI
* Add `launchIfNeeded` with `offeringIdentifier` (#1533) via Cesar de la Vega (@vegaro)
* Hide action bar from paywall activity (#1532) via Toni Rico (@tonidero)
* Paywalls: improve Chinese localization (#1529) via Andy Boedo (@aboedo)
### Other Changes
* Wait for tests to pass when deploying (#1521) via Cesar de la Vega (@vegaro)

## 7.2.9
### RevenueCatUI
* Paywalls: fix empty description when using custom package type and Offer Period (#1519) via Andy Boedo (@aboedo)
### Bugfixes
* Disable close button when action is in progress (#1528) via Cesar de la Vega (@vegaro)
### Dependency Updates
* Bump danger from 9.4.1 to 9.4.2 (#1527) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Add revenuecatui docs to reference docs (#1526) via Toni Rico (@tonidero)

## 7.2.8
### RevenueCatUI
* `Paywalls`: fix traditional chinese string (#1522) via NachoSoto (@NachoSoto)
* `Paywalls`: use `webp` images (#1520) via NachoSoto (@NachoSoto)

## 7.2.7
### RevenueCatUI
* Paywalls: Add `PaywallFooterView` (#1509) via Toni Rico (@tonidero)
* Paywalls: Remove `PaywallActivity` theme to pickup application's theme by default (#1511) via Toni Rico (@tonidero)
* Paywalls: Auto-close paywall activity if restore grants required entitlement identifier (#1507) via Toni Rico (@tonidero)
### Bugfixes
* Improve pricePerYear price calculation precision (#1515) via Toni Rico (@tonidero)
* Improve price per month accuracy for weekly subscriptions (#1504) via Andy Boedo (@aboedo)
### Dependency Updates
* Bump danger from 9.4.0 to 9.4.1 (#1512) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Remove unnecessary appInBackground parameters (#1508) via Cesar de la Vega (@vegaro)
* Create `PurchasesStateProvider` (#1502) via Cesar de la Vega (@vegaro)

## 7.2.6
### Bugfixes
* Fix white line around buttons in Template 4 (#1499) via Cesar de la Vega (@vegaro)
### Performance Improvements
* Avoid creating threads when dispatching tasks (#1496) via Toni Rico (@tonidero)
### Other Changes
* Refactor QueryPurchasesUseCase and adds QueryPurchasesByTypeUseCase (#1495) via Cesar de la Vega (@vegaro)
* Fixes on `update_snapshots_repo` (#1501) via Cesar de la Vega (@vegaro)
* Fixes on generate_snapshots_RCUI lane (#1500) via Cesar de la Vega (@vegaro)
* Fix integration tests (#1498) via Toni Rico (@tonidero)
* Cleanup warnings in AcknowledgePurchaseUseCaseTest (#1497) via Cesar de la Vega (@vegaro)
* Add AcknowledgePurchaseUseCase (#1492) via Cesar de la Vega (@vegaro)
* Refactor findPurchaseInPurchaseHistory (#1493) via Cesar de la Vega (@vegaro)
* ConsumePurchaseUseCase (#1487) via Cesar de la Vega (@vegaro)
* Add retries with backoff and different treatment to SERVICE_UNAVAILABLE (#1490) via Cesar de la Vega (@vegaro)

## 7.2.5
### RevenueCatUI
* `Paywalls`: Fix Turkish translation (#1478) via iremkaraoglu (@iremkaraoglu)
### Bugfixes
* Check diagnostics file size in background thread (#1488) via Toni Rico (@tonidero)
### Dependency Updates
* Update Billing client to 6.1.0 (#1481) via Toni Rico (@tonidero)
### Other Changes
* Add retries to queryPurchases (#1460) via Cesar de la Vega (@vegaro)
* Initialize shared preferences lazily (#1489) via Toni Rico (@tonidero)
* Create a BaseBillingUseCaseTest (#1486) via Cesar de la Vega (@vegaro)
* Add retries to queryPurchaseHistoryAsync (#1448) via Cesar de la Vega (@vegaro)
* Add `X-Storefront` header to requests (#1484) via Toni Rico (@tonidero)
* Paywalls: Add paywalls UI tests (#1470) via Toni Rico (@tonidero)
* Use state listener in Amazon store (#1483) via Toni Rico (@tonidero)
* Add method to get storefront for Google and Amazon stores (#1482) via Toni Rico (@tonidero)
* Add retries to queryProductDetailsAsync (#1444) via Cesar de la Vega (@vegaro)

## 7.2.4
### Bugfixes
* Prevents queryPurchases from being called twice (#1468) via Cesar de la Vega (@vegaro)
### Dependency Updates
* Bump fastlane from 2.216.0 to 2.217.0 (#1475) via dependabot[bot] (@dependabot[bot])
* Bump danger from 9.3.2 to 9.4.0 (#1474) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Fix flaky test in BillingWrapperTest (#1477) via Cesar de la Vega (@vegaro)
* Update AGP to 8.1.3 (#1476) via Toni Rico (@tonidero)

## 7.2.3
### RevenueCatUI
* Paywalls: fix template 5 header aspect ratio (#1465) via NachoSoto (@NachoSoto)
* Paywalls: Fix template 1 header aspect ratio (#1466) via Toni Rico (@tonidero)
* Paywalls: Support condensed footer in template 4 (#1469) via Toni Rico (@tonidero)
* `Paywalls`: improve image loading (#1464) via NachoSoto (@NachoSoto)
* `Paywalls`: override locale with paywall localization (#1418) via NachoSoto (@NachoSoto)
### Other Changes
* Paywalls: Fix purchasing regression by providing real activity (#1467) via Toni Rico (@tonidero)
* Bump compile/target version to 34 (#1462) via Toni Rico (@tonidero)
* Update circleci orb to latest version (#1456) via Toni Rico (@tonidero)
* `Snapshots`: fix Fastlane job (#1461) via NachoSoto (@NachoSoto)
* Update gradle plugin to version 8.1.1 (#1458) via Toni Rico (@tonidero)

## 7.2.2
### RevenueCatUI
* `Paywalls`: improve error log when images fail to load (#1454) via NachoSoto (@NachoSoto)
### Other Changes
* Paywall events: Send paywall data with post receipt requests (#1452) via Toni Rico (@tonidero)
* Paywalls: Track paywall events (#1447) via Toni Rico (@tonidero)
* Paywall events: Handle errors parsing specific paywall event lines (#1451) via Toni Rico (@tonidero)
* Paywalls: Move logic for events file helper to common generic class (4) (#1446) via Toni Rico (@tonidero)
* Paywalls: Add paywall events flush logic and tests (3) (#1445) via Toni Rico (@tonidero)
* Paywalls: Support sending paywall events to servers (2) (#1442) via Toni Rico (@tonidero)
* `CircleCI`: fix `record-revenuecatui-snapshots` (#1455) via NachoSoto (@NachoSoto)
* Lower request jitter log level from warning to debug (#1453) via Toni Rico (@tonidero)

## 7.2.1
### RevenueCatUI
* `PaywallActivityLauncher`: new constructor for a generic `ActivityResultCaller` (#1441) via NachoSoto (@NachoSoto)
* Improve fullscreen templates in landscape orientation (#1435) via Toni Rico (@tonidero)
* `Paywalls`: improve Japanese localization (#1439) via NachoSoto (@NachoSoto)
### Other Changes
* Remove side effect from setting purchasesUpdatedListener (#1443) via Cesar de la Vega (@vegaro)
* Paywalls: Store paywall events on disk and API (1) (#1436) via Toni Rico (@tonidero)

## 7.2.0
### New Features
* `StoreProduct`: new `pricePerWeek` and `pricePerYear` (#1426) via NachoSoto (@NachoSoto)
### RevenueCatUI
* Fix RevenueCatUI API issues and add API tests  (#1433) via Toni Rico (@tonidero)
* Paywalls: Add initial snapshot testings for RevenueCatUI library (#1432) via Toni Rico (@tonidero)
* `Paywalls`: new `{{ sub_price_per_week }}` variable (#1427) via NachoSoto (@NachoSoto)
* `Paywalls`: new `{{ sub_relative_discount }}` variable (#1425) via NachoSoto (@NachoSoto)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `a297205` to `0ddee10` (#1431) via dependabot[bot] (@dependabot[bot])
### Other Changes
* `Offering`: restore constructor with no `PaywallData` (#1437) via NachoSoto (@NachoSoto)

## 7.1.1
### RevenueCatUI
* Paywalls: Decrease max aspect ratio for tablets to have a max height (#1422) via Toni Rico (@tonidero)
### Bugfixes
* Improvements on BillingWrapper retrying mechanism  (#1420) via Cesar de la Vega (@vegaro)

## 7.1.0
### New Features
#### ✨📱 Introducing Android Paywalls 🐾🧱

RevenueCat's Paywalls allow you to remotely configure your entire paywall view without any code changes or app updates.
Our paywall templates use native code to deliver smooth, intuitive experiences to your customers when you’re ready to deliver them an Offering; and you can use our Dashboard to pick the right template and configuration to meet your needs.

To use RevenueCat Paywalls on Android, simply:

1. Create a Paywall on the Dashboard for the `Offering` you intend to serve to your customers
2. Add the `RevenueCatUI` dependency to your project:
```groovy build.gradle
implementation 'com.revenuecat.purchases:purchases:7.1.0'
implementation 'com.revenuecat.purchases:purchases-ui:7.1.0'
```
3. Display a paywall:
```kotlin
@OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class)
@Composable
private fun LockedScreen() {
    YourContent()

    PaywallDialog(
        PaywallDialogOptions.Builder()
            .setRequiredEntitlementIdentifier(Constants.ENTITLEMENT_ID)
            .build()
    )
}
```

> **Note**
> Android paywalls is currently behind an experimental flag: `ExperimentalPreviewRevenueCatUIPurchasesAPI`.
> It is safe to release app updates with it. We guarantee that paywalls will continue to work and any changes will always be backwards compatible.
> They are stable, but migration steps may be required in the future. We'll do our best to minimize any changes you have to make.

You can find more information in [our documentation](https://rev.cat/paywalls).

<details>

<summary>List of changes</summary>

* `Paywalls`: Improve PaywallDialog look on tablets (#1419) via Toni Rico (@tonidero)
* `Paywalls`: disallow Markdown links in PurchaseButton (#1421) via NachoSoto (@NachoSoto)
* `Paywalls`: implemented template 5 (#1412) via NachoSoto (@NachoSoto)
* `Paywalls`: Fix wrong view model data after configuration changes (#1417) via Toni Rico (@tonidero)
* `Paywalls`: update template 4 colors (#1410) via NachoSoto (@NachoSoto)
* `Paywalls`: Add bundled font to paywall tester (#1415) via Toni Rico (@tonidero)
* `Paywalls`: Fix purchase button text flashing when changing selected package (#1416) via Toni Rico (@tonidero)
* `Paywalls`: support text3 and accent3 colors (#1409) via NachoSoto (@NachoSoto)
* `Paywalls`: PaywallData errors shouldn't make Offerings fail to decode (#1402) via NachoSoto (@NachoSoto)
* `Paywalls`: convert empty strings to null via NachoSoto (@NachoSoto)
* `Paywalls`: footer view should not render background image via NachoSoto (@NachoSoto)
* `Paywalls`: improve template 4 A11y support via NachoSoto (@NachoSoto)
* `Paywalls`: Add close button option (#1390) via Toni Rico (@tonidero)
* `Paywalls`: fix MarkdownText stealing touches from package buttons (#1411) via NachoSoto (@NachoSoto)
* Fix onDismiss getting called twice in PaywallDialogs (#1408) via Cesar de la Vega (@vegaro)
* `Paywalls`: ignore URL deserialization errors (#1399) via NachoSoto (@NachoSoto)
* Animate transition between loading and loaded paywall (#1404) via Cesar de la Vega (@vegaro)
* Fix button padding in Loading paywall (#1405) via Cesar de la Vega (@vegaro)
* Add test for `packageInfo.localizedDiscount` (#1407) via Cesar de la Vega (@vegaro)
* `Paywalls`: RemoteImage always renders a placeholder on previews via NachoSoto (@NachoSoto)
* `Paywalls`: decode empty images as null via NachoSoto (@NachoSoto)
* `Paywalls`: Allow trigger manual paywall tester release (#1406) via Toni Rico (@tonidero)
* Fix navigation after closing paywall in Paywalls screen (#1403) via Cesar de la Vega (@vegaro)
* `Paywalls`: Add experimental annotation to all public APIs in RevenueCat UI (#1400) via Toni Rico (@tonidero)
* `Paywalls`: improve template 2 layout (#1396) via NachoSoto (@NachoSoto)
* `Paywalls`: template 4 (#1349) via NachoSoto (@NachoSoto)
* `Paywalls`: fix template 3 offer details color (#1394) via NachoSoto (@NachoSoto)
* `Paywalls`: PaywallDialogOptions no longer requires dismissRequest (#1386) via NachoSoto (@NachoSoto)
* `Paywalls`: fixed accessibility across templates (#1392) via NachoSoto (@NachoSoto)
* `Paywalls`: increase PaywallBackground blur radius to match iOS via NachoSoto (@NachoSoto)
* `Paywalls`: use LocalUriHandler for opening links (#1388) via NachoSoto (@NachoSoto)
* `Paywalls`: support for Markdown links (#1387) via NachoSoto (@NachoSoto)
* `Paywalls`: display purchase/restore errors (#1384) via NachoSoto (@NachoSoto)
* `Paywalls`: improve error handling (#1383) via NachoSoto (@NachoSoto)
* `Paywalls`: fixed incorrect background on footer (#1382) via NachoSoto (@NachoSoto)
* `Paywalls`: fix backwards-compatible blurring of default paywall background (#1380) via NachoSoto (@NachoSoto)
* `Paywalls`: polish template 2 spacing (#1381) via NachoSoto (@NachoSoto)
* `Paywalls`: optimize backwards compatible blurring (#1379) via NachoSoto (@NachoSoto)
* `Paywalls`: Predownload offering images if paywalls sdk exists (#1372) via Toni Rico (@tonidero)
* `Paywalls`: PurchaseButton supports gradients (#1378) via NachoSoto (@NachoSoto)
* `Paywalls`: optimize AdaptiveComposable (#1377) via NachoSoto (@NachoSoto)
* `Paywalls`: improve FooterDialog corner radius (#1374) via NachoSoto (@NachoSoto)
* `Paywalls`: optimize PurchaseButton (#1376) via NachoSoto (@NachoSoto)
* `Paywalls`: Enable footer modes in paywall tester paywalls tab (#1368) via Toni Rico (@tonidero)
* `Paywalls`: Support footer in template 3 (#1367) via Toni Rico (@tonidero)
* `Paywalls`: calculate discountRelativeToMostExpensivePerMonth (#1370) via NachoSoto (@NachoSoto)
* `Paywalls`: Add offer details in template 2 when in condensed form (#1371) via Toni Rico (@tonidero)
* `Paywalls`: improve handling of lifetime/custom packages (#1363) via NachoSoto (@NachoSoto)
* `Paywalls`: Support footer in template 1 (#1366) via Toni Rico (@tonidero)
* Add `StoreProduct.pricePerMonth` (#1369) via NachoSoto (@NachoSoto)
* `Paywalls`: Support condensed footer presentation in template 2 (#1365) via Toni Rico (@tonidero)
* `Paywalls`: finished localization support (#1362) via NachoSoto (@NachoSoto)
* `Paywalls`: backwards compatible blurring (#1327) via Andy Boedo (@AndyBoedo)
* `Paywalls`: PaywallViewModel tests (#1357) via NachoSoto (@NachoSoto)
* `Paywalls`: improve LoadingPaywall (#1364) via NachoSoto (@NachoSoto)
* `Paywalls`: Fix paywall compose previews (#1360) via Toni Rico (@tonidero)
* `Paywalls`: Fix proguard rules kotlinx serialization (#1356) via Toni Rico (@tonidero)
* `Paywalls`: Add custom font example to paywalls screen (#1358) via Toni Rico (@tonidero)
* `Paywalls`: Support Google fonts and font families with multiple fonts (#1338) via Toni Rico (@tonidero)
* `Paywalls`: Support custom fonts through FontProvider (#1328) via Toni Rico (@tonidero)
* `Paywalls`: fixed Footer padding (#1354) via NachoSoto (@NachoSoto)
* `Paywalls`: Rename PaywallView to Paywall (#1351) via Toni Rico (@tonidero)
* `Paywalls`: disable PurchaseButton during purchases (#1352) via NachoSoto (@NachoSoto)
* `Paywalls`: enable library publishing (#1353) via NachoSoto (@NachoSoto)
* `Paywalls`: handle "action in progress" state (#1346) via NachoSoto (@NachoSoto)
* `Paywalls`: support {{ sub_duration_in_months }} (#1348) via NachoSoto (@NachoSoto)
* `Paywalls`: disallow purchasing currently subscribed products (#1334) via NachoSoto (@NachoSoto)
* `Paywalls`: new PaywallActivityLauncher.launchIfNeeded methods (#1335) via NachoSoto (@NachoSoto)
* `Paywalls`: PaywallColor supports RGBA (#1332) via NachoSoto (@NachoSoto)
* `Paywalls`: Make DialogScaffold private (#1329) via Toni Rico (@tonidero)
* Add `revenuecatui` `gradle.properties` to specify name of dependency (#1324) via Toni Rico (@tonidero)
* `Paywalls`: log error when failing to load images (#1321) via NachoSoto (@NachoSoto)
* Log errors when displaying default paywall (#1318) via Cesar de la Vega (@vegaro)
* Rename packages to packageIds in `PaywallData` (#1309) via Cesar de la Vega (@vegaro)
* Add support for multiple intro offers in `IntroEligibilityStateView` (#1319) via Cesar de la Vega (@vegaro)
* Fix material theme references to use Material3 versions (#1326) via Toni Rico (@tonidero)
* `Paywalls`: Add support to launch paywall as activity (#1317) via Toni Rico (@tonidero)
* Parse `{{ sub_offer_price_2 }}` and `{{ sub_offer_duration_2 }}` variables (#1313) via Cesar de la Vega (@vegaro)
* `Paywalls`: changed PaywallsTester app icon (#1323) via NachoSoto (@NachoSoto)
* `Paywalls`: fixed PaywallDialog.setRequiredEntitlementIdentifier (#1322) via NachoSoto (@NachoSoto)
* `Paywalls`: Markdown support (#1312) via NachoSoto (@NachoSoto)
* `PaywallsTester`: added template name to offerings list (#1316) via NachoSoto (@NachoSoto)
* `Paywalls`: Update paywall tester to be able to display paywall footer (#1315) via Toni Rico (@tonidero)
* `Paywalls`: Add PaywallFooter composable to present a minified paywall UI that allows for custom paywalls (#1314) via Toni Rico (@tonidero)
* `Paywalls`: use IntroEligibilityStateView (#1311) via NachoSoto (@NachoSoto)
* `PaywallData` validation tests (#1310) via Cesar de la Vega (@vegaro)
* `Paywalls`: implemented LoadingPaywallView with placeholder (#1284) via NachoSoto (@NachoSoto)
* `Paywalls`: created LoadingPaywallView (#1282) via NachoSoto (@NachoSoto)
* Fix template test data (#1308) via Cesar de la Vega (@vegaro)
</details>

### Other Changes
Add `purchases.setOnesignalUserID` (#1304) via Raquel Diez (@Raquel10-RevenueCat)

## 7.0.1
### Bugfixes
* Optimize billing client connection retries (#1300) via Toni Rico (@tonidero)

## 7.0.0
**RevenueCat Android SDK v7** is here!! 😻

This latest release updates the SDK to use BillingClient 6. This version of BillingClient brings little change compared
with BillingClient 5 which brought an entire new subscription model which resulted in large changes across the entire SDK.

The only modification at the API level involves replacing "ProrationMode" with "ReplacementMode". The specific replacement
modes remain unchanged.

If your app doesn't currently use DEFERRED replacement modes, then you should be safe to upgrade to this version without
changes in behavior.

If your app supports product changes using [DEFERRED replacement mode](https://www.revenuecat.com/docs/managing-subscriptions#google-play),
then you can either stick with the previous major version until support for DEFERRED is re-introduced in this major version,
or you can remove DEFERRED replacement options from your app.

See the [Android Native - 6.x to 7.x Migration](https://github.com/RevenueCat/purchases-android/blob/main/migrations/v7-MIGRATION.md) for more details.

If you come from an older version of the RevenueCat SDK, see [Android Native - 5.x to 6.x Migration](https://www.revenuecat.com/docs/android-native-5x-to-6x-migration)
for a more thorough explanation of the new Google subscription model announced with BillingClient 5 and how to take advantage of it.

### Bumped minimum Android SDK version

RevenueCat SDK v7 bumps minimum Android SDK version from Android 4.0 (API level 14) to Android 4.4 (API level 19).

### Support for Google Play InApp Messages

We've added support for [Google Play InApp Messages](https://rev.cat/googleplayinappmessaging) which will show users a snackbar message during grace period and account hold once per day and provide them an opportunity to fix their payment without leaving the app.

InApp Messages are shown by default. If you want to disable this behaviour during configuration of the RevenueCat SDK:

```kotlin
Purchases.configure(
    PurchasesConfiguration.Builder(applicationContext, apiKey)
        .showInAppMessagesAutomatically(false)
        .build()
)
```

### Bugfixes
* Add `awaitRestore` to customEntitlementComputation library (#1275) via Toni Rico (@tonidero)

## 6.9.8
### Bugfixes
* Stops collecting the ANDROID_ID (#1729) via JayShortway (@JayShortway)

## 6.9.7
### Bugfixes
* Fix amazon zero price (#1634) via Cesar de la Vega (@vegaro)

## 6.9.6
### Bugfixes
* Fix `DEFERRED` purchases when passing old product id in invalid format (#1593) via Toni Rico (@tonidero)

## 6.9.5
### Bugfixes
* Catch IllegalStateException and forward StoreProblemError (#1248) via Cesar de la Vega (@vegaro)
### Dependency Updates
* Bump fastlane from 2.215.1 to 2.216.0 (#1268) via dependabot[bot] (@dependabot[bot])
* Bump danger from 9.3.1 to 9.3.2 (#1260) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.214.0 to 2.215.1 (#1256) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Improve offerings start log (#1225) via Toni Rico (@tonidero)
* Make sure to unmock mocked static methods after tests finished (#1205) via Mark Villacampa (@MarkVillacampa)

## 6.9.4
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `b2108fb` to `a297205` (#1210) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Rename `queue` initiation source to `unsynced_active_purchases` (#1214) via Toni Rico (@tonidero)
* Send `initiation_source` in post receipt requests (#1212) via Toni Rico (@tonidero)
* CustomEntitlementComputation: Add `restorePurchases` (#1211) via Toni Rico (@tonidero)
* Unify caching offerings and updating update timestamp (#1206) via Toni Rico (@tonidero)

## 6.9.3
### Performance Improvements
* Optimize SDK initialization when requests executed before any activity starts (#1204) via Toni Rico (@tonidero)
* Optimize diagnostics file management (#1194) via Toni Rico (@tonidero)
### Other Changes
* Use real debug view dependencies in magic weather compose (#1203) via Toni Rico (@tonidero)

## 6.9.2
### Bugfixes
* Fix offering metadata not fulling expanding (#1199) via Josh Holtz (@joshdholtz)
### Other Changes
* Fix deploying extra packages (#1200) via Toni Rico (@tonidero)
* Debug view: Support deploying both noop and debug version of `debugview` package (#1192) via Toni Rico (@tonidero)

## 6.9.1
### Bugfixes
* Fix NoSuchElementException by using poll when accessing serviceRequests (#1190) via Cesar de la Vega (@vegaro)
### Other Changes
* Debug view: rename package (#1191) via Toni Rico (@tonidero)
* Debugview: Add snapshot tests for debug view using Paparazzi (#1187) via Toni Rico (@tonidero)
* Debug view: Add offerings section and purchasing capabilities (#1186) via Toni Rico (@tonidero)
* Debug view: Initial UI + Usage in MagicWeatherCompose (#1075) via Toni Rico (@tonidero)
* Remove customEntitlementComputation flavor for non-purchases modules (#1180) via Toni Rico (@tonidero)

## 6.9.0
### New Features
* Make coroutines APIs stable (#1184) via Toni Rico (@tonidero)
* Add coroutines support for `logIn`, `logOut`, `restore`, `syncPurchases`, and `getProducts` (#1177) via Cesar de la Vega (@vegaro)
### Bugfixes
* Support receiving productId with basePlanId in upgrades/downgrades (#1183) via Toni Rico (@tonidero)
### Other Changes
* Add setup_dev (#1185) via Cesar de la Vega (@vegaro)
* Remove unnecessary buildToolsVersion config (#1182) via Toni Rico (@tonidero)
* Update AGP to 8.1.0 (#1181) via Toni Rico (@tonidero)
* Update Kotlin from 1.6.21 to 1.7.21 (#1179) via Toni Rico (@tonidero)
* Fix sample app build by supporting snapshots versions (#1178) via Toni Rico (@tonidero)
* Auto-update sample apps SDK versions (#1176) via Toni Rico (@tonidero)
* Run linter in CustomEntitlementComputation sample app (#1175) via Toni Rico (@tonidero)
* CustomEntitlementComputation: Integration tests (#1164) via Toni Rico (@tonidero)

## 6.8.0
### New Features

Introduced Custom Entitlements Computation mode.

This is new library intended for apps that will do their own entitlement computation separate from RevenueCat. It's distributed as a separate artifact in Maven.

Apps using this mode rely on webhooks to signal their backends to refresh entitlements with RevenueCat.

See the [demo app for an example and usage instructions](https://github.com/RevenueCat/purchases-android/tree/main/examples/CustomEntitlementComputationSample).

* Custom entitlements: add README and other improvements (#1167) via Andy Boedo (@aboedo)
* Update Custom Entitlements Sample app (#1166) via Andy Boedo (@aboedo)
* purchase coroutine (#1142) via Andy Boedo (@aboedo)
* Add switchUser (#1156) via Cesar de la Vega (@vegaro)
* CustomEntitlementsComputation: disable first listener callback when set (#1152) via Andy Boedo (@aboedo)
* CustomEntitlementsComputation: Prevent posting subscriber attributes in post receipt (#1151) via Andy Boedo (@aboedo)
* Fix `customEntitlementComputation` library deployment (#1169) via Toni Rico (@tonidero)
* CustomEntitlementComputation: Configure method for customEntitlementComputation mode (#1168) via Toni Rico (@tonidero)
* Add publish system for customEntitlementComputation package (#1149) via Cesar de la Vega (@vegaro)
* Use purchase coroutine in CustomEntitlementComputationSample (#1162) via Cesar de la Vega (@vegaro)
* Adds CustomEntitlementComputationSample (#1160) via Cesar de la Vega (@vegaro)
* Fix tests in customEntitlementComputation after merges (#1161) via Toni Rico (@tonidero)
* CustomEntitlementComputation: Remove custom entitlement computation flavor for amazon module (#1158) via Toni Rico (@tonidero)
* CustomEntitlementComputation: Generate dokka docs only for defaults flavor (#1159) via Toni Rico (@tonidero)
* CustomEntitlementComputation: Create different PurchasesConfiguration that requires an appUserId parameter (#1154) via Toni Rico (@tonidero)
* CustomEntitlementComputation: New Purchases class (#1153) via Toni Rico (@tonidero)
* CustomEntitlementComputation: Disable automatic cache refresh (#1157) via Toni Rico (@tonidero)
* Add `customEntitlementComputation` flavor (#1147) via Toni Rico (@tonidero)
* Make `customEntitlementComputation` singular (#1148) via Toni Rico (@tonidero)
* Disable offline entitlements in custom entitlements computation mode (#1146) via Toni Rico (@tonidero)
* Remove integration test flavor (#1143) via Toni Rico (@tonidero)
* Add header to requests when in custom entitlement computation mode (#1145) via Toni Rico (@tonidero)
* Add internal customEntitlementsComputation mode to app config (#1141) via Toni Rico (@tonidero)

### New Coroutines
* `awaitPurchase` is available as a coroutine-friendly alternative to `purchase()`. (#1142) via Andy Boedo (@aboedo)

### Dependency Updates
* Bump fastlane from 2.213.0 to 2.214.0 (#1140) via dependabot[bot] (@dependabot[bot])

### Other changes
* CI: make all Codecov jobs informational (#1155) via Cesar de la Vega (@vegaro)
* Creates PurchasesOrchestrator (#1144) via Cesar de la Vega (@vegaro)

## 6.7.0
### New Features
* Diagnostics: Add diagnostics for FEATURE_NOT_SUPPORTED error (#1137) via Mark Villacampa (@MarkVillacampa)
### Other Changes
* Trusted entitlements: Support post params hash header (#1136) via Toni Rico (@tonidero)

## 6.6.0
### New Features
* `Trusted Entitlements`: made API stable (#1105) via NachoSoto (@NachoSoto)

This new feature prevents MitM attacks between the SDK and the RevenueCat server.
With verification enabled, the SDK ensures that the response created by the server was not modified by a third-party, and the entitlements received are exactly what was sent.
This is 100% opt-in. `EntitlementInfos` have a new `VerificationResult` property, which will indicate the validity of the responses when this feature is enabled.

```kotlin
fun configureRevenueCat() {
    val configuration = PurchasesConfiguration.Builder(context, apiKey)
        .entitlementVerificationMode(EntitlementVerificationMode.INFORMATIONAL)
        .build()
    Purchases.configure(configuration)
}
```
### Experimental features
* Add await offerings (#1096) via Cesar de la Vega (@vegaro)
### Bugfixes
* Fix issue updating customer info on app open (#1128) via Toni Rico (@tonidero)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `13773d2` to `b2108fb` (#1095) via dependabot[bot] (@dependabot[bot])
### Other Changes
* [PurchaseTester] Add option to purchase an arbitrary product id (#1099) via Mark Villacampa (@MarkVillacampa)
* Fix release path after module refactor (#1129) via Toni Rico (@tonidero)
* Fix load shedder integration tests (#1125) via Toni Rico (@tonidero)
* Trusted entitlements: New trusted entitlements signature format (#1117) via Toni Rico (@tonidero)
* Fix integration tests and change to a different project (#1123) via Toni Rico (@tonidero)
* Move files into src/main/kotlin (#1122) via Cesar de la Vega (@vegaro)
* Remove public module (#1113) via Cesar de la Vega (@vegaro)
* Remove common module (#1106) via Cesar de la Vega (@vegaro)
* Fix flaky integration tests: Wait for coroutines to finish before continuing (#1120) via Toni Rico (@tonidero)
* Move amazon module into purchases (#1112) via Cesar de la Vega (@vegaro)
* Trusted entitlements: Add IntermediateSignatureHelper to handle intermediate signature verification process (#1110) via Toni Rico (@tonidero)
* Trusted entitlements: Add Signature type to process new signature response format (#1109) via Toni Rico (@tonidero)
* [EXTERNAL] Add `awaitCustomerInfo` / coroutines tests to `TrustedEntitlementsInformationalModeIntegrationTest` (#1077) via @pablo-guardiola (#1107) via Toni Rico (@tonidero)
* Remove feature:google module (#1104) via Cesar de la Vega (@vegaro)
* Remove identity module (#1103) via Cesar de la Vega (@vegaro)
* Remove subscriber attributes module (#1102) via Cesar de la Vega (@vegaro)
* Delete utils module (#1098) via Cesar de la Vega (@vegaro)
* Remove strings module (#1097) via Cesar de la Vega (@vegaro)
* Update CHANGELOG.md to include external contribution (#1100) via Cesar de la Vega (@vegaro)
* [EXTERNAL] Add missing `fetchPolicy` parameter to `awaitCustomerInfo` API (#1086) via @pablo-guardiola (#1090) via Toni Rico (@tonidero)

## 6.5.2
### Dependency Updates
* Update billing library to 5.2.1 (#1092) via Toni Rico (@tonidero)
### Other Changes
* Fix backend integration tests (#1091) via Toni Rico (@tonidero)
* Compose sample app: refactor listener (#1083) via Toni Rico (@tonidero)

## 6.5.1
### Bugfixes
* Default customer info schema version to latest known by SDK (#1080) via Toni Rico (@tonidero)
* Handle other diagnostics-related exceptions (#1076) via Toni Rico (@tonidero)
* Return error in queryPurchases if error connecting to billing client (#1072) via Toni Rico (@tonidero)
### Other Changes
* Fix offline entitlements integration tests (#1085) via Toni Rico (@tonidero)
* Add defaultsRelease variant tests run configuration (#1074) via Toni Rico (@tonidero)
* Compose sample app: move to gradle catalog (#1081) via Toni Rico (@tonidero)
* Compose sample app: automate builds (#1082) via Toni Rico (@tonidero)
* Compose sample app (#1056) via Toni Rico (@tonidero)
* Migrate to Gradle version catalog (#1033) via @mikescamell (#1059) via Cesar de la Vega (@vegaro)
* Trusted entitlements: Add logs with verification mode (#1067) via Toni Rico (@tonidero)
* Sync pending purchases before getting customer info (#1073) via Toni Rico (@tonidero)
* Refactor syncing pending transactions logic out of `Purchases` (#1058) via Toni Rico (@tonidero)
* Refactor CustomerInfo listener and cache logic into CustomerInfoUpdater (#1052) via Toni Rico (@tonidero)
* Trusted entitlements: Add integration tests (#1071) via Toni Rico (@tonidero)
* Trusted entitlements: Add internal mechanism to force signing errors for tests (#1070) via Toni Rico (@tonidero)

## 6.5.0
### New experimental features
* Trusted entitlements (#1048) via Toni Rico (@tonidero)

This new feature prevents MitM attacks between the SDK and the RevenueCat server.
With verification enabled, the SDK ensures that the response created by the server was not modified by a third-party, and the entitlements received are exactly what was sent.
This is 100% opt-in. `EntitlementInfos` have a new `VerificationResult` property, which will indicate the validity of the responses when this feature is enabled.

This feature is experimental and requires opt in. It's also only available in Kotlin.

```kotlin
@OptIn(ExperimentalPreviewRevenueCatPurchasesAPI::class)
fun configureRevenueCat() {
    val configuration = PurchasesConfiguration.Builder(context, apiKey)
        .informationalVerificationModeAndDiagnosticsEnabled(true)
        .build()
    Purchases.configure(configuration)
}
```
* Add Coroutine support to Purchases#getCustomerInfo (#1012) via Cesar de la Vega (@vegaro)
### Bugfixes
* [EXTERNAL] Fix `README` `CONTRIBUTING` guide broken link (#1035) via @pablo-guardiola (#1036) via Toni Rico (@tonidero)
### Dependency Updates
* Update targetSDK version to 33 (#1050) via Toni Rico (@tonidero)
* Update gradle plugin to 8.0.2 (#1049) via Toni Rico (@tonidero)
* Bump danger from 9.3.0 to 9.3.1 (#1054) via dependabot[bot] (@dependabot[bot])
* [EXTERNAL] Update Kover to 0.7.0 (#1031) via @mikescamell (#1037) via Toni Rico (@tonidero)
### Other Changes
* [EXTERNAL] Add `ExperimentalPreviewRevenueCatPurchasesAPI` opt-in requirement to `Purchases.awaitCustomerInfo()` (#1060) (#1065) via Toni Rico (@tonidero)
* Update to latest android executor image (#1062) via Toni Rico (@tonidero)
* Diagnostics: Track http requests as counters  (#1047) via Toni Rico (@tonidero)
* Fix backend integration test flakiness (#1053) via Toni Rico (@tonidero)
* [EXTERNAL] Replace `@Deprecated` usage of `skus` by `productIds` from`PurchasedProductsFetcher` (#986) via @pablo-guardiola (#1044) via Toni Rico (@tonidero)
* [EXTERNAL] Add `MagicWeather` app note to the main `README` and fix a typo (#1041) (#1043) via Toni Rico (@tonidero)
* Detekt enable trailing comma (#1046) via Toni Rico (@tonidero)
* Detekt update to 1.23.0 and run autocorrect (#1045) via Toni Rico (@tonidero)
* [PurchaseTester] Update CustomerInfo from listener in overview screen (#1034) via Toni Rico (@tonidero)

## 6.4.0
### New Features
* Offline entitlements support (#1030) via Toni Rico (@tonidero)
### Bugfixes
* Fix billing connection error when querying purchases early in the process lifetime (#1032) via Toni Rico (@tonidero)
### Performance Improvements
* Perform product entitlement mapping request after more critical requests (#1017) via Toni Rico (@tonidero)
### Dependency Updates
* Bump fastlane from 2.212.2 to 2.213.0 (#1024) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Get offerings response from disk cache if available (#1029) via Toni Rico (@tonidero)
* Improve offline entitlements logs to mention limitations of this mode (#1039) via Toni Rico (@tonidero)
* Improve error message when backend returns internal error code (#1038) via Toni Rico (@tonidero)
* PurchaseTester: Add new UI to configure internal proxy behavior (#1016) via Toni Rico (@tonidero)
* Updated readme to include links to migration guides (#1021) via Marcos Castany (@mcastany)
* Store offerings response in SharedPreferences (#1028) via Toni Rico (@tonidero)
* Refactor offerings code out of Purchases (#1027) via Toni Rico (@tonidero)

## 6.3.0
### New Features
* Support DEFERRED mode (#985) via swehner (@swehner)
* Add completion callback to syncPurchases API (#1002) via Toni Rico (@tonidero)
### Bugfixes
* Workaround bug in android 4 for JSON objects with List<String> (#942) via Andy Boedo (@aboedo)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `fe45299` to `13773d2` (#1015) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Bump dokka to 1.8.10 to support Gradle 8 (#1009) via Toni Rico (@tonidero)
* Disable offline entitlements temporarily (#1023) via Toni Rico (@tonidero)
* Fix integration tests in CI (#1019) via Toni Rico (@tonidero)
* Add offline entitlements integration tests (#1006) via Toni Rico (@tonidero)
* Disable offline entitlements in observer mode (#1014) via Toni Rico (@tonidero)
* Extracts setup and teardown to BasePurchasesTest (#1011) via Cesar de la Vega (@vegaro)
* Support forcing server errors for tests (#1008) via Toni Rico (@tonidero)

## 6.2.0
### New Features
* CAT-859 Expose whether or not a SubscriptionOption is Prepaid in the SDK (#1005) via Deema AlShamaa (@dalshamaa)
### Bugfixes
* [CF-1324] Fix personalizedPrice defaulting to false (#952) via beylmk (@beylmk)
### Performance Improvements
* Store and return ETag last refresh time header (#978) via Toni Rico (@tonidero)
### Dependency Updates
* Bump fastlane-plugin-revenuecat_internal from `3b03efa` to `fe45299` (#991) via dependabot[bot] (@dependabot[bot])
* Bump danger from 9.2.0 to 9.3.0 (#981) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `8482a43` to `3b03efa` (#974) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.212.1 to 2.212.2 (#973) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-revenuecat_internal from `9255366` to `8482a43` (#961) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Add proration modes to post to backend (#977) via swehner (@swehner)
* Added ENTITLEMENTS_COMPUTED_ON_DEVICE (#939) via Cesar de la Vega (@vegaro)
* Fix flaky test in OfflineCustomerInfoCalculatorTest (#997) via Cesar de la Vega (@vegaro)
* Fix `OfflineCustomerInfoCalculatorTest` `Unresolved reference: ProducType` (#995) via Cesar de la Vega (@vegaro)
* Add support for product_plan_identifier for offline customer info (#959) via Cesar de la Vega (@vegaro)
* Add non-subscriptions support to offline customer info (#958) via Cesar de la Vega (@vegaro)
* Query only active purchases when generating offline entitlements customer info (#1003) via Toni Rico (@tonidero)
* Fix `PurchasesIntegrationTest` building issue (#996 into main) (#998) via Cesar de la Vega (@vegaro)
* Fail offline entitlements computation if product entitlement mapping not available (#999) via Toni Rico (@tonidero)
* Fix  build_magic_weather lane (#993) via Cesar de la Vega (@vegaro)
* Add backend integration tests and test product entitlement mapping endpoint (#988) via Toni Rico (@tonidero)
* Fix purchases integration tests (#980) via Toni Rico (@tonidero)
* Disable offline entitlements if active inapp purchases exist (#983) via Toni Rico (@tonidero)
* Clear cached customer info upon entering offline entitlements mode (#989) via Toni Rico (@tonidero)
* Update product entitlement mapping request to new format (#976) via Toni Rico (@tonidero)
* Support enabling/disabling offline entitlements (#964) via Toni Rico (@tonidero)
* Add back integration tests automation (#972) via Toni Rico (@tonidero)
* Upgrade to AGP 8.0 (#975) via Toni Rico (@tonidero)
* Extract post receipt logic to PostReceiptHelper (#967) via Toni Rico (@tonidero)
* Add isServerDown to error callback for postReceipt and getCustomerInfo requests (#963) via Toni Rico (@tonidero)
* Add back integration test flavors (#962) via Toni Rico (@tonidero)
* Fix storing test results (#966) via Cesar de la Vega (@vegaro)
* Extract detekt job from test job (#965) via Cesar de la Vega (@vegaro)

## 6.1.1
### Bugfixes
* Remove flavors temporarily to fix deployment (#953) via Toni Rico (@tonidero)
### Other Changes
* Add diagnostics tracking for BC5 google methods (#876) via Toni Rico (@tonidero)
### Changes from 6.1.0
#### New Features
* Add `OfferPaymentMode` on to `PricingPhase` to describe behavior for offers (#943) via Josh Holtz (@joshdholtz)
* Add `Purchases.sharedInstance.store` to get currently configured `Store` (#937) via Josh Holtz (@joshdholtz)
#### Bugfixes
* Add missing presentedOfferingId to `StoreProduct` and `SubscriptionOption` (#930) via beylmk (@beylmk)
* Moved `toPurchasesError` back to internal (#944) via Cesar de la Vega (@vegaro)
#### Other Changes
* Compute CustomerInfo from a list of purchases (#885) via Cesar de la Vega (@vegaro)
* Extract all customer info json strings (#945) via Cesar de la Vega (@vegaro)
* Add verification for entitlement granting to integration tests (#946) via Toni Rico (@tonidero)
* Add note about observer mode to v6-migration (#929) via beylmk (@beylmk)
* Report load shedder integration tests results in slack for V6 (#936) via Toni Rico (@tonidero)
* Increase heap size (#935) via Cesar de la Vega (@vegaro)
* Re-add new integration tests after V6 changes (#928) via Toni Rico (@tonidero)

## 6.1.0
### New Features
* Add `OfferPaymentMode` on to `PricingPhase` to describe behavior for offers (#943) via Josh Holtz (@joshdholtz)
* Add `Purchases.sharedInstance.store` to get currently configured `Store` (#937) via Josh Holtz (@joshdholtz)
### Bugfixes
* Add missing presentedOfferingId to `StoreProduct` and `SubscriptionOption` (#930) via beylmk (@beylmk)
* Moved `toPurchasesError` back to internal (#944) via Cesar de la Vega (@vegaro)
### Other Changes
* Compute CustomerInfo from a list of purchases (#885) via Cesar de la Vega (@vegaro)
* Extract all customer info json strings (#945) via Cesar de la Vega (@vegaro)
* Add verification for entitlement granting to integration tests (#946) via Toni Rico (@tonidero)
* Add note about observer mode to v6-migration (#929) via beylmk (@beylmk)
* Report load shedder integration tests results in slack for V6 (#936) via Toni Rico (@tonidero)
* Increase heap size (#935) via Cesar de la Vega (@vegaro)
* Re-add new integration tests after V6 changes (#928) via Toni Rico (@tonidero)

## 6.0.1
### Bugfixes
* Fix infinite loop when accesing deprecated property (#926) via Toni Rico (@tonidero)

## 6.0.0
**RevenueCat Android SDK v6** is here!! 😻

This latest release updates the SDK to use BillingClient 5. This version of BillingClient brings an entire new subscription model which has resulted in large changes across the entire SDK.

## Migration Guides
- See the full list of API changes in [our v6 migration doc](https://github.com/RevenueCat/purchases-android/blob/v6/migrations/v6-MIGRATION.md)

- See [Android Native - 5.x to 6.x Migration](https://www.revenuecat.com/docs/android-native-5x-to-6x-migration) for a
  more thorough explanation of the new Google subscription model announced with BillingClient 5 and how to take
  advantage of it in V6. This guide includes tips on product setup with the new model.

**Note:** This release is based off of `6.0.0-rc.1`. Developers migrating from that version shouldn't see any changes.

## API changes:
There have been a lot of changes since v5!

Here are the highlights:

### Purchasing API changes

Purchases are now configured using `PurchaseParams.Builder()`. The builder is constructed with either a `Package`,
`Product`, or `SubscriptionOption` and an `Activity`. The builder then has methods for setting the product change
parameters (`oldProductId` and `googleProrationMode`).

To initiate a purchase, simply pass the built `PurchaseParams` and your `PurchaseCallback` to the `purchase()` method.

#### Applying offers on a purchase

In V5, a `Package` or `StoreProduct` represented a single purchaseable entity, and free trials or intro offers would
automatically be applied if the user was eligible.

### New `SubscriptionOption` concept

Now, in v6, a `Package` or `StoreProduct` represents a duration of a subscription and contains all the ways to
purchase that duration -- any offers and its base plan. Each of these purchase options are `SubscriptionOption`s.
When passing a `Package` or `StoreProduct` to `purchase()`, the SDK will use the following logic to choose which
`SubscriptionOption` to purchase:
*   - Filters out offers with "rc-ignore-offer" tag
*   - Uses `SubscriptionOption` with the longest free trial or cheapest first phase
*   - Falls back to base plan

For more control, create your `PurchaseParams.Builder` with the desired `SubscriptionOption`.

## 5.8.2

⚠️ ⚠️ ⚠️ ⚠️

Our Android SDK versions 5.8.0 and 5.8.1 introduced a bug that prevented new purchase tokens from being sent to RevenueCat for validation between the above dates.

Users who made new purchases were charged by Google but did not receive entitlements during that time. We've already shipped a backend fix, so affected users can recover their purchases simply by opening the app again. If the purchases aren’t recovered by the users within 72 hours from their purchase date, Google will automatically refund their purchase. No further action is required from you at this time.

Users with pre-existing purchases are not affected.

⚠️ ⚠️ ⚠️ ⚠️

### Other changes in 5.8.0 and 5.8.1
### New Features
* Diagnostics (#811) via Toni Rico (@tonidero)
### Bugfixes
* Fix issue with missing subscriber attributes if set after login but before login callback (#809) via Toni Rico (@tonidero)
### Dependency Updates
* Bump fastlane from 2.212.0 to 2.212.1 (#821) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.211.0 to 2.212.0 (#808) via dependabot[bot] (@dependabot[bot])
* Bump fastlane-plugin-versioning_android from 0.1.0 to 0.1.1 (#798) via dependabot[bot] (@dependabot[bot])
* Bump danger from 8.6.1 to 9.2.0 (#778) via dependabot[bot] (@dependabot[bot])
### Other Changes
* Fix docs deployment (#836) via Toni Rico (@tonidero)
* Fix SDKMAN issues (#822) via Toni Rico (@tonidero)
* Fix bundle install on CircleCI (#827) via Cesar de la Vega (@vegaro)
* Update README.md to include minimum Kotlin version (#786) via Cesar de la Vega (@vegaro)
* Remove `tag_release_with_latest_if_needed` fastlane lane (#781) via Cesar de la Vega (@vegaro)
* Adds docs for timeouts when closing and releasing (#759) via Cesar de la Vega (@vegaro)
* Add Amazon App tester package to purchase tester queries (#789) via Stefan Wehner (@tonidero)

## 5.7.1
### Bugfixes
* Revert "Update gems" (#774) via Josh Holtz (@joshdholtz)
### Dependency Updates
* Bump git from 1.12.0 to 1.13.2 (#777) via dependabot[bot] (@dependabot[bot])
* Bump fastlane from 2.210.1 to 2.211.0 (#779) via dependabot[bot] (@dependabot[bot])
* Update gems (#765) via Cesar de la Vega (@vegaro)
### Other Changes
* Adds dependabot (#769) via Cesar de la Vega (@vegaro)
* Updating comment for syncPurchases (#763) via HaleyRevcat (@HaleyRevcat)

## 5.7.0
### New Features
* Add `Purchases.logLevel` and deprecate `Purchases.debugLogsEnabled` (#753) via NachoSoto (@NachoSoto)
### Bugfixes
* Avoid syncing attributes for users with blank user ids (#755) via Toni Rico (@tonidero)
### Other Changes
* Fixed Readme.MD (#727) via AristiDevs (@ArisGuimera)
* Add codecov (#750) via Cesar de la Vega (@vegaro)
* Update AGP to 7.4.0 (#747) via Cesar de la Vega (@vegaro)
* Add test coverage using Kover (#748) via Cesar de la Vega (@vegaro)

## 5.6.7
### Bugfixes
* Fix crash when cleaning old attribution data if SharedPreferences has a null key (#742) via Toni Rico (@tonidero)
### Other Changes
* Update Gemfile.lock (#734) via Cesar de la Vega (@vegaro)
* remove stalebot in favor of SLAs in Zendesk (#725) via Andy Boedo (@aboedo)
* Update fastlane-plugin-revenuecat_internal to latest version (#724) via Cesar de la Vega (@vegaro)
* Bumps AGP to 7.3.1 (#718) via Cesar de la Vega (@vegaro)

## 5.6.6
### Bugfixes
* Added androidx.lifecycle.DefaultLifecycleObserver to consumer-rules.pro (#714) via Cesar de la Vega (@vegaro)

## 5.6.5
### Bugfixes
* Fix for AbstractMethodError DefaultLifecycleObserver.onCreate (#695) via Cesar de la Vega (@vegaro)
### Other Changes
* Remove unnecessary appcompat dependency (#691) via Toni Rico (@tonidero)

## 5.6.4
### Bugfixes
* Fix for calling getUnsyncedSubscriberAttributes callback twice (#687) via Toni Rico (@tonidero)
### Other Changes
* Update Fastlane plugin (#681) via Cesar de la Vega (@vegaro)
* Update fastlane-plugin-revenuecat_internal (#668) via Cesar de la Vega (@vegaro)
* Moves hold job after integration tests (#644) via Cesar de la Vega (@vegaro)
* Fix GitHub releases not being created  (#650) via Cesar de la Vega (@vegaro)
* Store debug builds of purchase tester on each commit (#656) via Toni Rico (@tonidero)
* Remove bc5DevSupport flavor from main (#654) via Cesar de la Vega (@vegaro)
* Disable unsupported stores in Purchase Tester UI (#652) via Toni Rico (@tonidero)

## 5.6.3
### Other Changes
* Add navigation to logs fragment from different screens (#647) via Toni Rico (@tonidero)
* Update Maven publish plugin (#646) via Cesar de la Vega (@vegaro)
* Add cache amazon user data (#640) via Toni Rico (@tonidero)

## 5.6.2
### Bugfixes
* Add timeout to Amazon's getProducts and getUserData requests (#630) via Toni Rico (@tonidero)
### Other Changes
* Automate purchase tester publish on releases (#639) via Toni Rico (@tonidero)
* Enable HTTP traffic in purchase tester (#636) via Toni Rico (@tonidero)
* Add button to navigate from login fragment to configure fragment (#635) via Toni Rico (@tonidero)
* Store purchase tester sdk configuration in DataStore (#633) via Toni Rico (@tonidero)
* Add configuration fragment to purchase tester (#632) via Toni Rico (@tonidero)
* Update fastlane plugin (#627) via Cesar de la Vega (@vegaro)
* Offerings cleanup (#626) via beylmk (@beylmk)
* Initial Support for BillingClient5 (#616) via beylmk (@beylmk)
* Adds action parameter to CircleCI config to be able to trigger the automatic bump manually (#621) via Cesar de la Vega (@vegaro)
* Not create release if next version should be skipped (#624) via Toni Rico (@tonidero)
* Add missing packageName to helper methods in AppConfig (#620) via Toni Rico (@tonidero)
* Add package name to all requests headers (#618) via Toni Rico (@tonidero)
* Update releasing instructions (#602) via Cesar de la Vega (@vegaro)
* Move to SNAPSHOT version on every commit to main if needed (#611) via Toni Rico (@tonidero)

## 5.6.1
### Bugfixes
* Wait to obtain unsubscribed attributes until finishing getting device identifiers (#604) via Toni Rico (@tonidero)
### Other Changes
* Release train (#599) via Cesar de la Vega (@vegaro)
* Adds Danger (#597) via Cesar de la Vega (@vegaro)
* Update releasing documentation (#600) via Toni Rico (@tonidero)

## 5.6.0
### New Features
* CleverTapID integration (#593) via Joshua Liebowitz (@taquitos)

### Other Changes
* Rename package name of purchase tester app to com.revenuecat.purchases_sample (#592) via Toni Rico (@tonidero)

## 5.5.0
### API Updates
* `Transaction` class properties `revenuecatId` and `productId` have been deprecated. Use `transactionIdentifier` and `productIdentifier` respectively instead (#587)

### Other Changes
* Remove billing client 3 support (#567) via beylmk (@beylmk)

## 5.4.1
* Update build.gradle (#579) via Joshua Liebowitz (@taquitos)
* Support for fastlane-plugin-revenuecat_internal (#557) via Toni Rico (@tonidero)
* Revert handler nullability change (#578) via Toni Rico (@tonidero)
* Sync subscriber attributes before login and logout (#572) via Toni Rico (@tonidero)
* Prepare next version: 5.5.0-SNAPSHOT (#574) via RevenueCat Releases (@revenuecat-ops)

## 5.4.0

* Upgrade compile sdk and target sdk versions and Android Gradle Plugin, Kotlin and a few other versions
  * https://github.com/RevenueCat/purchases-android/pull/474

## 5.3.0

* Updates the `unityIAP` build flavor so we don't include the billing client directly
  * https://github.com/RevenueCat/purchases-android/pull/566
* Fixes issue where SDK could not be initialized on a thread other than the main thread
  * https://github.com/RevenueCat/purchases-android/pull/568

## 5.2.1

* Updates the `unityIAP` build flavor for compatibility with Unity IAP >= v3.1.0 for observer mode.

## 5.2.0

### API Updates

* New API to get customer info with a given `CacheFetchPolicy`
  * https://github.com/RevenueCat/purchases-android/pull/546


### Other

* Validate API key
  * https://github.com/RevenueCat/purchases-android/pull/542
* Migrate from kotlin-android-extensions to kotlin-parcelize
  * https://github.com/RevenueCat/purchases-android/pull/545
* Removed private typealiases to fix generated documentation
  * https://github.com/RevenueCat/purchases-android/pull/554
* Fix for Amazon purchase dialog not showing up
  * https://github.com/RevenueCat/purchases-android/pull/552
* Added a log when `autoSyncPurchases` is disabled
  * https://github.com/RevenueCat/purchases-android/pull/555
* Attempt to reconnect to BillingClient when Billing response is error
  * https://github.com/RevenueCat/purchases-android/pull/558


[Full Changelog](https://github.com/revenuecat/purchases-android/compare/5.1.1...5.2.0)


## 5.1.1

- Fix for Amazon prices that contain non breaking spaces. Transactions were being saved with the wrong price.
  - https://github.com/RevenueCat/purchases-android/pull/538

[Full Changelog](https://github.com/revenuecat/purchases-android/compare/5.1.0...5.1.1)

## 5.1.0

#### API updates:

- Added new method `setMixpanelDistinctID` as a convenience method for setting the required attribute for the Mixpanel integration
    - https://github.com/RevenueCat/purchases-android/pull/518
- Added `setFirebaseAppInstanceID` to allow associating RevenueCat users with Firebase.
    - https://github.com/RevenueCat/purchases-android/pull/523
- Adds `syncObserverModeAmazonPurchase` to sync Amazon purchases with RevenueCat. To be used in observer mode integrations.
    - https://github.com/RevenueCat/purchases-android/pull/483

#### Other:

- Updated error log message for cases when there are no products configured in the dashboard
    - https://github.com/RevenueCat/purchases-android/pull/517
- Adds missing docs for `purchaseProduct` and `purchasePackage`
    - https://github.com/RevenueCat/purchases-android/pull/520
- Better error handling when Amazon prices are missing
    - https://github.com/RevenueCat/purchases-android/pull/527
- Better error handling when Amazon user data cannot be loaded
    - https://github.com/RevenueCat/purchases-android/pull/528
- Fix detecting RevenueCat errors when loading offerings
    - https://github.com/RevenueCat/purchases-android/pull/529
- Adds price and marketplace to the headers of the `/receipts` API call
    - https://github.com/RevenueCat/purchases-android/pull/529

[Full Changelog](https://github.com/revenuecat/purchases-android/compare/5.0.0...5.1.0)

## 5.0.0

### Migration Guide
- A number of renames, removal of some deprecated functions, and a change to configuration. Amazon Store support is also included Checkout the full list of changes in [migrations/v5-MIGRATION.md]

### API changes:
- See our [RevenueCat V5 API update doc]([migrations/v5-MIGRATION.md]) for API updates.

### Amazon Store Support
We have introduced support for using the Amazon Store. We have extensively tested this, and there are some apps using our pre-release Amazon versions in production.

However, we have found some inconsistencies in the way Amazon Store prices are reported. We are actively working on patching these inconsistencies.

Please help us help you by reporting any issues you find. [New RevenueCat Issue](https://github.com/RevenueCat/purchases-android/issues/new/).

You can enable Amazon Store support by configuring the SDK using the new configure function:

```
Purchases.configure(AmazonConfiguration.Builder(this, "public_amazon_sdk_key").build())
```

For more information around configuration please take a look at the [Amazon Store section in our docs](https://docs.revenuecat.com/docs/amazon-platform-resources). The official [Amazon In-App Purchasing docs](https://developer.amazon.com/docs/in-app-purchasing/iap-overview.html) also contain very valuable information, specially around testing and best practices.

If you're updating from an alpha version with Amazon Store support. Remove the in-app-purchasing-2.0.76.jar dependency from your `app/build.gradle` and from the libs folder. Manually adding the jar is no longer required 😄

```
dependencies {
    implementation files('libs/in-app-purchasing-2.0.76.jar') -> Remove this
```

**⚠️ ⚠️  Important ⚠️ ⚠️** Observer mode for Amazon is not supported yet.

### Changelog

**Note:** This release is based off of 5.0.0-rc3. These are the changes compared to 5.0.0-rc3:

- Removed deprecated `addAttributionData` functions and `AttributionNetwork` enum
    https://github.com/RevenueCat/purchases-android/pull/506
- Added retries with exponential backoff when reconnecting to Google's billing service
    https://github.com/RevenueCat/purchases-android/pull/489
- Updated to BillingClient 4.1
    https://github.com/RevenueCat/purchases-android/pull/500
- Prevent Amazon from swallowing exceptions
    https://github.com/RevenueCat/purchases-android/pull/499
- Improvements on Amazon implementation preventing a lot of issues related to price and currency parsing
    https://github.com/RevenueCat/purchases-android/pull/503

[Full Changelog](https://github.com/revenuecat/purchases-android/compare/5.0.0-rc3...5.0.0)

## 5.0.0-rc3

- Added Purchases.logHandler
  https://github.com/RevenueCat/purchases-android/pull/492
- Improved logic for caching getCustomerInfo responses
  https://github.com/RevenueCat/purchases-android/pull/486
- Fix queryPurchases for Amazon
  https://github.com/RevenueCat/purchases-android/pull/494
- Fix for price parsing for Amazon - use regex instead of Locale
  https://github.com/RevenueCat/purchases-android/pull/495
- Add DangerousSetting.AUTO_SYNC_OFF - please don't use this setting without talking to a member of the RevenueCat team
  https://github.com/RevenueCat/purchases-android/pull/462
- Multiple updates on purchase-tester
  https://github.com/RevenueCat/purchases-android/pull/481
  https://github.com/RevenueCat/purchases-android/pull/493

## 5.0.0-rc2

- Disabled Amazon observer mode since it's not supported yet
    https://github.com/RevenueCat/purchases-android/pull/469
- Updated `canMakePayments` to always return `true` if called on Amazon
    https://github.com/RevenueCat/purchases-android/pull/431
- Updated doc links to use rev.cat style links
    https://github.com/RevenueCat/purchases-android/pull/460
- Updated MagicWeather to reflect configuration changes and Amazon configuration
    https://github.com/RevenueCat/purchases-android/pull/456
    https://github.com/RevenueCat/purchases-android/pull/458
    https://github.com/RevenueCat/purchases-android/pull/465
    https://github.com/RevenueCat/purchases-android/pull/467
- Multiple updates on purchase-tester
    https://github.com/RevenueCat/purchases-android/pull/448
    https://github.com/RevenueCat/purchases-android/pull/452
    https://github.com/RevenueCat/purchases-android/pull/464
    https://github.com/RevenueCat/purchases-android/pull/472
- Remove purchase-tester-java since it didn't represent a real usage of our APIs
    https://github.com/RevenueCat/purchases-android/pull/463
- Created a publish variant to distribute a version of the SDK that uses BillingClient 3 instead of 4
    https://github.com/RevenueCat/purchases-android/pull/444

## 5.0.0-rc1

- Added Amazon support
- A number of type renames, removal of some deprecated functions, and a change to configuration. Checkout
  the full list of changes in [migrations/v5-MIGRATION.md]

## 4.6.1

- Added `exported` attribute to ResponseReceiver, for builds targeting SDK 31
  https://github.com/RevenueCat/purchases-android/pull/404

## 4.6.0

- Added `EntitlementInfo.ownershipType`, which can be used to determine whether an entitlement was granted by a direct purchase or shared through a family member.
    https://github.com/RevenueCat/purchases-android/pull/382
- Added a log warning when `configure` is called with an empty string as `appUserID`, to make it clear that the user will be considered an anonymous user.
    https://github.com/RevenueCat/purchases-android/pull/384

## 4.5.0

- Added `isConfigured` to be able to check if there is an instance of Purchases already configured
    https://github.com/RevenueCat/purchases-android/pull/378

## 4.4.0

- Added support for Airship integration via `setAirshipChannelID`
    https://github.com/RevenueCat/purchases-android/pull/375

## 4.3.3

- Patch around BillingClient bug resulting in multiple responses from querySkuDetailsAsync and queryPurchaseHistoryAsync
    https://github.com/RevenueCat/purchases-android/pull/369
- Update test dependencies, Gradle plugin and buildToolsVersion
    https://github.com/RevenueCat/purchases-android/pull/363
    https://github.com/RevenueCat/purchases-android/pull/365

## 4.3.2

- Makes improvements to prevent multiple HTTP requests with the same parameters to `/identify` and `/alias`.
    https://github.com/RevenueCat/purchases-android/pull/358
    https://github.com/RevenueCat/purchases-android/pull/359

## 4.3.1

- Moves the code of `onBillingSetupFinished` to the main thread. Changes the callback of `canMakePayments` to the main thread.
    https://github.com/RevenueCat/purchases-android/pull/349/
    https://github.com/RevenueCat/purchases-android/issues/348

## 4.3.0

### Identity V3:

In this version, we’ve redesigned the way that user identification works.
Detailed docs about the new system are available [here](https://docs.revenuecat.com/v3.2/docs/user-ids).

#### New methods
- Introduces `logIn`, a new way of identifying users, which also returns whether a new user has been registered in the system.
`logIn` uses a new backend endpoint.
- Introduces `logOut`, a replacement for `reset`.

#### Deprecations / removals
- deprecates `createAlias` in favor of `logIn`
- deprecates `identify` in favor of `logIn`
- deprecates `reset` in favor of `logOut`
- deprecates `allowSharingPlayStoreAccount` in favor of dashboard-side configuration

    https://github.com/RevenueCat/purchases-android/pull/250
    https://github.com/RevenueCat/purchases-android/pull/260
    https://github.com/RevenueCat/purchases-android/pull/252


### Other changes:
- Fixed CI issues with creating pull requests
    https://github.com/RevenueCat/purchases-android/pull/324
- Re-enable eTags support to minimize unnecessary network traffic
    https://github.com/RevenueCat/purchases-android/pull/337
- When making a multi-line subscription purchase, all product ids are now sent to the backend.
    https://github.com/RevenueCat/purchases-android/pull/335
- Added `@Throws` annotation to `getPackage`, which could throw `NoSuchElementException`, but it wasn't documented.
    https://github.com/RevenueCat/purchases-android/pull/333
- Updated BillingClient to version [4.0.0](https://developer.android.com/google/play/billing/release-notes#4-0).
    https://github.com/RevenueCat/purchases-android/commit/f6554bbf7376c3fd492f0bc67183a9f35889ae78

## 4.2.1

- Temporarily disable ETags
     https://github.com/RevenueCat/purchases-android/pull/322
- Converts attribution data to use subscriber attributes
     https://github.com/RevenueCat/purchases-android/pull/315
- Clarify usage of sharedInstance
     https://github.com/RevenueCat/purchases-android/pull/320

## 4.2.0

- Update incorrect ReplaceWith annotation
     https://github.com/RevenueCat/purchases-android/pull/303
- Fix crash on empty SKUs in list passed to querySkuDetailsAsync
     https://github.com/RevenueCat/purchases-android/pull/302
- Add eTags support to avoid unnecessary backend responses
     https://github.com/RevenueCat/purchases-android/pull/292
     https://github.com/RevenueCat/purchases-android/pull/305
- Add canMakePayments method to check for billing and feature support
     https://github.com/RevenueCat/purchases-android/pull/304

## 4.1.0

 - Updated purchase-tester sample app and modified structure of the examples folder.
     https://github.com/RevenueCat/purchases-android/pull/296
     https://github.com/RevenueCat/purchases-android/pull/297
 - Added back the call setObfuscatedAccountID when purchasing for non-upgrades/downgrades.
     https://github.com/RevenueCat/purchases-android/pull/294
 - Updated error mapping and created a new ConfigurationError for cases when the package name is wrongly configured in the dashboard.
     https://github.com/RevenueCat/purchases-android/pull/298

## 4.0.5

- Catches NullPointerException on DeviceCache.findKeysThatStartWith
    https://github.com/RevenueCat/purchases-android/pull/284
- Catch exceptions when getting stringSet from sharedPreferences
    https://github.com/RevenueCat/purchases-android/pull/280
    https://github.com/RevenueCat/purchases-android/pull/282
- Identity v3: update appUserID location in /identify
    https://github.com/RevenueCat/purchases-android/pull/287
- Added MagicWeather app example in the Examples folder
    https://github.com/RevenueCat/purchases-android/pull/264

## 4.0.4

- Updated willRenew property in the PurchaserInfo to be false also for Consumabled and Promotionals.
    https://github.com/RevenueCat/purchases-android/pull/259
- Added a numeric code to PurchasesErrorCode so that the code numbers are consistent between platforms.
    https://github.com/RevenueCat/purchases-android/pull/261

## 4.0.3

- Fixes JSONObjectParceler, SkuDetailsParceler and adds unit tests for other Parcelable classes.
    https://github.com/RevenueCat/purchases-android/pull/249
    https://github.com/RevenueCat/purchases-android/pull/253
    https://github.com/RevenueCat/purchases-android/pull/254
- Changes cache refresh period on background to 25 hours.
    https://github.com/RevenueCat/purchases-android/pull/255

## 4.0.2

- Update lifecycle version to 2.3.0-rc01 and made sure addObserver is called from the main thread. Should fix #240.
    https://github.com/RevenueCat/purchases-android/pull/241
- Updates BillingClient to version 3.0.2
    https://github.com/RevenueCat/purchases-android/pull/235
- Fixes some exceptions being swallowed by ExecutorService
    https://github.com/RevenueCat/purchases-android/pull/234
- Revamped logging strings, makes log messages from Purchases easier to spot and understand.
    https://github.com/RevenueCat/purchases-android/pull/238
    https://github.com/RevenueCat/purchases-android/pull/237
    https://github.com/RevenueCat/purchases-android/pull/236
    https://github.com/RevenueCat/purchases-android/pull/244
- Made `body` in the HttpResult not null
    https://github.com/RevenueCat/purchases-android/pull/242


## 4.0.1

- Adds mapping for ITEM_ALREADY_OWNED
    https://github.com/RevenueCat/purchases-android/pull/220
- Fixes incompatibilities with Mockito 1.x.x
    https://github.com/RevenueCat/purchases-android/pull/228

## 4.0.0

- Removes Billing permission from AndroidManifest since it's added by the BillingClient.
    https://github.com/RevenueCat/purchases-android/pull/211
- Fixes Deferred downgrades. The Purchase object in the completion block of `purchaseProduct` and `purchasePackage` is now nullable when changing products.
    https://github.com/RevenueCat/purchases-android/pull/200
- Deprecated makePurchase and getEntitlements have been removed. Use purchaseProduct/purchasePackage and getOfferings instead.

## 3.5.3

- More aggressive caches and jittering for apps in background
    https://github.com/RevenueCat/purchases-android/pull/201

## 3.5.2

- Catch IOException when getAdvertisingIdInfo
    https://github.com/RevenueCat/purchases-android/pull/197
- Updates BillingClient to 3.0.1
    https://github.com/RevenueCat/purchases-android/pull/199
- Changes the way we deserialize the JSON "management_url" to prevent weird behavior
    https://github.com/RevenueCat/purchases-android/pull/203
- Moved strings to their own module
    https://github.com/RevenueCat/purchases-android/pull/202
- Fixes dokka
    https://github.com/RevenueCat/purchases-android/pull/205

## 3.5.1

- Fixes an issue where after calling invalidatePurchaserInfoCache and then purchaserInfoWithCompletion, the invalidated
  cached version of purchaserInfo would be returned first, and only the delegate would get the updated version.
    https://github.com/RevenueCat/purchases-android/pull/189
- Catch TimeoutException when calling getAdvertisingIdInfo
    https://github.com/RevenueCat/purchases-android/pull/194

## 3.5.0
- Attribution V2:
    - Deprecated `addAttribution` in favor of `setAdjustId`, `setAppsflyerId`, `setFbAnonymousId`, `setMparticleId`.
    - Added support for OneSignal via `setOnesignalId`
    - Added `setMediaSource`, `setCampaign`, `setAdGroup`, `setAd`, `setKeyword`, `setCreative`, and `collectDeviceIdentifiers`
         https://github.com/RevenueCat/purchases-android/pull/184
- Fixed a RejectedExecutionException due to un-synchronized accesses to the ExecutorService
    https://github.com/RevenueCat/purchases-android/pull/179
- Fixed downgrades/upgrades https://github.com/RevenueCat/purchases-flutter/issues/93
    https://github.com/RevenueCat/purchases-android/pull/179

## 3.4.1

- Addresses an issue where subscriber attributes might not sync correctly if subscriber info for the user hadn't been synced before the subscriber attributes sync was performed.
     https://github.com/RevenueCat/purchases-android/pull/184

## 3.4.0

- New properties added to the PurchaserInfo to better manage non-subscriptions.
https://github.com/RevenueCat/purchases-android/pull/172

## 3.3.0

- Added mParticle as one of the attribution options
https://github.com/RevenueCat/purchases-android/pull/163
- Added original_purchase_date to JSON response
https://github.com/RevenueCat/purchases-android/pull/164
- Updated BillingClient to 3.0.0
https://github.com/RevenueCat/purchases-android/pull/166
- Moved the SKUDetails inside the ProductInfo that's passed to the Backend class when posting tokens
https://github.com/RevenueCat/purchases-android/pull/167

## 3.2.0

- Added `proxyKey`, useful for kids category apps, so that they can set up a proxy to send requests through. **Do not use this** unless you've talked to RevenueCat support about it.
https://github.com/RevenueCat/purchases-android/pull/152
https://github.com/RevenueCat/purchases-android/pull/157
- Added `managementURL` to purchaserInfo. This provides an easy way for apps to create Manage Subscription buttons that will correctly redirect users to the corresponding subscription management page on all platforms.
https://github.com/RevenueCat/purchases-android/pull/151
- Extra fields sent to the post receipt endpoint: `normal_duration`, `intro_duration` and `trial_duration`. These will feed into the LTV model for more accurate LTV values.
https://github.com/RevenueCat/purchases-android/pull/148
https://github.com/RevenueCat/purchases-android/pull/156
- Fixed a bug where if the `context` passed to the SDK on setup is not an `Application` context, there is be a memory leak and potential issues getting the Advertising Info.
https://github.com/RevenueCat/purchases-android/pull/147
- Migrated more classes to use Parcelize
https://github.com/RevenueCat/purchases-android/pull/150

## 3.1.1

- Fix a subscriber attributes bug where the attributes are deleted when an alias is created. https://github.com/RevenueCat/purchases-android/pull/135
- New headers for observer mode and platform version https://github.com/RevenueCat/purchases-android/pull/136
- Fixed purchase buttons in Sample App https://github.com/RevenueCat/purchases-android/pull/141
- Fixed enablePendingPurchases not being called when calling isFeatureSupported https://github.com/RevenueCat/purchases-android/pull/138
- Adds a Java sample https://github.com/RevenueCat/purchases-android/pull/129
- Updates invalidatePurchaserInfoCache https://github.com/RevenueCat/purchases-android/pull/131
- Fixed Subscriber Attributes JSON in Android < 19 https://github.com/RevenueCat/purchases-android/pull/144

## 3.1.0

- Another fix for NoSuchElementException when retrieving Advertising ID #124
- Added Subscriber Attributes, which allow developers to store additional, structured information
for a user in RevenueCat. More info: https://docs.revenuecat.com/docs/user-attributes

## 3.0.7

- Fixes NoSuchElementException #115

## 3.0.6

- Added new method to invalidate the purchaser info cache, useful when promotional purchases are granted from outside the app. #109

## 3.0.5

- Fixes compatibility with AppsFlyer SDK https://github.com/RevenueCat/purchases-android/pull/97
- Adds Fastlane to improve releases https://github.com/RevenueCat/purchases-android/pull/99
- Posts price and currency code for managed products https://github.com/RevenueCat/purchases-android/pull/96
- Adds platform flavor static variable https://github.com/RevenueCat/purchases-android/pull/91
- Fixes https://github.com/RevenueCat/purchases-android/issues/98

## 3.0.4

- Defers fetching updated PurchaserInfo and Offerings to whenever the app is foregrounded.
- Adds Lifecycle components to better detect the lifecycle of the app.

## 3.0.3

- Fixes `syncPurchases` and `restorePurchases`.
- Adds `observer_mode` to the backend post receipt call.

## 3.0.2

- Exposes `all`, property of `Offerings` to access all the Offerings.

## 3.0.1

- Fixes some documentation

## 3.0.0

- Support for new Offerings system.
- Deprecates `makePurchase` methods. Replaces with `purchasePackage`
- Deprecates `entitlements` method. Replaces with `offerings`
- See our migration guide for more info: https://docs.revenuecat.com/v3.0/docs/offerings-migration
- Updates to BillingClient 2.0.3 (#88). If `finishTransactions` is set to `false` (or `observerMode` is true when configuring the SDK), this SDK won't acknowledge any purchase.
- Adds proration mode support on upgrades/downgrades (#86)
- New identity changes (#87):
    - The `.createAlias()` method is no longer required, use `.identify()` instead
    - `.identify()` will create an alias if being called from an anonymous ID generated by RevenueCat
    - Added an `isAnonymous` property to `Purchases.sharedInstance`
    - Improved offline use

## 2.4.1

- Adds missing close call on inputStream.

## 2.4.0

- Fixes crash in `updatePendingPurchaseQueue` ([#81] (https://github.com/RevenueCat/purchases-android/pull/81))
- Deprecates activeEntitlements in RCPurchaserInfo and adds entitlements object to RCPurchaserInfo. For more info check out https://docs.revenuecat.com/docs/purchaserinfo

## 2.3.1

- Fix NullPointerException in BillingWrapper ([#79](https://github.com/RevenueCat/purchases-android/pull/79))
- Handle missing INTERNET permissions when making network requests ([#78](https://github.com/RevenueCat/purchases-android/pull/78))

## 2.3.0

- **BREAKING CHANGE** Removed deprecated makePurchase methods
- Improved logic on purchase tokens management
- **NEW FEATURE** Added Facebook as supported attribution network https://docs.revenuecat.com/docs/facebook-ads.

## 2.2.5

- Removes duplicated makePurchase call in deprecated makePurchase method.

## 2.2.4

- Fixes Proguard issue

## 2.2.3

- Fixes multi threading issues

## 2.2.2

- Fixes KotlinNullPointerException in Backend:248
- Fixes NullPointerException in Purchases:673

## 2.2.1

- Bugfix release: avoids caches being cleared when there is an error fetching purchaser info. Fixes https://github.com/RevenueCat/purchases-android/issues/68

## 2.2.0

- **BREAKING CHANGE** Call `syncTransactions` to send purchases information to RevenueCat after any restore or purchase if you are using the SDK in `observerMode`. See our guide on Migrating Subscriptions for more information on `syncTransactions`: https://docs.revenuecat.com/docs/migrating-existing-subscriptions
- `addAttribution` is now a static method that can be called before the SDK is configured.
- `addAttribution` will automatically add the `rc_gps_adid` parameter.
- A network user identifier can be send to the `addAttribution` function, replacing the previous `rc_appsflyer_id` parameter.
- Adds an optional configuration boolean `observerMode`. This will set the value of `finishTransactions` at configuration time.
- Updated BillingClient to 1.2.2.
- `makePurchase` now requires a SKUDetails product instead of a sku and type.
- Header updates to include client version and locale which will be used for debugging and reporting in the future.

## 2.1.2

- Fixes exception when inputstream is null.
- Fixes an exception when Purchases is instantiated from a background thread.
- Fixes concurrency issue on servicerequests.

## 2.1.1

- Adds setFinishTransactions. Set this to false if you are finishing transactions outside of the Purchases SDK

## 2.1.0

- Adds userCancelled as a parameter to the completion block of the makePurchase function
- Better error codes
- The entitlements call now fails if the service returns FEATURE_NOT_SUPPORTED or BILLING_UNAVAILABLE. Also that DEVELOPER_ERROR that was always displaying in the logs, now shows as "Billing Service Setup is already trying to connect."
- Fixes some exceptions not being reported. We might start seeing more crashes that were silent before.

## 2.0.1

- Fixes ConcurrentModificationException when making a purchase fails.

## 2.0.0

- Refactor to all block based methods
- Optional listener method to receive changes in Purchaser Info
- Ability to turn on detailed logging by setting `debugLogsEnabled`
- Use of AndroidX dependencies
- Upgraded Kotlin, compile and target versions

## 1.4.2

- Sends cached purchaser info after listener is set to fix offline

## 1.4.1

- Prevents calling endConnection if the service is not ready

## 1.4.0

- Adds singleton management inside the SDK
- Adds reset, create alias and identify calls
- Fixes callbacks being called in a background thread
- Renames allowUsingAnonymousId to allowsSharingPlayStoreAccount
- Other bugfixes

## 1.3.8

- Fixes onRestoreTransactions not being called if there are no tokens.

## 1.3.7

- Adds requestDate to the purchaser info to avoid edge cases

## 1.3.6

- Fix bug where closed RCPurchases were still listening for application lifecyle methods

## 1.3.5

- Fix for error edge case

## 1.3.4

- Add close method to Purchases, this should be called before creating a new purchases object

## 1.3.3

- Add close method to Purchases, this should be called before creating a new purchases object

## 1.3.2

- Ensure consumables are consumed
- Add ability to override

## 1.3.1

- Fix visibility for addAttribution methods

## 1.3.0

- Attribution! You can now pass attribution data from AppsFlyer, Adjust and Branch. You can then view the ROI of your campaigns, including revenue coming from referrals.

## 1.2.1

- Fix for entitlements, missing products now return as null, not blocking the whole entitlement

## 1.2.0

- Add error handler for entitlements fetch

## 1.1.0

- Add restore transactions listener methods

## 1.0.0

- Entitlements support
- Caching of purchaser info
- RevenueCat is coming out of beta! Sign up at https://www.revenuecat.com/

## 0.1.0

- Initial release
