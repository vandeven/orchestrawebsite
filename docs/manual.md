# Manual: deploy and maintain from scratch

[← Back to plan](PLAN.md)

One manual for everything it takes to set the website up from nothing, build on it, and keep it running. It is written for two readers:

- **The owner** (Part A, C and D): sets up the accounts, deploys, and does the regular maintenance. No programming needed for these parts, but you do copy commands into a terminal.
- **The developer** (Part B): builds, tests and releases changes.

It does not repeat other documents; it links to them. Words in CAPITALS in a command (for example `PROJECT_ID`) are values you fill in. Parts that depend on code that does not exist yet are marked **(to be confirmed when the application exists)**, and are checked when the first code is written. The documents in `docs/` stay leading: if this manual and a requirement disagree, fix the manual.

**Related documents:** [runbook](runbook.md) (emergencies), [instructions](instructions.md) (admins and the pre-launch checklist), [infrastructure](infrastructure.md), [hosting](hosting.md), [security hardening](security-hardening.md), [open items](open-items.md), [roadmap](roadmap.md), [CONTRIBUTING](../CONTRIBUTING.md).

## Where everything lives
Fill this table in during Part A, so anyone can find things.

| Thing | Where | Details |
|-------|-------|---------|
| Code and documents | GitHub repository `vandeven/orchestrawebsite` | Public; the `main` branch is protected |
| Google Cloud project | Google Cloud console | Project ID `orchestrawebsite`; region `europe-west4` for everything |
| Infrastructure code | `infra/` in the repository | OpenTofu ([infrastructure](infrastructure.md), [infra/README.md](../infra/README.md)) |
| OpenTofu state | Private bucket `orchestrawebsite-tfstate-soljazz` | Versioned, never public, created by hand (A3) |
| Secrets | Secret Manager | `PASSWORD_PEPPER`, `MASTER_PASSWORD`, `BREVO_API_KEY` (values added by hand, A4) |
| Application | Cloud Run service `orchestra-website` | Address: output `service_url` of `tofu output` |
| Container images | Artifact Registry repository `orchestra-website` | Last 5 kept |
| Files and images | Two Cloud Storage buckets `orchestrawebsite-PROJECTNUMBER-files` (private) and `...-images` (public, not listable) | Names: output `buckets` |
| Database and backups | Firestore `(default)`, backups by Firestore itself | Weekly backup on Sundays, kept 30 days |
| Logs and alerts | Cloud Logging and Cloud Monitoring | Logs 30 days; alerts go to the address you gave as `TF_VAR_alert_email` |
| Email | Brevo account | Sender address or domain: `to be filled in` |
| Domain | Registrar: `to be filled in` | DNS managed at: `to be filled in` |
| Owners | Two people, both with two-step verification | Names: `to be provided` (the second owner is deferred, see the progress table) |

## Part A: First-time setup (owner)
Do the steps in order. Roughly half a day, apart from waiting for DNS. Check the [open items](open-items.md) first: the domain, name, foundation details and the second owner are needed.

### Progress
Tick a step off here and in its own list below. "Reported" means the owner said so; nothing here has been checked by someone else.

| Step | Status |
|------|--------|
| A1 Two-step verification, GitHub repository, Brevo account | Not reported |
| A2 Google Cloud project `orchestrawebsite` created | Done (reported 2026-11-19) |
| A2 Billing linked to the project | Not reported: check with the command in A2 |
| A2 APIs enabled | Done (reported 2026-11-19, after the first apply failed on missing APIs: use the full command in A2 before the first plan) |
| A2 Second owner | Deferred by the owner; **still needed before launch** (HOS-33) |
| A3 State bucket `orchestrawebsite-tfstate-soljazz` | Done (reported 2026-11-19) |
| A3 First `tofu plan` and `tofu apply` | Done (2026-11-19): 70 resources created. Outputs in step 7 |
| A3 Lock file from the real registry, GitHub variables and secrets | Not reported |
| A4 Secret values | Not reported (Cloud Run needs them, so they were added during the apply) |
| A5 GitHub settings | Not done |
| A6 First deployment | Not done: the workflow exists but has not run yet ([implementation status](implementation-status.md)) |
| A7 Domain and email | Not started (open items 1 and 9) |
| A8 Go live | Not started |

### A1. Accounts and security of your own accounts
- [ ] Turn on two-step verification (a passkey or security key if possible) on: your Google account, GitHub, the domain registrar and the email account that receives alerts ([security hardening](security-hardening.md), HRD-10).
- [ ] Create or confirm the GitHub repository (public, see [security scanning](security-scanning.md)). Require two-step verification for everyone who has access.
- [ ] Create a Brevo account (the free plan is enough) and note the sending limit (about 300 emails a day).
- [ ] Register the domain and choose where DNS is managed. (Until then the website runs on the default `*.run.app` address, see [hosting](hosting.md).)

