# Simplification

[← Back to plan](PLAN.md)

## Goal
Make the code smaller and easier to change without weakening what the requirements protect. A review of the code on 2026-12-03 found that most of the complexity comes from the requirements, and that several requirements can keep what they are for with much less code. The owner agreed to the eight changes below (SIM-1 to SIM-8). This is not a feature with pages: it changes code and documents. Every step is done in its own pull request, follows the [definition of done](roadmap.md#definition-of-done), and leaves all behavior that a visitor or an admin sees the same, unless the step says otherwise.

## Order
The steps are done in this order. Small, independent steps come first. A step that removes classes comes before a step that moves or rewrites those classes, so nothing is moved and then deleted.

| # | Step | Why at this point |
|---|------|-------------------|
| SIM-1 | Master account setup only as a job | Smallest step; it removes the branch that SIM-2 would otherwise have to rebuild |
| SIM-2 | Configuration checked by Bean Validation | Independent; it adds the validator that later steps use |
| SIM-3 | One storage switch | SIM-4 and SIM-5 then only need to follow one setting |
| SIM-4 | One object storage in `platform` | Uses the switch from SIM-3; removes two storage choices |
| SIM-5 | One rate limiter | Uses the switch from SIM-3; removes the second counter system before SIM-7 moves the accounts classes |
| SIM-6 | Destructive actions without the confirmation field | Changes the same resources as SIM-8, so it comes first and SIM-8 does not rewrite code that is then removed |
| SIM-7 | `accounts/internal` flat, ARC-18 dropped | After SIM-5, so fewer classes have to move |
| SIM-8 | Thinner web layer | The largest step, done per component, after everything it touches has become smaller |

The smaller findings of the review (item 9) are planned later as separate items; see [Later](#later).

## SIM-1: Master account setup only as a job
**Now.** Production already sets up the master account only with the Cloud Run job (`DEPLOYMENT_TASK=master-setup`, HOS-19). The setting `accounts.master-setup-on-start` still exists for development and tests, and because of it `AccountsStartup` has two configuration checks (`AccountsConfigRules.problems` and `webProblems`).

**Requirement kept (USR-14, USR-15, HOS-19).** The master account follows `MASTER_EMAIL` and `MASTER_PASSWORD` once per deployment, and the website itself never gets the master settings.

**Change:**
1. Remove `accounts.master-setup-on-start` from `AccountsConfig`, `application.properties` and every test profile.
2. `AccountsStartup` checks only what the website needs. Merge `AccountsConfigRules.webProblems` into one `problems`, and remove `masterProblems` from it; `MasterAccountSetup` already checks its own settings with `MasterRules`.
3. Add `LocalMasterAccount` in `accounts/internal/users`, annotated `@IfBuildProfile(anyOf = {"dev", "test"})`, that calls `MasterAccountSetup.ensureMasterAccount()` on startup. A production build does not contain this bean, so the website can never set up the master on its own, not even by a setting.
4. `TaskMain`, `TaskRunner` and `MasterSetupTask` stay: the job needs them.

**Tests.** The master cases of `AccountsConfigRulesTest` move to a new `MasterRulesTest`. The Quarkus tests log in as the master that `LocalMasterAccount` set up. The container smoke test starts the production image **with** `MASTER_EMAIL` and `MASTER_PASSWORD` and checks that the log has no "Master account setup" line. The container smoke test for the job stays as it is.

**Documents.** `implementation-status.md` (Slice 7 and "decisions and differences"), `user-management.md` if it mentions the setting, `manual.md` part B (local development).

**Done when** the setting no longer exists anywhere and `AccountsStartup` has one check.

## SIM-2: Configuration checked by Bean Validation
**Now.** Four classes check settings by hand (`platform/internal/startup/ConfigRules`, `accounts/internal/AccountsConfigRules`, `platform/internal/mail/MailConfigRules`, `site/web/LegalRules`), each with its own startup class that collects the problems, logs them and stops the application. Email addresses are checked in three different ways.

**Requirement kept (ARC-11).** Every component reads its settings as a typed `@ConfigMapping`, the application refuses to start with invalid settings, and the message names the setting but never its value.

**Change:**
1. Add `io.quarkus:quarkus-hibernate-validator` (Apache-2.0). With it, Quarkus checks the constraints of every `@ConfigMapping` when the application starts. ARC-9 already says the server uses Jakarta Bean Validation, so this also makes the code match the documents.
2. Put the rules on the config interfaces as annotations: `@Size`, `@Min`, `@Max`, `@Pattern`, `@NotBlank`. Examples: `passwordPepper()` gets `@Size(min = 32)`, `maxConcurrentHashes()` gets `@Min(1) @Max(32)`, `clientIpProxyHops()` gets `@Min(0) @Max(2)`, and the `LegalConfig` texts get `@NotBlank @Size(max = …) @Pattern(regexp = "\\P{Cntrl}*")`.
3. One email rule. Add `platform.api.support.EmailAddress` with the pattern as a constant and `isValid(String)`. `@Pattern(regexp = EmailAddress.PATTERN)` is used on every email setting, and `AccountsRules.validEmail` calls `EmailAddress.isValid`, so the browser, the server and the settings use the same rule (ARC-9).
4. Rules that involve more than one setting or the launch mode stay in code, but only those, each in the startup class of its component:
   - `platform`: the base URL must be `https://` except `http://localhost` in dev and test; the image and file origins (they go into the CSP header, HRD-6); `DEBUG` becomes `INFO` in production.
   - `mail`: `brevo` needs an API key; `outbox` is not allowed in production unless `MAIL_ALLOW_OUTBOX`; the Brevo address is `https://` in production.
5. Remove `LegalRules`, `LegalStartup`, and the parts of `ConfigRules`, `AccountsConfigRules` and `MailConfigRules` that the annotations replace. Where nothing is left, remove the class.

**Check first.** Before removing the old checks, confirm with one test that the startup error of Quarkus 4.0.1 names the property and the rule, and does **not** contain the value (use a pepper that is too short and check that the pepper is not in the message). If it does contain the value, stop and report: this step then needs a different approach.

**Tests.** `ConfigRulesTest` and the other rule tests become tests that build a `SmallRyeConfig` with the mapping and the validator, with a valid set and one invalid value per rule (the same cases as now). The container smoke test still checks that a wrong setting stops the image without showing the value.

**Documents.** `architecture.md` (ARC-11: say that the rules are annotations), `implementation-status.md`.

**Done when** the four rule classes are gone or contain only the cross-setting rules, and every rule that existed before has a test.

**As built (2026-12-04).** The check came out right: Quarkus 4.0.1 reports `accounts.password-pepper must be at least 32 characters`, without the value. Differences from the plan above:
- The email rule is a constraint of our own, `@ValidEmail` in `platform.api.support`, and not a `@Pattern`: the check is deliberately not a regular expression, because CodeQL found that one can take quadratic time (`EmailAddress.isValid`, which `AccountsRules.validEmail` now calls).
- The bucket origins for the CSP header became a `@Pattern` too (`PlatformConfig.ORIGIN`), so only the base address (which accepts `http://localhost` in dev and test) and the log level in production stay in `ConfigRules`.
- `AccountsStartup` and `LegalStartup` had nothing left to do and are removed, with `AccountsConfigRules` and `LegalRules`. The line that said which accounts storage is used went with `AccountsStartup`; SIM-3 adds it to `PlatformStartup`.
- The legal email settings are no longer stripped before the check: a value with spaces or a line break is refused, as the sender address always was.
- The messages now name the property (`legal.privacy-email`), not the environment variable (`LEGAL_PRIVACY_EMAIL`). The environment variable is the property in capitals with `_` for `.` and `-`.
- The tests use `ConfigCheck`, which builds a SmallRye config with the same Bean Validation validator as Quarkus.

## SIM-3: One storage switch
**Now.** Four settings (`accounts.`, `content.`, `limits.` and `songs.allow-in-memory-storage`) are all read from the same environment variable `ACCOUNTS_ALLOW_IN_MEMORY_STORAGE`, and five choice classes decide between memory and the cloud. `InMemoryStorage` checks in every method whether it is allowed, although it is only chosen when it is.

**Requirement kept (ARC-6).** Tests and local work run without cloud services, and a real deployment never keeps data in memory by accident: memory has to be asked for explicitly.

**Change:**
1. One setting in `PlatformConfig`: `website.storage`, environment variable `STORAGE`, values `cloud` (default) or `memory`. `%dev` and `%test` set `memory`.
2. Every choice class reads `PlatformConfig.storage()` instead of its own setting. Remove the four `allow-in-memory-storage` settings from the config interfaces and `application.properties`.
3. Remove `checkAllowed()` from `InMemoryStorage` (and the same check from the other in-memory classes, if they have one).
4. `PlatformStartup` logs a warning when `memory` is used in production mode (the container smoke test does that on purpose); it logs the choice in the "configuration check passed" line, as `AccountsStartup` does now.
5. When `STORAGE=memory`, the Firestore readiness check is skipped, so `FIRESTORE_READINESS_CHECK=false` is no longer needed next to it. Keep the setting if anything else uses it; otherwise remove it.
6. `scripts/container-smoke-test.sh` and `scripts/tests/deploy-smoke-test-selftest.sh` use `STORAGE=memory`.

Runtime choice stays (not a build profile), because the container smoke test runs the production image with memory, and the adapter tests inject the Firestore classes in the test profile.

**Tests.** A test that the default is `cloud`; the existing tests run unchanged with the `%test` setting.

**Documents.** `manual.md` (environment variables), `hosting.md` if it lists the variable, `implementation-status.md` ("The in-memory stores need an explicit switch").

**Done when** `ACCOUNTS_ALLOW_IN_MEMORY_STORAGE` and `allow-in-memory-storage` appear nowhere.

**As built (2026-12-04).** As planned, with these details:
- The setting is an enum, `PlatformConfig.Storage` (`CLOUD`, `MEMORY`); `STORAGE=cloud` or `memory`, in small or capital letters. Any other value stops the application.
- There were six choice classes, not five (`AccountsStorage`, `ContentStorage`, `SongStorage`, `RateLimiterChoice`, `FileStorageChoice`, `ImageStorageChoice`); all read `PlatformConfig.storage()`. `LimitsConfig` had nothing left and is removed.
- The check in every method was in four classes (`InMemoryStorage`, `InMemorySongs`, `InMemoryTexts`, `InMemoryImages`); all are removed, with the test that the in-memory store refused to work when it was not switched on.
- `firestore.readiness-check` (`FIRESTORE_READINESS_CHECK`) is removed: nothing else used it. The readiness check now skips the database only with `STORAGE=memory`.
- The startup line reads `Configuration check passed (version …, storage cloud)`; with memory in production a warning comes first.

## SIM-4: One object storage in `platform`
**Now.** `songs` has `FileStorage`, `GcsFileStorage`, `InMemoryFileStorage` and `FileStorageChoice`; `content` has `ImageStorage`, `GcsImageStorage`, `InMemoryImageStorage` and `ImageStorageChoice`. They are nearly the same code. `architecture.md` (ARC-6) already describes one `ObjectStorage` in `platform`.

**Requirement kept (ARC-5, ARC-6, HOS-11 to HOS-15).** Each component owns its own bucket and no other component touches it. Both buckets stay as they are: the images bucket is public, the files bucket is private. Only the code that talks to Cloud Storage is shared.

**Change:**
1. In `platform/api/storage` (new package): the interface `ObjectStorage` with the methods both use, and an `ObjectStorages` bean whose `forBucket(String bucket)` gives the `ObjectStorage` of one bucket:
   - `SignedUpload signUpload(String objectName, String contentType, long maxBytes, Duration valid)`
   - `String signDownload(String objectName, String contentType, String contentDisposition, Duration valid)`
   - `Optional<byte[]> read(String objectName, int limit)`
   - `void setCacheControl(String objectName, String value)` (what `makeCacheable` does now; the images use it)
   - `void delete(String objectName)`
2. In `platform/internal/storage`: `GcsObjectStorages` (one lazily made `Storage` client for all buckets, the error handling and logging of today) and `InMemoryObjectStorages` (one map per bucket, with a `put` method for tests that replaces the one the tests use now). The choice follows SIM-3.
3. `songs` and `content` keep their bucket names in their own config and call `storages.forBucket(config.filesBucket())` and `storages.forBucket(config.imagesBucket())` once.
4. Remove the eight classes listed under "Now".
5. Optional in the same step, only if it stays small: a helper in `platform` for "read the uploaded object back, and delete it when it is too big", which `SongManagementImpl.completeUpload` and `ImageLibraryImpl.complete` both do. What makes a file acceptable stays in `FileInspector` and `ImageInspector`.

**Architecture rule.** "Only the adapters use the Google Cloud libraries" can become stricter: only `platform/internal` uses `com.google.cloud.storage`.

**Tests.** The tests of the two Gcs classes are merged into one adapter test. The songs and image tests use the in-memory storage as before.

**Documents.** `architecture.md` (ARC-6 now matches the code; the `platform` row in the component table mentions storage), `implementation-status.md`.

**Done when** only one class uses `com.google.cloud.storage`, and uploading, downloading and deleting a song file and an image work against the real buckets (check by hand after the deployment, as in manual A6).

**As built (2026-12-04).** As planned, with these details:
- The choice between Cloud Storage and memory is `ObjectStoragesChoice` in `platform/internal/storage`, following `STORAGE` (SIM-3).
- The services do not keep an `ObjectStorage` field: they keep `ObjectStorages` and ask `storages.forBucket(config.filesBucket())` (or `imagesBucket()`) in one small `storage()` method, so the tests can set the field as before without a start-up step. Asking is cheap: Cloud Storage makes a small object around the one shared client, memory returns the same bucket every time.
- The in-memory bucket gives addresses under `https://<bucket>.example.test/`, and has `put`, `exists`, `count`, `clear` and `cacheControl` for tests. `cacheControl` replaces `isCacheable`, so the image test now checks the exact header value.
- A failure of the storage is now always reported as "The file storage is not available" (it was "image storage" for images); the visitor sees the same 503 page as before, and the log line still names what failed.
- The optional helper for "read the upload back and delete it when it is too big" was not added: the two places differ in how they refuse (the image check also compares the type) and a helper would save only a few lines.
- `ArchitectureTest` has the new rule (only `platform/internal/storage` uses `com.google.cloud.storage`), and `storage` is added to the independent platform packages.

## SIM-5: One rate limiter
**Now.** Three counter systems exist: `platform`'s `RateLimiter` (contact form, uploads), the accounts `AttemptStore` with `AttemptCounter` and `FirestoreAttempts` (login), and `RequestCounter`, which rebuilds the platform's counter on top of `AttemptStore` (recovery). `LoginThrottle` keeps three counters per attempt with doubling waits and a "blocked until" moment.

**Requirement kept (LOG-13, USR-22).** Password guessing and password spraying are stopped; members on the same WiFi do not get in each other's way; nobody can lock a member out on purpose; the answer never shows which accounts exist; all checks are cheap and happen before any password is hashed; the owner gets an alert when one account is attacked.

**New rules for failed logins** (all with the keyed hashes from `Fingerprints`, never an address in a key):

| Counter | Key | Limit | Effect |
|---------|-----|-------|--------|
| One account from one visitor | `login-account-visitor:<account>:<visitor>` | 5 failures in 5 minutes | Refused for the rest of those 5 minutes. A right password resets it. |
| One visitor across all accounts | `login-visitor:<visitor>` | 200 failures in 1 hour | Refused for the rest of the hour (same as now). |
| One account from everybody | `login-account:<account>` | 100 failures in 1 hour | **Only the alert**, nobody is slowed down. |

What changes for the user: the waits are no longer 1, 2, 4, 8 seconds and so on, but a fixed pause after 5 wrong passwords, at most 5 minutes. The account-wide slowdown is dropped. It was the only limit that one person could cause for another member (100 failures from anywhere slowed the account down for everyone), so dropping it matches "nobody can lock a member out on purpose" better than before. Argon2id, the password policy and the per-visitor limit remain the defence against guessing.

**Change:**
1. `RateLimiter` gets two methods: `Hit peek(String key, Duration period)` (the count without counting, for the check before hashing) and `void reset(String key)`. Both the Firestore and the in-memory implementation get them.
2. `LoginThrottle` uses only `RateLimiter`: `waitTime` peeks at the first two counters; `recordFailure` hits all three and logs the alert when the account counter reaches 100; `recordSuccess` resets the account+visitor counter. The `LoginResult.Throttled` wait is the `untilReset` of the counter that refuses.
3. `RecoveryServiceImpl` uses `RateLimiter.hit` directly. Remove `RequestCounter`.
4. Remove `AttemptStore`, `AttemptCounter`, `FirestoreAttempts`, the counter part of `InMemoryStorage` (and its `counterKeys` test helper: the test that keys hold no address uses the in-memory rate limiter instead), and the settings `firstDelay`, `maxDelay` and `accountSlowdown`. Rename the other settings to the table above.
5. `infra/data.tf`: remove `attempts` from the TTL list. Old documents in `attempts` expire within the hour and are not read any more; nothing has to be moved.

**Tests.** `LoginThrottleTest` is rewritten for the table above, with the clock moved by hand: the 5th failure blocks, the block ends after the window, a right password resets, a second visitor on the same account is not blocked, a member on the same network as a sprayer is only blocked after 200 failures from that network, 100 failures on one account log the alert and block nobody. `LoginSecurityTest` and `RecoveryServiceTest` keep their cases. The test that no key contains an address stays.

**Documents.** `login.md` (LOG-13: the new table and the reason; Automatic tests), `user-management.md` (USR-22 if it refers to the old counters), `logging.md` (the alert), `implementation-status.md` (Slice 2), `infrastructure.md` if it lists the TTL collections.

**Done when** only `platform` has a counter implementation and `attempts` is gone from code and infrastructure.

**As built (2026-12-04).** As planned, with these details:
- `RateLimiter.peek(key)` takes no period: the period is the one the first `hit` gave the counter, as Firestore already stored it (`expiresAt`). The in-memory limiter now stores the end of the period too, so both behave the same. `Hit.NONE` is "nothing counted".
- The settings are `accounts.account-visitor-failures` (5), `account-visitor-period` (5 minutes), `visitor-failures` (200), `account-alert-failures` (100) and `failure-period` (1 hour), each with `@Min(1)` where it is a count.
- A login without a visitor address (not a web request; the web layer always has one) only counts toward the alert and is never refused. Before, it could be slowed down by the account limit, which is gone.
- `InMemoryStorage` lost its counters and with them its clock; the store contract lost its counter cases and `moveClock`. The concurrency case lives on in `RateLimiterContract`, which now also covers `peek` and `reset` against memory and the emulator.
- The test that no key holds an address uses `InMemoryRateLimiter.keys()`.
- Tests that relied on the 1-second wait after one wrong password now make five mistakes (`RateLimitWebTest`, `AccountWebTest`, `AccountServiceTest`); the expected `Retry-After` is 300.

## SIM-6: Destructive actions without the confirmation field
**Now.** Destructive endpoints carry `@Destructive`; `DestructiveInterceptor` finds the `confirm` form parameter by reflection and refuses the request unless it is `yes`; `@DestroysData` on the api methods and architecture rules tie the two together; five templates send a hidden `confirm=yes` field.

**Requirement kept (plan: Confirming destructive actions).** Every destructive action asks for confirmation (the dialog, or the confirmation page without JavaScript), and a destructive request can never come from a link or as a side effect of another request. The hidden field adds no protection: any page that can send the `POST` can send the field too. What actually protects is that the request is a `POST` (not a link) and that `CrossSiteRequestFilter` refuses a `POST` from another site.

**Change:**
1. Remove `@Destructive`, `@DestroysData`, `DestructiveInterceptor`, the `confirm` parameters, the hidden `confirm` fields in the templates, and the architecture rules about them.
2. Keep the confirmation pages, the shared dialog (`confirm-dialog.js`) and the `POST`-only endpoints as they are.
3. Add one architecture rule instead: a web method that changes data is never `@GET` or `@HEAD`. The simplest form: methods annotated `@GET` or `@HEAD` in `web` packages do not call api methods whose names start with `delete`, `remove`, `clear`, `make`, `add`, `edit`, `save`, `archive` or `unarchive`. If that turns out to be fragile, use a short list of the destructive api methods in the test instead of a marker annotation.

**Tests.** For every destructive action, keep the tests that a `GET` does not change anything and that a `POST` from another site is refused; remove the "without the confirmation field" tests. Every confirmation page still has its test.

**Documents.** `PLAN.md` (Confirming destructive actions: "A destructive request is always a separate `POST` from a page of this website; it is never a `GET` request or a side effect of another request"), `architecture.md` (ARC-17 and its Automatic tests), the definition of done in `roadmap.md` (the "confirmation test"), `CONTRIBUTING.md` and the pull request template if they mention `@Destructive`, `implementation-status.md`.

**Done when** `Destructive`, `DestroysData` and `name="confirm"` appear nowhere and every destructive action still has its confirmation page and tests.

**As built (2026-12-04).** As planned, with these details:
- The rule is `getRequestsChangeNothing` in `ArchitectureTest`. A name counts as changing data when it is one of the words or starts with one followed by a capital (`deleteFile` yes, `address` no). It follows calls into methods of the same class, so a private helper cannot hide a change. A planted `GET` that deleted a song through a private helper made the rule fail; that check also showed that the first version missed api packages without a subpackage (`songs.api`), which is fixed.
- The per-action tests: the `GET` (the confirmation page) changes nothing, and the same `POST` with the admin's cookie but another site's `Origin` is refused with 403. Clearing a text has no `GET` (its confirmation comes from saving an empty text), so that test checks that a `GET` is 405.
- `DestructiveTest` and its probe resource are removed; what they checked (a `POST` from another site, no `GET`) is covered by the origin tests in `LoginSecurityTest` and the per-action tests.

## SIM-7: `accounts/internal` flat, ARC-18 dropped
**Now.** `accounts/internal` is split into `config`, `passwords`, `security`, `store` (with `memory` and `firestore`), `login`, `recovery` and `users`, with architecture rules on which package may use which. Classes that another package uses must be `public`. The same kind of rules exist for the packages inside `platform`.

**Requirement kept (ARC-2 to ARC-5, maintainability).** The rules *between* components stay exactly as they are: other components only use the `api`, the dependencies are one-way, `web` does not use `internal`. Only the rules *inside* a component are dropped. With about 30 classes, one package is easy to read, and most classes can become package-private, which hides more than the layers did.

**Change:**
1. Move every class of `accounts/internal/config`, `passwords`, `security`, `login`, `recovery` and `users` into `accounts/internal`. `store`, `store/memory` and `store/firestore` stay, because they hold the storage and the in-memory and Firestore versions.
2. Make every class package-private that no other package uses any more.
3. Remove the `package-info.java` files of the removed packages, and the ARC-18 rules for `accounts` and `platform` in `ArchitectureTest`.
4. The `api` packages of `accounts` and `platform` and the `internal` packages of `platform` are not moved: that would change many imports and win little. The rules about them in `ArchitectureTest` are removed with the rest of ARC-18.

**Tests.** The test classes move with the classes they test. No test changes otherwise.

**Documents.** `architecture.md` (remove ARC-18 and the `accounts/internal` tree; the "a login request goes …" walkthrough uses the new places; the Automatic tests list), `implementation-status.md` (the restructuring sections say they were reverted by SIM-7).

**Done when** `accounts/internal` has only `store` below it and `ArchitectureTest` has no rules inside a component.

**As built (2026-12-04).** As planned, with these details:
- 19 of the 20 classes became package-private: nothing outside `accounts/internal` uses them (the other packages and the tests reach them through the `api` and CDI). `AccountsConfig` stays `public`, because Quarkus checks a `@ConfigMapping` with Bean Validation from its own package and fails to start with `IllegalAccessError` when the interface is package-private. `TestAccountsConfig` is package-private.
- One new `package-info.java` for `accounts/internal` lists which classes belong to login, recovery, users, passwords and tokens, so the grouping the packages gave is still written down.
- `onlyThePlatformStorageUsesCloudStorage` stays: it is a rule about a library (ARC-6, SIM-4) that applies to every component, not a rule between packages inside one.

## SIM-8: Thinner web layer
**Now.** Fourteen resources each build their responses by hand: `page()`, `redirect()`, `uuid()`, `actor()`, `Cache-Control: no-store` and `.data("currentPath", …)` are copied between them (twelve times in `SongManagementResource` alone). Templates get their data as untyped `.data(...)` chains, sometimes repeated in one class. The JSON endpoints parse `JsonObject` by hand.

**Requirement kept (ARC-3, ARC-10, ARC-13).** Web classes stay thin and only call the `api`; JSON endpoints use records; pages share their parts. Page content, addresses, status codes and messages do not change.

**Change** (one pull request per component, in this order: `songs`, `accounts`, `content`, `site`; the first one also adds the shared parts):
1. **Type-safe templates.** Each page gets a template record (Qute `TemplateInstance` records with `@CheckedTemplate`), for example `record manage(String currentPath, List<SongRow> active, List<SongRow> archived, String notice, String error, String title, String notes) implements TemplateInstance`. A missing or misspelled value is then a build error. The templates stay in their folder per component. **Check in the first pull request** that `@CheckedTemplate(basePath = "songs")` works on template records with Quarkus 4.0.1; if it does not, use a `@CheckedTemplate` class with static `native` methods instead.
2. **Shared response helpers.** A small final class `platform.api.web.Pages` (a helper, not a base class) with `html(TemplateInstance, int status)`, `seeOther(String path, String noticeKey)` and `uuidOrNotFound(String)`.
3. **The current user.** `CurrentUser` in `accounts/api` gets `require()`, which gives the `UserSummary` or throws `AccessDenied`; the private `actor()` methods go.
4. **Cache headers in one place.** `PrivateCacheFilter` already sends `no-store` for every logged-in visitor. Extend it to every endpoint whose `@Access` is not `PUBLIC`, and to the login and recovery pages, then remove the header from the resources.
5. **JSON as records.** Add `quarkus-rest-jackson` (Apache-2.0). The upload endpoints take and return records (`UploadRequest`, `UploadResponse`, `CompleteRequest`), and invalid input still answers `400` with `{"error": "…"}`, which the upload scripts read.
6. **No repeated rendering.** Where a method renders the same page as another one (for example `SongManagementResource.add` after an error), both call one private method.

**Tests.** The page and web tests (`SongPagesTest`, `UserManagementWebTest`, `EditPagesTest`, and so on) must pass without changes to what they check; only their setup may change. The upload scripts in `scripts/tests` still pass.

**Documents.** `architecture.md` (ARC-13: template records; ARC-10: JSON with records and Jackson), `implementation-status.md`.

**Done when** no resource sets `Cache-Control` or builds a redirect or JSON by hand, and every template is rendered through a record.

**As built, part 1: the shared parts and `songs` (2026-12-04).**
- The check came out right: `@CheckedTemplate(basePath = "songs")` works on template records with Quarkus 4.0.1, and the templates are type-checked at build time.
- `Pages` is in `platform.api.pages`, not `platform.api.web`: a package named `web` inside `api` breaks the rule that the api never depends on web code. Besides the three planned methods it has `html(page)` (status 200), `seeOther(location)` without a notice (the signed file addresses), `json(status, record)` and `jsonError(message)`. `uuidOrNotFound` refuses anything that is not 36 characters, as the user pages already did.
- `PrivateCacheFilter` reads the endpoint's `@Access`; the access filter's redirect to the login page no longer sets the header itself and now says `private, no-store` instead of `no-store`. The login and recovery pages follow in the `accounts` part.
- Quarkus 4 ships Jackson 3. The JSON reader wraps a broken document in a `400` and passes a value of the wrong kind on as it is; `ErrorMapper` turns both into `{"error": "The request is not valid"}` for every JSON endpoint, so the upload scripts keep showing a message. `SongPagesTest` got one case for a value of the wrong kind.
- `UploadResponse` copies its header map (SpotBugs).

**As built, part 2: `accounts` (2026-12-04).**
- The login and recovery pages are public, so the filter could not tell them apart by `@Access`. A marker annotation `@NoStore` in `platform.api.pages` (on `LoginResource` and `RecoveryResource`) makes `PrivateCacheFilter` send `no-store` for them. For an anonymous visitor the header stays exactly `no-store`, as before; a logged-in visitor gets `private, no-store` everywhere.
- Template files with a hyphen (`forgot-password`, `set-password`, `recovery-invalid`, `user-confirm`) use `@CheckedTemplate(defaultName = HYPHENATED_ELEMENT_NAME)` with records named `forgotPassword` and so on.
- `Referrer-Policy: no-referrer` on the recovery pages (HRD-2) is still added by `RecoveryResource`, in one helper; cookies are added to a `Pages.seeOther` response with `Response.fromResponse`.
- The user confirmation page no longer gets the user's address as a separate value: the template never used it (the text names the user).
- No accounts test changed.

**As built, part 3: `content` (2026-12-10).**
- The edit pages (`edit-list`, `edit`, `edit-preview`, `edit-clear`) and the image library (`images`, `image-delete`) are template records; the hyphenated file names use `HYPHENATED_ELEMENT_NAME`, as in `accounts`.
- The image upload endpoints take and return records with the same field names as before (`contentType`, `size`, `alt`, `decorative`; `id`, `uploadUrl`, `headers`, `url`, `width`, `height`), so `image-upload.js` did not change. A value of the wrong kind now gets `400` with `{"error": …}` from `ErrorMapper`; `ImagePagesTest` got that case.
- The list of texts reads the four texts in one request (`EditableTexts.getAll`), as the image library already does.
- The text body of the editor stays a plain text body (`html=…`): it is not JSON, and a form field is limited to 2 KB.

**As built, part 4: `site` (2026-12-10).**
- The public pages are cacheable, unlike all other pages, so a second marker joined `@NoStore`: `@PublicCache(seconds)` in `platform.api.pages`, on a class or a method (the method wins). `PrivateCacheFilter` now decides every `Cache-Control`: login needed or logged in → `private, no-store`; `@NoStore` → `no-store`; `@PublicCache` and status 200 → `public, max-age=…` with `Vary: Cookie`. An error on a cacheable page keeps the `no-store` of the error page (new test, checked by removing the status condition).
- About, agenda and the legal pages use 60 seconds; `robots.txt`, the sitemap and `security.txt` an hour, as before (they now also say `Vary: Cookie`). The become-a-member page is `@PublicCache` for the `GET` and `@NoStore` for the form's answers.
- The error page in `ErrorMapper` is a template record too, so every template is rendered through a record. `ErrorMapper` still sets `no-store` itself: it is the platform's one place for error responses.
- The access filter's redirect to the login page uses `Pages.seeOther`.
- Only `BrevoClient` still uses `JsonObject`: it is the client of the mail API, not a web endpoint.

## Later
The smaller findings of the review are planned separately, after SIM-8:
- ~~`SongManagementResource.songOf()` reads every song and its files to find the song of one file; it should read the file.~~ Done 2026-12-04 with the narrower database reads (`SongManagement.songOf`).
- `ImageLibraryImpl` and `EditableTextsImpl` do not check the role in the service, although ARC-7 says the rules are enforced in the services as well.
- `RecoveryServiceImpl.complete` ends the sessions twice.
- Audit entries are built by hand in twelve places; a factory such as `AuditEntry.success(action, actor, details)` would replace that.
- The SHA-256 and HMAC helpers (six places) and the Firestore `Timestamp` conversions (one per store) could each live in one place in `platform`.
- `ErrorMapper` keeps its texts in a `Map<Integer, String[]>` and escapes JSON by hand.
- ~~`demo/` (a second user interface to keep in step)~~ (deleted 2026-12-04), the duplicate `docs/overview-updated.pdf`, and requirement explanations repeated in code comments.

## Status
Agreed 2026-12-03. SIM-1 to SIM-8 done (SIM-1 to SIM-7 on 2026-12-04, SIM-8 on 2026-12-10; SIM-4 still needs the check against the real buckets after the deployment). The "Later" list remains.