### A2. Google Cloud project
Install the Google Cloud CLI and the OpenTofu CLI on your computer (or use Cloud Shell in the console, which has the Google Cloud CLI already). The commands below are for a terminal; on Windows put each command on one line (in `cmd` the line-ending backslash does not work). Commands that use `openssl`, `printf` or `grep` need Git Bash or Cloud Shell.

Things to know first:
- `PROJECT_ID` must be unique in all of Google Cloud: 6 to 30 characters, lower case letters, digits and hyphens, starting with a letter. It cannot be changed later. **This project: `orchestrawebsite`.**
- `gcloud billing accounts list` shows the `BILLING_ACCOUNT_ID` (it looks like `012345-6789AB-CDEF01`). You need a billing account with a payment method. Firestore, Cloud Run and the other services need billing, but this website stays within the free allowances and costs close to nothing without visitors (HOS-23 to HOS-27).
- No Google Cloud organization is needed: a project under a personal Google account works.

Create the project and link billing (already done for `orchestrawebsite`; keep the commands for a rebuild):
```
gcloud auth login
gcloud auth application-default login
gcloud projects create PROJECT_ID --name="Orchestra website"
gcloud billing projects link PROJECT_ID --billing-account=BILLING_ACCOUNT_ID
gcloud config set project PROJECT_ID
```
Enable the APIs that OpenTofu needs (all in one command). **Do this before the first `plan`**: a plan only reads, so it does not notice a disabled API, and the apply then stops half way with `SERVICE_DISABLED` errors (this happened on the first run). A new API can take a few minutes to work:
```
gcloud services enable run.googleapis.com firestore.googleapis.com storage.googleapis.com \
  secretmanager.googleapis.com artifactregistry.googleapis.com iam.googleapis.com \
  iamcredentials.googleapis.com sts.googleapis.com cloudresourcemanager.googleapis.com \
  serviceusage.googleapis.com logging.googleapis.com monitoring.googleapis.com \
  billingbudgets.googleapis.com cloudbilling.googleapis.com firebaserules.googleapis.com
```
Check it worked:
```
gcloud billing projects describe PROJECT_ID          # billingEnabled must be true
gcloud services list --enabled | grep -E "run|firestore|storage|secretmanager|artifactregistry|iam|sts|monitoring|billingbudgets|cloudbilling|firebaserules"
```
- [ ] Add the second owner in the console (IAM), with two-step verification ([hosting](hosting.md), HOS-33). Deferred for now; it is a launch blocker.
- [ ] Everything uses `europe-west4` (Netherlands). The location of the Firestore database cannot be changed afterwards (HOS-3).
- [ ] The budget alert is created by `infra/` (A3): you do not set it by hand. A budget alert only warns; the real limit is the Cloud Run maximum of 3 instances (HOS-23).

### A3. Bootstrap the infrastructure
Only the state bucket is created by hand. Everything else comes from `infra/` (INF-9). The bucket is where OpenTofu keeps its record of what exists; losing it means losing track of the resources, so it is versioned.

1. **Create the state bucket** (done for this project; bucket names are unique worldwide, which is why the name has a suffix):
```
gcloud storage buckets create gs://orchestrawebsite-tfstate-soljazz --location=europe-west4 \
  --uniform-bucket-level-access --public-access-prevention
gcloud storage buckets update gs://orchestrawebsite-tfstate-soljazz --versioning
gcloud storage buckets describe gs://orchestrawebsite-tfstate-soljazz \
  --format="yaml(location,versioning,iamConfiguration)"
```
The last command must show `europe-west4`, `versioning: enabled: true`, `uniformBucketLevelAccess: enabled: true` and `publicAccessPrevention: enforced`. If the name is taken, choose another and change it in `infra/backend.hcl` and in `infra/prod.tfvars` (`state_bucket`).

2. **Install OpenTofu 1.13** (the version is pinned in `infra/versions.tf`): <https://opentofu.org/docs/intro/install/>. Check with `tofu version`; it must say 1.13.x. An old install (for example 1.8 alpha) is rejected with "Unsupported OpenTofu Core version": install the right one, open a **new** terminal (the old one keeps the old PATH) and check `where tofu`. Also run `gcloud auth application-default login` once: without it `init` says "could not find default credentials".

3. **Give the details that are not in the public repository.** They are not secrets, but they are personal, so they are not in the committed files. Put them in your own copy of the example file, once:
```
cd infra
copy personal.auto.tfvars.example personal.auto.tfvars      # Git Bash: cp personal.auto.tfvars.example personal.auto.tfvars
```
Fill in the four values in `infra/personal.auto.tfvars`. OpenTofu reads a file ending in `.auto.tfvars` by itself, so `tofu plan -var-file=prod.tfvars` needs nothing more, in any window. The file is git-ignored, and `infra/tests/static-policies.sh` (run in CI) fails if a `*.auto.tfvars` file is ever committed. Check with `git status`: the file must **not** be listed. Use the same values as the GitHub secrets `TF_VAR_ALERT_EMAIL`, `TF_VAR_MASTER_EMAIL`, `TF_VAR_MAIL_SENDER_ADDRESS` and `TF_VAR_BILLING_ACCOUNT_ID` (A4), otherwise the plan shows a change. The file wins over `TF_VAR_...` environment variables, so remove old `set`/`setx` values or keep them equal.

Your own Google account must be an **owner of the project** and **billing administrator of the billing account** (the budget lives on the billing account).

4. **Look before you apply.** `plan` changes nothing:
```
cd infra
gcloud auth application-default login
tofu init -backend-config=backend.hcl
tofu plan -var-file=prod.tfvars -out=plan.out
```
Read the plan. (`plan.out` is a local file: never commit it. A saved plan is stale as soon as anything changes the state, for example a half-finished apply: make a new one.) It should only **create** things (no changes, no deletions): the Cloud Run service, Firestore with its rules, cleanup and backup schedule, two buckets, Artifact Registry, three empty secrets, four service accounts and their roles, the GitHub login (a pool and a provider), alerts, the uptime check and the budget. If `plan` stops with a permission error, write down which one (see "Permission errors" below).

5. **Add the secret values first** (A4: `PASSWORD_PEPPER`, `MASTER_PASSWORD`, `BREVO_API_KEY`). Cloud Run reads the secrets at version `latest`, so it cannot be created while a secret has no version. The secrets themselves are created by the apply, so the order is: apply (Cloud Run fails), add the values, plan again, apply again. It is harmless.

6. **Apply**, only when the plan is what you expect. The first apply uses your own credentials:
```
tofu apply plan.out
```
The apply creates Cloud Run with a Google sample image as a placeholder (the real application is deployed later, A6). Expect about 70 resources on a first run, `0 to change, 0 to destroy`.

7. **Fix and commit the lock file** (it records the checksums of the provider, INF-12). The one in the repository was first made without access to the real registry and is rejected ("doesn't match any of the checksums"): delete `infra/.terraform.lock.hcl`, run `tofu init -backend-config=backend.hcl`, then add the platforms of the pipeline and of other computers and commit:
```
tofu providers lock -platform=windows_amd64 -platform=linux_amd64 -platform=linux_arm64 -platform=darwin_amd64 -platform=darwin_arm64
```

8. **Check the result:** `tofu output` lists the website address (`service_url`), the service accounts, the Workload Identity Federation provider and the buckets. Open `service_url` in a browser: it should show the Google sample page. Check in the console that the uptime check exists (Monitoring) and that you received an email asking to confirm the alert address (confirm it).

9. **Put the outputs in GitHub** so the pipeline can log in without keys. In the repository: Settings, then Secrets and variables, then Actions.
   - *Variables* (not secret): `GCP_WORKLOAD_IDENTITY_PROVIDER` (output `workload_identity_provider`), `GCP_PLAN_SERVICE_ACCOUNT` (output `service_accounts`, the `plan` entry) `GCP_APPLY_SERVICE_ACCOUNT` (the `apply` entry) and `GCP_DEPLOY_SERVICE_ACCOUNT` (the `deploy` entry, used by the deployment workflow, A6).
   - *Secrets*: `TF_VAR_ALERT_EMAIL`, `TF_VAR_MASTER_EMAIL`, `TF_VAR_MAIL_SENDER_ADDRESS` and `TF_VAR_BILLING_ACCOUNT_ID` (the same four values as in step 3, and the same as in your environment, otherwise the pipeline plans a change).

   From then on the infrastructure workflow plans pull requests, applies after your approval and checks for drift every week ([infra/README.md](../infra/README.md)).

**The GitHub identity has numbers in it.** GitHub writes the numeric IDs of the owner and the repository into the identity of every job (`repo:vandeven@1215166/orchestrawebsite@1440075518:pull_request`), and the login rules match that exactly. They are `github_owner_id` and `github_repository_id` in `infra/prod.tfvars` (find them with `gh api repos/OWNER/REPOSITORY --jq '.owner.id, .id'`, or read them from the output of a failed login: a 403 `getAccessToken denied` with the right bindings means the identity differs). A changed binding has to be applied from your own computer, because the pipeline cannot log in until it is right.

**Permission errors.** The roles of the read-only and the apply account were worked out on paper (INF-6). If the first `plan` or a later pipeline run says a permission is missing, add the role in `infra/iam.tf` through a pull request and say so in the status log. Do not give them the owner role.

### A4. Put the secrets in
OpenTofu only created empty entries ([infrastructure](infrastructure.md), INF-3). You add the values. Never put them in the repository, in a chat or in an email. Do this after the first apply and before the real application is deployed.
```
openssl rand -base64 48 | tr -d '\n' | gcloud secrets versions add PASSWORD_PEPPER --data-file=-
printf '%s' 'THE_MASTER_PASSWORD' | gcloud secrets versions add MASTER_PASSWORD --data-file=-
printf '%s' 'THE_BREVO_API_KEY'   | gcloud secrets versions add BREVO_API_KEY --data-file=-
```
(On Windows use Cloud Shell, or Git Bash, for these three commands: `openssl` and `printf` are not in PowerShell.)
- The pepper must be at least 32 random characters (the command above makes 64). Write down **that the pepper is not backed up and not replaced**: if it is ever lost or changed, everybody must reset their password ([login](login.md), LOG-19; [runbook](runbook.md)).
- The master password is 12 to 128 characters. Keep it in your password manager. The Brevo key comes from your Brevo account (A1; SMTP & API, API keys).
- Check that each secret has a version, without showing the value: `gcloud secrets versions list PASSWORD_PEPPER` (and the other two). Each must show one `enabled` version.
- The master email address is not a secret: it is `TF_VAR_master_email` (A3).

### A5. Configure GitHub
In the repository settings (Settings, then the pages named below):
- [ ] **Branches:** protect `main`: changes only by pull request, no force pushes, and the checks below required. The names must be written exactly as the workflows show them ([security scanning](security-scanning.md), SEC-19):
  - `Build and test` and `Container image` (CI)
  - `CodeQL (SEC-6)`, `Dependencies (SEC-1, SEC-2)`, `Secrets (SEC-8)`, `Dockerfile, workflows and infrastructure (SEC-10)` and `Container image scan (SEC-9)` (Security)
  - `Format, validate and policy checks` (Infrastructure)
  A check only appears in the list after it has run once, so open a pull request first. Do not require `Plan (read only)`, `Apply (after approval)` or `Drift check`: they only run in some situations.
- [ ] **General:** allow auto-merge (UPD-8). **Actions:** default workflow permissions read-only, and pull requests from forks need approval to run workflows (SEC-18).
- [ ] **Environments:** create `production` with yourself (and later the second owner) as required reviewers; the infrastructure `apply` uses it, and the keyless login only accepts jobs that run in this environment for `apply` (INF-5, HRD-12).
- [ ] **Code security:** turn on Dependabot alerts and security updates, secret scanning with push protection, code scanning (CodeQL), and private vulnerability reporting (HRD-11).
- [ ] **Code owners:** add `.github/CODEOWNERS` with the real GitHub usernames for `infra/`, `.github/`, `SECURITY.md` and the legal pages ([CONTRIBUTING](../CONTRIBUTING.md)).
- [ ] **Variables and secrets for the infrastructure workflow:** step 8 of A3.
- [ ] **Notifications:** make sure the email address of the owner receives GitHub notifications for failed workflow runs and Dependabot security alerts (Settings of your own account, Notifications) (SEC-17, UPD-12).

**A CodeQL alert that is a false positive.** Dismiss it in GitHub: Security, then Code scanning, open the alert, **Dismiss alert**, reason **False positive**, and write why. Do this only after reading the code; a dismissal is a decision that stays in the history. Currently dismissed on purpose: `java/user-controlled-bypass` in `LoginServiceImpl` (`withLastLogin` is only reached after the password check passed, and that check is the login itself), and `js/xss-through-dom` ("DOM text reinterpreted as HTML") in `editor.js`, `showVisual`: the HTML editor must parse the HTML an admin types. It does that in an inert document (`DOMParser`), rebuilds new nodes from an allowlist (`cleanHtml`, tested with harmful inputs in `scripts/tests/editor-test.js`) and never assigns raw text to `innerHTML`; the server cleans every text again when it is saved and shown. Dismiss it as **False positive** with that reason. A similar alert on `song-upload.js` (the song ID that comes from the page) is answered in the code: the script only continues when the ID is a UUID. If another alert appears in `editor.js` for a different line, read it again: this dismissal covers only that one.

### A6. First deployment
The workflow `.github/workflows/deploy.yml` does every deployment, the first one included. It is written and its parts are tested, but **it has never run against Google Cloud**: expect to fix something on the first run, and send me the log of the failed step.
- [ ] **One more GitHub variable:** `GCP_DEPLOY_SERVICE_ACCOUNT` = `orchestra-deploy@orchestrawebsite.iam.gserviceaccount.com` (output `service_accounts`, the `deploy` entry). Settings, Secrets and variables, Actions, **Variables**. Until it exists the workflow only shows a warning and deploys nothing.
- [ ] Merge a change to `main`, or start the workflow by hand (Actions, **Deploy**, Run workflow, branch `main`). It does, in this order ([hosting](hosting.md), HOS-6):
  1. **Gate:** waits for all tests and scans of that commit. One failure stops everything.
  2. Builds the image, checks it (cold start, headers), pushes it to Artifact Registry, makes a signed statement of where it came from and **verifies** that statement.
  3. Deploys it as a new revision with **no traffic** and its own test address.
  4. Runs the smoke tests against that address. They only read, and they include that the application can read from Firestore.
  5. Runs the **master account job** with the new version: it makes the master account match `MASTER_EMAIL` and `MASTER_PASSWORD` (changed a secret? this is when it takes effect). A failure stops the deployment before the traffic moves.
  6. Only then sends all traffic to it, and checks the live website again. If that check fails, the traffic goes back by itself.
  If any step fails, the website stays on the version it had (on the first run: the Google sample page), and GitHub sends you an email about the failed run.
- [ ] **One-time move to the master account job, in two phases.** The version of the website that is live now still needs `MASTER_EMAIL` and `MASTER_PASSWORD` to start, so they cannot be taken away before the new version runs.
  - **Phase 1 (this change).** Before merging the pull request, run `tofu plan -var-file=prod.tfvars -out=plan.out`. It must add the job, the service account `orchestra-master-job` with its roles and secret access, and change nothing important on the website (the removed `ACCOUNTS_MASTER_SETUP_ON_START` is fine). Then `tofu apply plan.out`. If the apply fails with a 409 about a revision (see [runbook](runbook.md)), run `gcloud run services update orchestra-website --region europe-west4 --project orchestrawebsite --no-traffic --remove-env-vars ACCOUNTS_MASTER_SETUP_ON_START` and plan again until only the new things remain. Do this **before** the merge: the deployment runs the job and fails without it (the traffic then stays where it is). Merge, wait for a green Deploy and check that you can log in as the master.
  - **Phase 2 (a small second change).** Delete the line `website_has_master_settings = true` from `infra/prod.tfvars`, make a pull request, plan and apply. The website then loses `MASTER_EMAIL`, `MASTER_PASSWORD` and the right to read that secret, and only the job keeps them. Expect the 409 again: use `gcloud run services update orchestra-website --region europe-west4 --project orchestrawebsite --no-traffic --remove-env-vars MASTER_EMAIL --remove-secrets MASTER_PASSWORD`, re-run Deploy, and plan until it says `No changes`.
- [ ] Open the website on the `*.run.app` address (`tofu output service_url`). It shows the real home page now, not the sample page. Log in as the master with `MASTER_EMAIL` and the master password (the account is made by the master account job in every deployment). Add the first admins and then the members (see [instructions](instructions.md)).
- [ ] **Try the image library once.** Log in as the master, open Edit pages, then Image library. Add a photo (give it a description), check that it appears with its size, open the About text, use the Image button to insert it, save, and look at the public home page. Then delete the image in the library (the confirmation names the About text). If adding fails, press F12, open the Network tab and repeat: a failed `PUT` to `storage.googleapis.com` points to the bucket's CORS settings or the signed address, a `400` from the website points to the checks on the file. Send me the details.
- [ ] **Try the songs once.** Log in as the master, open Song management (menu), add a song, add a PDF, an MP3 and a text file, then log in as a member (add one in User management) in a private window: the song and its files are on the Member page, download each file and play the recording. Archive the song and check that it is gone for the member and that the old download address no longer works. Unarchive it, then delete it (the confirmation names the song). If adding a file fails, press F12, open the Network tab and repeat: a failed `PUT` to `storage.googleapis.com` points to the bucket's CORS settings or the signed address, a `400` from the website points to the checks on the file.
- [ ] Check that the uptime check is green and that the alert emails arrive (send a test alert).
- [ ] If something is wrong with a version that did get traffic: go back with the commands in the [runbook](runbook.md) (rollback).

### A7. Domain and email

- [ ] **Switch off the IP restriction in Brevo** (Security, Authorized IPs). Cloud Run has no fixed outgoing address, so with the restriction on, every email fails with `The email service refused a message (status 401)` in the log, even with a correct key. After adding or changing the key in Secret Manager, deploy a new revision (re-run the Deploy workflow): the secret is read when a container starts.

- [ ] **Without a domain, use one verified sender.** In Brevo (Senders), add and verify one address you can open. It is personal, so it is not in the repository: set `TF_VAR_mail_sender_address` (like in A3) before every `tofu plan`. Delivery from a free-mail address is poor (spam folders), so this is for testing. With the domain, verify it in Brevo and use an address on it. `mail_provider = "outbox"` in `prod.tfvars` exists only as an emergency fallback: it sends nothing.
When the domain exists:
- [ ] Set `domain` in `prod.tfvars`, run `tofu plan` and `tofu apply`, and add the DNS records that the output lists (the domain mapping).
- [ ] In Brevo, verify the domain and add the records it gives you: **SPF, DKIM and DMARC**. Add **CAA** records, switch on DNSSEC and the registrar lock, and set automatic renewal (HRD-16).
- [ ] Update `PUBLIC_BASE_URL`, the CORS settings of the buckets (these follow from `domain`), the sender address, the legal pages and the sitemap, then deploy.
- [ ] Send the password recovery, password changed and contact messages to a few real mailboxes and check spam placement ([design](design.md), DES-12).

### A8. Go live
- [ ] Every item in the [open items](open-items.md) is provided and the real content is entered.
- [ ] The pre-launch checklist in [instructions](instructions.md) is complete: the review and threat model, a restore test, a rebuild test, the manual accessibility check and the email check.
- [ ] Write the final details in the "Where everything lives" table.

## Part B: Developing (developer)

### B1. What you need
- **Git**, **Java 25 or newer** (the code is built for Java 25; for example Temurin 25), and a browser. The Maven wrapper downloads Maven itself: use `./mvnw` in a Unix shell (Git Bash on Windows) or `mvnw.cmd` in PowerShell.
- **Docker**, only to build and try the container image (B3).
- **OpenTofu 1.13** and the **Google Cloud CLI**, only for `infra/` (A2, A3).
- Docker also starts the **Firestore emulator** that the adapter tests of the stores use (B3). There is no Cloud Storage emulator yet. Development and most tests use in-memory stores, so the emulator is only needed for `FirestoreStoresTest`.

### B2. Run it locally
```
git clone https://github.com/vandeven/orchestrawebsite.git
cd orchestrawebsite
./mvnw quarkus:dev          # http://localhost:8080
```
- In development the application uses in-memory stores (`STORAGE=memory`, set in the dev section of `application.properties`) and fake secrets (all contain `FAKE-NOT-A-SECRET`), so nothing is kept between restarts and no real cloud service or secret is needed. A real deployment leaves `STORAGE` out: the default is `cloud`.
- The master account exists at startup: `master@example.test` with the password `accounts.master-password` in the dev section of `src/main/resources/application.properties`. Only development and tests do this (`LocalMasterAccount`); a production build never sets up the master itself, only the master-setup job does. Log in, add a user, and open `http://localhost:8080/dev/outbox` to read the "email" that was sent (the link to choose a password is in it). This page only exists in development.
- A seed command with fake users, songs and texts does not exist yet.

Try the container image the way production runs it (it needs the environment variables the application checks at startup):
```
./mvnw -DskipTests package
docker build -t orchestra-website:local .
bash scripts/container-smoke-test.sh orchestra-website:local
```
The script starts the image with fake settings and checks the cold start, the security headers, the error page and that nothing internal is reachable.

### B3. Test and check
```
bash scripts/firestore-emulator.sh start         # once; needs Docker; "stop" removes it again
export FIRESTORE_EMULATOR_HOST=localhost:8086    # in cmd: set FIRESTORE_EMULATOR_HOST=localhost:8086
./mvnw clean verify    # everything below, the same as the pipeline
./mvnw spotless:apply  # fixes the formatting
```
Without `FIRESTORE_EMULATOR_HOST` the Firestore tests are skipped and the build passes without them; the pipeline always runs them. The emulator image is pinned by digest in `scripts/firestore-emulator.sh` (Dependabot does not see it: update the digest by hand now and then, and keep `scripts/firestore-emulator.sh` and the pipeline in step, they use the same script).
`verify` runs: the Maven Enforcer rules (pinned versions), the compiler with warnings as errors, all tests, the architecture tests (ArchUnit), the formatting check, SpotBugs with Find Security Bugs, the SBOM, and the 80% coverage rule. **Always use `clean`**: a build that does not recompile can hide errors.
- Architecture tests fail the build when a component reaches into another's `internal` package, a web class uses `internal`, an endpoint lacks `@Access`, or a web method that answers a `GET` changes data ([architecture](architecture.md)).
- **The upload script of images** (`image-upload.js`) is checked with `scripts/tests/image-upload-test.js` (prints `All image upload checks passed`): it must read the file without a `blob:` address, which the Content-Security-Policy forbids for pictures.
- **The scripts of the songs pages** (`audio-player.js`, `song-upload.js`) are checked the same way with `scripts/tests/songs-test.js` (prints `All songs script checks passed`).
- **The editor script** (`src/main/resources/META-INF/resources/js/editor.js`, which also covers the Image dialog; the upload script `image-upload.js` needs a real browser) has its own check in a simulated browser: `scripts/tests/editor-test.js`. It is **not** part of the pipeline, because that would need an npm package (jsdom) in CI. Run it after changing the script: in an empty folder `npm init -y && npm install jsdom`, then from the repository `NODE_PATH=<that folder>/node_modules node scripts/tests/editor-test.js` (in cmd: `set NODE_PATH=...`). It prints `All editor checks passed`.
- Browser tests (Playwright) and accessibility checks (axe) are not set up yet. The editor has therefore **not been tried in a real browser** yet: try it by hand (B2, log in as the master, Edit pages) after changing it.
- The checks for `infra/` are in [infra/README.md](../infra/README.md).
- Every pull request must also pass the security scans ([PLAN](PLAN.md#automatic-tests)).

### B4. Make a change
1. Read the feature document and the [architecture](architecture.md) rules. If the change is not in a requirement, change the document first (a new requirement ID, validation rules, tests, a line in the status log).
2. Make a branch (`feature/…`, `fix/…`, `infra/…`) and build in thin slices ([roadmap](roadmap.md)).
3. Put the code in the right component: `api` for what others may use, `internal` for the implementation, `web` for thin endpoints and pages. Give every endpoint an `@Access` level, make deletes a `POST` with a confirmation page and the shared dialog, write validation rules once as constants, and write audit entries from the services.
4. Write the tests: every requirement, every validation rule (valid, boundary and invalid), access for every role, and a confirmation test for every delete (the confirmation page changes nothing, another site is refused).
5. If you change what is stored in Firestore, add a `schemaVersion` step and an idempotent migration that works forward ([hosting](hosting.md), HOS-3).
6. Update `docs/implementation-status.md` (what is built, what was left out, what differs from the documents) and add a line to the status log in `docs/PLAN.md`.
7. Open a pull request and complete the checklist in the template ([CONTRIBUTING](../CONTRIBUTING.md)).

### B5. Release
There is no separate release step. Merging to `main` deploys: the new version is tested through its own address and only then gets traffic (HOS-6). To undo a release that got through, see the rollback in the [runbook](runbook.md). The commit ID of the running version is in every log line and on the 500 error page (HOS-35); it comes from the `APP_VERSION` variable that the pipeline sets when it builds the image.

### B6. Change infrastructure
Edit `infra/` in a branch. The pull request runs the format, validation and policy checks, and the read-only plan (shown in the job summary of the check). After the merge, the owner approves the `apply` in the `production` environment ([infrastructure](infrastructure.md), INF-5). Do not click changes in the console; if you must in an emergency, put it in the code within a few days (INF-14).

### B7. Find out what went wrong
Use the request ID from the error page to search in Logs Explorer. The audit trail is in the same place, filtered on `audit=true` (the audit fields are under `jsonPayload.mdc`); saved queries are listed in [logging](logging.md) (LGG-15).

### B8. Make a new PDF of the overview
`docs/overview.html` is the plain-English summary and `docs/overview.pdf` is the same content. When you change the HTML, make a new PDF with Chrome or Edge (close other windows of that browser first, or add `--user-data-dir=TEMPORARY_FOLDER`):
```
chrome --headless --disable-gpu --no-pdf-header-footer --print-to-pdf=docs/overview.pdf docs/overview.html
```
On Windows use the full path, for example `"C:\Program Files\Google\Chrome\Application\chrome.exe"` or `msedge.exe`. Open the PDF and check the page breaks. (The PDF is not made by the pipeline; it can be out of date, and `overview-updated.pdf` is an older working copy.)

### B9. Working with Claude Code in the sandbox
- **`git push` fails with `could not read Username for 'https://github.com'`:** the sandbox has no GitHub credential. On your own computer run `sbx secret set github --sandbox claude-orchestrawebsite -t "$(gh auth token)"` (the sandbox name is in `$SANDBOX_NAME` inside the sandbox). Then pushing from inside the sandbox works.
- **A network request is blocked ("Approval required for HOST"):** run `sbx policy approval ls` on your own computer, read what is asked, and answer it with `sbx policy approval respond ...`. Approve only hosts you recognise.
- **`./mvnw clean` fails on the shared drive:** files in `target/` cannot always be deleted on that drive. Build from a clean copy outside the drive instead: `rsync -a --delete --exclude target --exclude .git ./ /tmp/build/` and run `./mvnw clean verify` there.
- **A commit fails once with "invalid object":** the shared drive shows new files late. Wait a few seconds and run the same `git commit` again; `git fsck` shows whether anything is really wrong.

### B10. Tool versions (where they are pinned)
| Tool | Version | Pinned in |
|------|---------|-----------|
| Java (target) | 25 | `pom.xml` (`maven.compiler.release`) |
| Quarkus | 4.0.1 | `pom.xml` (the Quarkus platform) |
| Maven | the wrapper's | `.mvn/wrapper/maven-wrapper.properties` |
| Container base image | Temurin 25 JRE on Alpine, by digest | `Dockerfile` |
| Firestore emulator image | by digest | `scripts/firestore-emulator.sh` |
| Google Cloud client libraries | BOM 26.94.0 | `pom.xml` |
| OpenTofu | 1.13 (at least 1.13.0, below 1.14) | `infra/versions.tf` |
| Google provider | 8.12.0 | `infra/versions.tf` and `infra/.terraform.lock.hcl` |
| GitHub Actions | by commit hash | `.github/workflows/` |
Dependabot proposes updates to all of these ([automatic updates](automatic-updates.md)).

## Part C: Routine maintenance (owner)
Most of it arrives by email as an alert. These are the things to do on a schedule.

### Every week (10 minutes)
- [ ] Look at the alert emails and the weekly scan and drift check results in GitHub (Actions and the Security tab). Fix or write down every failure.
- [ ] Look at open Dependabot pull requests: **major updates are merged by hand** after they pass the checks; minor and patch updates merge by themselves after 2 days ([automatic updates](automatic-updates.md)). An update that has been open more than 7 days needs attention.
- [ ] If an infrastructure update was merged, approve or reject its `apply`.

### Every month (30 minutes)
- [ ] Check the cost report against the budget, and that the maximum of 3 instances is still set. Look for cost surprises (downloads are the one cost that can grow).
- [ ] Look at the email usage in Brevo against the daily limit, and at the daily cap on contact messages.
- [ ] Skim the error logs for the month, and the uptime history.
- [ ] Check the user list: remove people who left, and check that the admins are the right people ([instructions](instructions.md)).
- [ ] Check that the weekly database backup is there and recent.

### Every quarter (1 hour)
- [ ] Update Quarkus when a new minor version is out: it is not merged automatically. Run `./mvnw quarkus:update`, read the migration notes, test, and merge by hand. Check that the Java version is still supported, and plan a move to the next long-term release when needed.
- [ ] Update OpenTofu and the providers if they were held back, and read their release notes.
- [ ] Look at the accepted security exceptions file and remove the ones that have expired or are fixed ([security scanning](security-scanning.md), SEC-15).

### Every year (half a day)
Follow the yearly list in [instructions](instructions.md): restore from a database backup, rebuild the infrastructure in a temporary project, check the manual backup of the music files and images, repeat the manual accessibility check, and review the accounts. Also:
- [ ] Renew the domain (or check that auto-renew works) and check the DNS records.
- [ ] Rotate the Brevo API key and the master password (see D1).
- [ ] Re-read the privacy, cookies and terms pages, and the retention periods, against how the website really works ([legal pages](legal-pages.md)).
- [ ] Review the threat model and the security hardening list for anything that changed ([security hardening](security-hardening.md), HRD-17).

## Part D: Procedures

### D1. Rotate a secret
- **Brevo API key:** create a new key in Brevo, add it as a new version of the `BREVO_API_KEY` secret, deploy a new revision (a merge to `main`, or a manual start of the deploy workflow), check that an email is sent, then delete the old key in Brevo.
- **Master password:** add a new version of the `MASTER_PASSWORD` secret and deploy. The setup job runs once per deployment and sets the master account's password to the new value (USR-15).
- **`PASSWORD_PEPPER`:** **do not rotate.** Changing it makes every stored password invalid. Only do it after a suspected break-in; then follow "Nobody can log in" in the [runbook](runbook.md).
- If a secret leaked: treat it as a break-in (see the [runbook](runbook.md)).

### D2. Add or remove an owner or developer
- **Owner:** add them in Google Cloud IAM (owner role) and as a GitHub administrator, both with two-step verification, and add them as reviewers of the `production` environment. To remove one, reverse these and check the "Where everything lives" table. Keep at least two owners (HOS-33).
- **Developer:** invite them to the repository with write access and add them to `CODEOWNERS` if needed. They never need access to Google Cloud or the secrets.
- **Admin of the website:** an admin or the master adds the person on the User management page ([instructions](instructions.md)).

### D3. Change the domain
Change `domain` and `PUBLIC_BASE_URL`, apply `infra/`, move the DNS records, verify the new domain in Brevo (SPF, DKIM, DMARC), and update the legal pages, the sitemap and canonical addresses. Keep the old domain redirecting to the new one for a long time. Test recovery emails again.

### D4. Upgrade Java, Quarkus, OpenTofu or a provider
Do it in a branch. Run the full test suite, the architecture tests and a local run. For Quarkus use `./mvnw quarkus:update` and read the migration guide. For OpenTofu and providers, read the plan on the pull request: it must not show unexpected changes (INF-12). Merge by hand; deployment still goes through the safe release flow.

### D5. Change what is stored (a data migration)
Add a `schemaVersion` step, keep the code able to read the old version, write the migration as an idempotent job that moves forward, and test it with documents of every older version. Release in two steps so that rolling back the application still works ([hosting](hosting.md), HOS-3).

### D6. Restore, roll back, rebuild
See the [runbook](runbook.md): rolling back a deployment, restoring a database backup or deleted files, nobody being able to log in, and rebuilding from the repository.

### D7. A cost spike or an attack
1. Look at the budget alert and Cloud Run request counts, and the logs for the repeated source.
2. Lower the maximum number of instances to 1 in `infra/` (or in the console as an emergency, and put it in the code afterwards) to cap the cost.
3. Check the login and contact limits and alerts ([login](login.md), LOG-13; [security hardening](security-hardening.md), HRD-7). Do not use paid protection; the limits and the instance cap are the defence.
4. When it is over, restore the normal settings and write down what happened.

### D8. Hand the project over
Give the new owner: the repository, the Google Cloud project (owner role) and billing, the Brevo account, the domain registrar and DNS, the password manager entries for the master password and the secrets (never the pepper in chat), this manual, the [runbook](runbook.md) and the [instructions](instructions.md). Walk through Part A (read-only), the "Where everything lives" table and one test restore together, then remove the old owner's access.

### D9. Retire the website
Export the Firestore data and the buckets for the foundation's archive, tell the members, delete the Google Cloud project (stops all costs), cancel or transfer the domain, and delete the Brevo account. Check that no personal data remains in backups after 30 days ([legal pages](legal-pages.md), LEG-4).

## Status
Draft. The commands in Part A and B are checked when `infra/` and the application exist.
