# WellnessCRM Patient App — Implementation Status

Last updated: 2026-12-03 (session 22 — single-tenant login)
Current phase: Feature-complete (23 routes). One functional gap: no working push channel.

## Session 21c — Catalog > Packages tab, read-only (2026-08-31)

Web patient portal has a Catalog > Packages tab (`GET /api/packages` — absolute path, not
under `/api/wellness/`, same pattern as `/api/auth/*` and `/api/payments`) listing bundled
multi-service plans: name, Live/Inactive badge, the bundled services, session count, discount
%, tax %, sell-by date, validity window, price with a struck-through gross price, and — if the
patient already owns one — an `ownedPlan` block (status, completed/total sessions).

Added a "Packages" tab beside "Services" in `CatalogTabScreen`
(`TAB_LABELS = ["Services", "Packages", "Categories", "Memberships"]`), new
`ServicePackage`/`OwnedServicePlan` domain models, `ServicePackageDto` (+ nested DTOs) in
`CatalogDtos.kt`, `WellnessApiService.getServicePackages()`, and `GetPackagesUseCase` — same
`Result<T>` + Catalog feature layering as the existing Services/Categories tabs, loaded eagerly
in `CatalogViewModel.init` alongside them.

**Explicitly scoped down per user direction**: only the GET/listing side is implemented. The
web session's network capture only showed the list call, no purchase (order/confirm) endpoint
— rather than guess at an unverified payment contract, "Buy package" just shows a
"Package purchase is coming soon." toast (`CatalogUiEvent.BuyPackage` →
`packageActionMessage`). Wiring real Razorpay purchase needs the confirmed endpoint first.

Also fixed two pre-existing lint errors on `MedicationReminderReceiver.notify()` calls
(missing-permission dataflow warning that lint doesn't resolve through the receiver's own
`hasNotificationPermission()` helper) — same `@SuppressLint("MissingPermission")` pattern
already used in `WellnessSocketManager.showSystemNotification()`.

✅ `:app:compileDebugKotlin` clean · ✅ no new test regressions — the 4 failing tests
(`BackendImageUrlResolverTest`, `CatalogMappersTest`, `GiftCardMapperTest`) are pre-existing
and unrelated: `app/build.gradle.kts`'s debug `BASE_URL` is still temporarily pointed at
`crm.globusdemos.com` (noted in session 20 above) while those tests hardcode
`globuscrm.globussoft.com`; confirmed via `git stash` that they fail identically without any
of this session's changes.

## Session 21b — "My Prescription Requests" entry point on PrescriptionsScreen (2026-08-31)

Web portal's Clinical section has two pages reachable from the sidebar: "My Prescriptions"
(plain list, as Android already had) and "My Prescription Requests" (full renewal-request
history with status chips) — separate pages, not one merged view (an earlier pass in this
session tried merging them inline into one screen; reverted per explicit feedback — keep the
main Prescriptions page exactly as it was, only add an entry point to the history).

Added a "My Prescription Requests" button at the top of `PrescriptionsScreen`'s list. Tapping
it sends a new `PrescriptionsNavEvent.ToRequestHistory` nav event, which `NavGraph.kt` routes
to the existing `Screen.PrescriptionRequests` destination (`PrescriptionRequestsScreen`,
previously only reachable from the Dashboard's "My Products / Medicines" tile — that tile is
unchanged, this is a second entry point to the same screen). No new state, no duplicated
fetch/card code. ✅ `:app:compileDebugKotlin` clean · ✅ health feature unit tests all passing.

## Session 21a — stale renewal-status chip (2026-08-31)

Reported: after a renewal request was accepted/completed on the backend (confirmed via
notification inbox), the prescription card still showed "Renewal pending". Two real bugs in
`PrescriptionsViewModel`/`PrescriptionsScreen`, both fixed:

1. `loadOpenRenewalRequests()` silently swallowed failures (`else -> Unit`) and the
   pull-to-refresh spinner (`isRefreshing`) was wired only to `state.isLoading` (the
   prescriptions list load), not to the renewal-status fetch — so a refresh could look
   "done" while the renewal-status call was still in flight or had failed, leaving
   `openRenewalPrescriptionIds` stale. Added `renewalStatusLoading` to `PrescriptionsUiState`;
   the spinner now waits on both fetches.
2. There is no socket push for renewal status (see CLAUDE.md "Real-time Notifications"), and
   `PrescriptionsViewModel`'s fetch only ran in `init` — returning to an already-open
   back-stack entry (e.g. from the PDF viewer or Before/After scan) never re-fetched. Added
   `LifecycleEventEffect(ON_RESUME)` in `PrescriptionsScreen` to re-hit
   `GET /portal/prescription-requests` every time the screen becomes visible again.

✅ `:app:compileDebugKotlin` clean · ✅ `PrescriptionsViewModelTest` all passing (unchanged
assertions — `renewalStatusLoading` defaults `false` and isn't asserted by existing tests).

> **Reading note.** Sections below dated 2026-06-04 and earlier are kept as history per the
> "never delete entries" rule, but they predate five commits (treatment analysis, CameraX,
> medication reminders, backend image handling) and several of their claims are no longer
> true — in particular anything about FCM, and the note that Treatment Plans / Consent Forms
> are deep-link-only. **Session 17 below supersedes them.**

---

## Session 17 — Full audit + live re-test (2026-08-26)

Device: Samsung SM-M176B (RZGL40S9CMK), Android 16 | Build: debug
Account: `goutambarik@getairmail.com` — userType CUSTOMER, userId 254, **patientId 2967**,
tenant **144 "Durga Wellness Clinic"** (US / USD, TRIAL plan, self-registered 2026-08-26).

### Verified working (API + on-device)

Login · splash/auth routing · dashboard · Bookings (all 4 buckets) · Catalog (3 sub-tabs) ·
Finance (3 sub-tabs) · Prescriptions · Treatment Plans · Consent Forms · Wallet · Loyalty ·
Memberships · Notification inbox · Waitlist · Profile view/edit · avatar upload + delete
(S3) · DSAR export · dark mode · all 14 deep links.

**Every one of the 69 HTTP calls the app made returned 200. No crashes.**

### Not verifiable on this account 🔴

Tenant 144 has an empty catalogue — `GET /public/tenant/durga-wellness-clinic` independently
returns `services: []`, `locations: []`, `resources: []`. These flows render correct empty
states but could not be exercised end-to-end:

booking an appointment · waitlist add (needs a `serviceId`) · gift-card purchase + Razorpay ·
prescription PDF viewer · treatment-plan / consent detail + PDF · membership purchase ·
cancel / reschedule · medication reminders · treatment-analysis camera flow.

**To close this out, a login on a tenant with catalogue data is needed** (or seed services
onto tenant 144). This is a test-data gap, not an app defect.

### Defects found and fixed this session

| # | Defect | Fix | Verified |
|---|--------|-----|----------|
| 1 | Cert pins targeted `crm.globusdemos.com` while `BASE_URL` is `globuscrm.globussoft.com` — **pinning was inert**; pin-set also expired 2026-09-04 | Re-pinned to the live GTS **intermediate + root** (leaf rotates ~90d and would break the app). Added an independent OkHttp `CertificatePinner`; debug flavour ships a pin-free config so proxying still works | ✅ R8 release build passes |
| 2 | Hardcoded `TENANT_SLUG` showed **"Dr. Enhanced Wellness"** to a patient of Durga Wellness Clinic; registration filed new users under tenant 1 | Login/register now persist the authoritative `tenant` block from the auth response; Splash no longer overwrites it for a signed-in user; registration uses the slug-resolved tenant id | ✅ shows "Durga Wellness Clinic" after login **and** after cold restart |
| 3 | Notification Settings was a **mock** — `save()` was `delay(300)`; nothing persisted, no toggle had any effect | Real `NotificationPreferencesRepository` on DataStore + use cases; `WellnessSocketManager` now honours categories, channels and quiet hours | ✅ survives logout and cold restart; verified in `wellness_prefs.preferences_pb` |
| 4 | 8 failing unit tests (stale assertions, not product bugs) | Fixed setup + rewrote assertions to the real contract; added quiet-hours wrap-around tests | ✅ **111 tests, 0 failures** (was 102 / 8 failing) |
| 5 | Debug OkHttp logging at `BODY` wrote prescriptions and JWTs to Logcat | Dropped to `HEADERS`; `Authorization` / `Cookie` / `Set-Cookie` redacted | ✅ |
| 6 | Dashboard greeting used `basicMarquee` — scrolled forever and clipped mid-glyph | Single line + `TextOverflow.Ellipsis` | ✅ |
| 7 | Catalogue endpoints refetched on every tab switch (`services` ×8, `my-memberships` ×7 in one session) | `CatalogueCacheInterceptor` — 60s HTTP cache on a **non-PHI allowlist only**, evicted on logout | ✅ 134ms → 3–9ms on repeat; Catalog tab now works with **no network** |
| 8 | Unread bell badge stale until the inbox was opened | `MainViewModel` syncs notifications on every sign-in | ✅ |
| 9 | `notification_icon.png` (62 KB colour bitmap) used as a **small icon** — Android renders those as a white silhouette | Unified on the existing `ic_notification` vector | ✅ |
| 10 | `wellness_crm_logo.png` 2.4 MB single-density; `globus_crm_logo.png` unreferenced | WebP @1080px (**2364 KB → 149 KB**, 0.26% mean pixel diff); unused asset deleted | ✅ splash renders correctly |
| 11 | `FinanceTabScreen` imported 6 symbols from `feature/wallet/presentation` (rule 2) | Tabs passed as composable slots from NavGraph | ✅ 0 cross-feature presentation imports remain |
| 12 | `NotificationSettingsScreen` took a ViewModel parameter (rule 6) | Stateless `state` + `onEvent`; VM resolved in NavGraph | ✅ |
| 13 | `portal/product-categories` wired through the repository but never called; returns 403 | Removed the endpoint, repo method, DTO, domain model and unused `BookingState.categories` | ✅ |
| 14 | Duplicate `STATUS.md` / `status.md`, byte-identical — breaks case-insensitive checkouts | `STATUS.md` deleted | ✅ |
| 15 | 3 Room schema dirs from two prior package renames | Stale dirs removed | ✅ |
| 16 | Dark mode + notification prefs wiped on logout | `DataStoreManager.clearAll()` preserves device-level preferences (no patient data) | ✅ |

### 🔴 Open — needs a backend decision

**There is no working push channel.** FCM was never integrated (no Firebase dependency, no
`google-services.json`). Socket.IO cannot connect either: `/socket.io/` on the API origin
serves the web app's HTML, not an Engine.IO handshake — probed `/socket.io/`,
`/api/socket.io/`, `/ws/socket.io/`, `/wellness/socket.io/`, none is a gateway.

Notifications now arrive **only** over REST, pulled on sign-in and on inbox open. A patient
with the app closed receives nothing.

Client-side groundwork is done: `SOCKET_URL` / `SOCKET_PATH` are BuildConfig fields
(`SOCKET_URL` empty ⇒ socket disabled), reconnects are bounded at 10 attempts instead of
`Int.MAX_VALUE`, and connect failures are logged under `WellnessSocket` rather than
swallowed. **Set `SOCKET_URL` once a gateway is mounted, or integrate FCM.**

Also still open: `GET /loyalty/{patientId}` is not ownership-scoped on the backend.

---

## Session 18 — Medicine depletion / low-stock reminder (2026-08-28)

Scope: only the reminder-notification piece of the client checklist's "Medicine / Product
Low-Stock Reminder" item — no My Products screen, no refill request submission flow, no
configurable threshold UI. Those remain unbuilt.

`feature/health/reminder/` already had a per-dose "take your medicine" `AlarmManager`
reminder (opt-in per prescription via the existing toggle in `PrescriptionsScreen`).

**First cut (superseded within this session):** added a depletion alarm computed as
`duration × qty` from the drug's `qty` field on `GET /portal/prescriptions`. Verified
end-to-end on-device (Samsung SM-M176B) — toggling the reminder correctly scheduled an extra
`AlarmManager` entry (pending count 120 → 121) and a `BuildConfig.DEBUG` test alarm confirmed
the notification rendered correctly. Dropped after user feedback: the sample API data makes
`qty` unreliable for this math (see the Minoxidil sample — `qty` and `dosage` aren't in
compatible units), and the user explicitly said not to compute duration × qty at all.

**Final design:** a new **"Request Meds" button** on `PrescriptionsScreen` (above the list)
calls `GET /api/wellness/my-prescriptions` — a richer endpoint (not `/portal/prescriptions`)
that returns the backend's own computed `validUntil` per prescription. The depletion alarm
now fires `DEPLETION_REMINDER_LEAD_DAYS` (3) days before `validUntilAt` (from that endpoint)
when known, falling back to the existing locally-estimated `endAt` (`startAt + duration`,
no qty) when the patient hasn't tapped the button yet or the backend sent no `validUntil`.
Tapping "Request Meds" also auto-enables a reminder for any returned prescription that
doesn't have one yet.

Files touched this session (net, after the qty revert): `HealthDtos.kt`
(`MyPrescriptionsResponseDto`/`MyPrescriptionDto` — deliberately only model `id` +
`validUntil`, since other fields like `drugId` are inconsistently typed across drugs in real
responses and aren't needed here), `WellnessApiService.kt` (`getMyPrescriptions()`),
`PrescriptionReminderEntity.kt` (+`validUntilAt: Long?`, Room `MIGRATION_3_4`, DB version
3→4), `MedicationReminderScheduler.kt` (depletion trigger = `validUntilAt ?: endAt`, replacing
the qty math), `PrescriptionReminderRepository.kt` (`requestMeds()`), `HealthState.kt` /
`PrescriptionsViewModel.kt` / `PrescriptionsScreen.kt` (the button + event + loading state).
`Drug.qty`, `ScheduledMedication.qty`/`totalSupplyDays()` and their tests were fully reverted.

✅ Verified on-device (same Samsung SM-M176B, reconnected after the earlier adb drop).
`assembleDebug` installed clean over the first-cut build — `MIGRATION_3_4` applied without
a crash (app launched straight to a working Home screen, confirmed via logcat: no
FATAL/AndroidRuntime/Room/SQLite errors, only a benign unrelated `SQLiteLog` warning).
Tapped "Request Meds" on `PrescriptionsScreen`: OkHttp log confirms
`GET https://globuscrm.globussoft.com/api/wellness/my-prescriptions` → **200**, with the
normal portal patient JWT `Authorization` header — so this non-`/portal/`-prefixed route
**is** reachable with the existing CUSTOMER token, resolving the one open auth question.
Response parsed cleanly via `MyPrescriptionsResponseDto` (no crash, despite the DTO
intentionally not modeling the inconsistently-typed fields). For this account's one
reminder-enabled prescription (id 306, tenant 144) the response had no matching `validUntil`,
so the app correctly reported "No medicine finish dates found from the clinic yet." rather
than silently doing nothing or crashing — confirmed via `sqlite3` on a pulled copy of
`wellness_db` that `validUntilAt` stayed `NULL` for that row, matching the message. The
"happy path" (a prescription whose `my-prescriptions` entry *does* have `validUntil`) is
still only covered by code review + the manual `existing.copy(validUntilAt = ...)` /
`reminder.validUntilAt ?: reminder.endAt` logic, not a live device run — try this against a
prescription/tenant whose backend data actually sets `validUntil` when one is available.

---

## Session 19 — "My Products / Medicines" refill-request status screen (2026-08-28)

Scope: Android-only, read-only display of `GET .../portal/prescription-requests` results.
Explicitly no POST/refill-submission flow (none exists on the backend; not to be invented) —
this is purely "show the patient what refill/prescription requests already exist and their
status," matching the client checklist's status-display requirement without the submission UI.

New feature-complete vertical slice, following the same layered pattern as Treatment
Plans/Consent Forms (no Room cache — this is a live status list, not offline content):
`PrescriptionRequestDto`/`RequestedDrugDto`/`PrescriptionRequestPrescriptionDto`/
`PrescriptionRequestDrugDto` (`HealthDtos.kt` — deliberately minimal, same reasoning as
`MyPrescriptionsResponseDto`: real drug records mix Int/`""` for `drugId` across entries, so
unused fields are simply not modeled) → `PrescriptionRequestDto.toDomain()` (`HealthMappers.kt`)
→ `PrescriptionRequest` domain model with a `drugNames` fallback property (requested drugs for
a partial refill, else the original prescription's drugs for a full-prescription request) and
a `String.toRefillStatusLabel()` mapper (PENDING→Pending, ACCEPTED→Approved, REJECTED→Rejected,
COMPLETED→Completed) → `PrescriptionRequestRepository`/`Impl` → `GetPrescriptionRequestsUseCase`
(explicit 401/403 branches, per the brief) → `PrescriptionRequestsViewModel` (loads on `init`,
`Refresh` event, pull-to-refresh) → `PrescriptionRequestsScreen` (loading/error/empty/list
states; each card shows drug names, doctor, status chip, full-vs-partial label, requested date,
requested duration, patient note, and reviewer/review-date/review-note when present). Wired
into the Home dashboard's Clinical section as a new "My Products / Medicines" tile (→
`Screen.PrescriptionRequests`) alongside Prescriptions/Treatment Plans/Consent Forms.
`StatusChip` (shared component) extended with approved/accepted/rejected color buckets so this
screen doesn't fall back to the generic gray for every status. Unit tests: DTO→domain mapping
(partial refill, full-prescription fallback, null prescription/requestedDrugs), status-label
mapping, and UseCase error branches (401/403/generic HTTP/IOException) — all passing.

### 🔴 Endpoint not reachable on this app's configured backend — blocked, not a client bug

The exact path took real investigation. The user-supplied sample ("GET
/wellness/portal/prescription-requests") is *not* a literal URL — probed against the app's
actual `BuildConfig.BASE_URL` host (`https://globuscrm.globussoft.com/api/wellness/` — **not**
`crm.globusdemos.com`, despite that being CLAUDE.md's documented "Production" host; see
`app/build.gradle.kts`, all build types) with a real device JWT:

| Path tried (on globuscrm.globussoft.com) | Result |
|---|---|
| `/api/wellness/portal/prescription-requests` (the literal path, base-relative) | 404 `API_ROUTE_NOT_FOUND` (clean API 404, route genuinely unregistered) |
| `/wellness/portal/prescription-requests` (host root, no `/api`) | 200 `text/html` — the SPA's `index.html` catch-all, not the API |
| `/api/portal/prescription-requests`, `/api/wellness/prescription-requests`, and 6 other variants | All 404 `API_ROUTE_NOT_FOUND` with real auth (their unauthenticated 401s were a red herring — those prefixes gate auth before route matching, so 401 there doesn't mean the route exists) |

The literal path turned out to be correct — just not on this host. The same path against
`https://crm.globusdemos.com/api/wellness/portal/prescription-requests` (CLAUDE.md's
documented production host) returns `401 {"error":"Invalid or expired portal token"}` — a
token-*validation* rejection, not a routing 404, meaning the route **is** registered there;
the device's `globuscrm.globussoft.com`-issued token simply isn't valid on that separate host.

Implemented against `portal/prescription-requests` (relative to `WellnessApiService`'s base
URL) — correct wherever `BASE_URL` actually points at a deployment with this route.

### ✅ Confirmed live end-to-end (2026-08-28, later same session)

At the user's request, `app/build.gradle.kts`'s **debug** `BASE_URL` was pointed at
`https://crm.globusdemos.com/api/wellness/` (release/defaultConfig left untouched — see the
comment left at that call site explaining why and how to revert). This invalidated the
device's cached session (issued for `globuscrm.globussoft.com`), so `ganeshsharmayoyo@gmail.com`
logged in fresh against the new host (tenant "Dr. Enhance Wellness") — `POST /api/auth/login`
200. Tapping "My Products / Medicines" then hit
`GET https://crm.globusdemos.com/api/wellness/portal/prescription-requests` → **200**, parsed
without error, and rendered the correct **empty state** ("No medicine or refill requests
found") — this account just has no requests. This confirms: the path is exactly right, the
empty-body defensive parsing works against a real empty response, and the full pipeline
renders correctly with no crash.

**Still not visually confirmed**: a populated list actually rendering card content (drug
names, status chip, dates, reviewer info) against live data — this account has zero requests.
The original sample data's account (patientId 2965, "Mohit Das") is the one with real
records, but no credentials for it were available this session. The mapping logic for that
exact JSON shape is covered by passing unit tests (`HealthMappersTest`), so this is a
low-risk gap, but a real visual check is worth doing if that account's credentials turn up.

Also confirmed by the same live call: the backend's undocumented behavior of sending an
**empty body** (not `[]`) when a patient has no requests, which crashes Moshi's strict parser
at the JSON root (`JsonEncodingException at path $`) if parsed via a typed Retrofit return —
worked around by having `getPrescriptionRequests()` return the raw `ResponseBody` and parsing
defensively in `PrescriptionRequestRepositoryImpl` (blank body → `emptyList()` before handing
anything to Moshi). This was discovered against `my-prescriptions` in session 18 too, so it's
evidently a real, recurring backend quirk on this API rather than a one-off — worth flagging
to the backend team rather than assuming future endpoints will send `[]`.

### Follow-up same session: real prescription data appeared, session 18's "Request Meds" retested too

Partway through, a real prescription showed up on the logged-in account (a different account
than the one used above — session switched to `ganeshsharmayoyo@gmail.com`'s Home dashboard
showing "Devanjon..." mid-session, apparently a teammate logging into the same physical test
device with an account that has real data; not investigated further since it didn't block
testing). `GET portal/prescription-requests` is still empty for this prescription specifically
(no refill *request* exists for it — expected, distinct from the prescription itself existing)
— confirmed correct via the same graceful empty state, not a bug.

The regular Prescriptions screen, however, now shows a real prescription ("Age Lock (Luxury)",
Dr. Sanju Ved, 2 medications) — used it to retest session 18's "Request Meds" button and the
reminder toggle end-to-end against real live data for the first time:
- **"Request Meds"** → `GET my-prescriptions` 200, reported "No medicine finish dates found
  from the clinic yet." (this prescription's backend record has no `validUntil` either —
  consistent, correct handling, not a regression).
- **Reminder toggle** off → "Medication reminders disabled." → on → "Medication and refill
  reminders enabled." Pulled `wellness_db` via `run-as`/`sqlite3` and confirmed the
  `prescription_reminders` row for prescriptionId 504 has `drugsJson` correctly capturing
  *two* drugs with different dosage/frequency/duration each (`Azelia Biotin And Collagen`:
  28.0/3-per-day/60 days; `Aquahance Night Repair Serum`: 45.0/5-per-day/7 days) — the
  multi-drug, differing-frequency parsing path (untested live before now) works correctly.
  `dumpsys alarm` pending count for the package: 337 (spanning this prescription plus a
  stale reminder row left over from earlier session-18 testing on a different account/prescription — harmless, same local Room cache, not account-scoped).

---

## Session 20 — Real "Request a renewal" submission flow (2026-08-28)

The client checklist's "Request Refill button... submit refill request to clinic" — explicitly
out of scope in session 19 pending backend confirmation — turned out to be a real, already-live
feature: the web portal (`crm.globusdemos.com/wellness/my-prescriptions`) has a working
"Request a renewal" flow. Reverse-engineered it by fetching the portal's lazy-loaded
`PrescriptionRenewalComposer-*.js` chunk directly (`curl` + `grep`) rather than guessing:

- **Same path as the read endpoint, different verb**: `POST portal/prescription-requests`
  (not a new route). Body: `{ prescriptionId, medicines?, durationDays?, notes? }` — `medicines`
  (array of drug name strings) is **omitted entirely**, not sent as `null`/`[]`, when the
  patient wants the whole prescription renewed; only present for a partial pick-specific-drugs
  request. Moshi's default `JsonWriter` already skips null fields (no `.serializeNulls()` call
  in `NetworkModule`), so a straightforward nullable-field DTO reproduces this automatically.
- **A companion hook the web app uses to gate its own UI**: fetches the same GET list and keeps
  a `prescriptionId → request` map filtered to `status ∈ {PENDING, ACCEPTED}` ("open") — used to
  hide the renewal button and show a pending badge instead. Mirrored exactly.

Implementation: `SubmitPrescriptionRequestDto` + `WellnessApiService.submitPrescriptionRequest`
(`HealthDtos.kt` / `WellnessApiService.kt`), `PrescriptionRequestRepository.submitRenewalRequest`
+ `SubmitPrescriptionRenewalUseCase` (401/403 handling matching the read UseCase),
`PrescriptionRequest.isOpen` (mirrors the web's PENDING/ACCEPTED set). **Repurposed session 18's
global "Request Meds" button** on `PrescriptionsScreen` into a **per-prescription** "Request a
renewal" action (matching the real feature's actual UX — the web flow is scoped to one
prescription, not a bulk action) — replaced by a "Renewal pending" chip when
`openRenewalPrescriptionIds` already has an open request for that card. New `RenewalRequestDialog`
(AlertDialog): "Renew the complete prescription" checkbox (default on) → per-drug checkboxes
when off (with the same "pick at least one, or ask for the whole prescription" validation the
web has) → optional duration-days and notes fields → Send request / Cancel.

**Note on session 18's old "Request Meds" behavior**: `PrescriptionReminderRepository.requestMeds()`
(the `GET my-prescriptions` → `validUntilAt` refresh for depletion reminders) is left intact in
the codebase but **no longer has a UI trigger** — the button that called it now does something
else entirely. If that validUntil-refresh capability is still wanted, it needs a new trigger
(the code path itself still works, per session 18/19's testing).

### ✅ Confirmed live — read/gating side fully round-tripped through real data

`PrescriptionsViewModel` now loads open requests via `GetPrescriptionRequestsUseCase` alongside
prescriptions. On-device (same `crm.globusdemos.com` account, prescription #504 "Age Lock
(Luxury)"), the Prescriptions screen correctly showed a **"Renewal pending"** chip instead of
the request button — matching the user's own web-portal screenshot exactly — and "My Products /
Medicines" rendered that same request's full detail correctly: both drug names, **Pending**
status chip, doctor, "Full prescription refill" label, request date, "Requested duration: 30
days", and the patient's actual note ("ok"). Every mapped field checks out against a real,
independently-created backend record (this request was submitted through the *web* portal, not
by this session — the Android app only had to read and gate on it correctly, which it did).

**Not yet exercised live: the POST itself.** This account's only prescription already has an
open request, so the "Request a renewal" button is (correctly) hidden and the dialog/submission
path couldn't be triggered end-to-end this session. The POST body construction is a direct,
verified mirror of the reverse-engineered web bundle's own logic, and unit tests cover the
full/partial payload shapes (`PrescriptionsViewModelTest`), but confirm with a real submission
once a prescription without an open request is available — ideally also checking what the
backend's actual success-response body looks like (currently unread; only `isSuccessful` is
checked).

✅ RESOLVED 2026-12-03 — fixed by commit 30a773c; full suite is 250 tests, 0 failures. (Original note follows.)
🔴 4 pre-existing, unrelated unit tests now fail (`BackendImageUrlResolverTest`,
`CatalogMappersTest`, `GiftCardMapperTest`) — they hardcode `globuscrm.globussoft.com` as the
expected resolved image host, which no longer matches after the debug `BASE_URL` was pointed at
`crm.globusdemos.com` for this testing session. Not touched — they'll pass again once `BASE_URL`
reverts, and rewriting them to be host-agnostic is a separate, judgment-call task.

---

## Session 15 — Live Device Test Results (2026-06-04)

Device: Redmi 2406ERN9CI, Android 16 | Build: debug APK (crm-staging.globusdemos.com, tenant=testing)
Test account: qatest@robot-mail.com | patientId=609 | tenantId=2

### Bugs found and fixed during session 15 live test

| # | Bug | Fix |
|---|-----|-----|
| 1 | **PrescriptionDto.drugs crash** — `drugs: List<DrugDto>` crashed at runtime because backend returns drugs as JSON-encoded string `"[{...}]"`, not an array | Changed `drugs: String` in DTO, added nested `PrescriptionVisitDto`/`PrescriptionDoctorDto`, parse drugs via `org.json.JSONArray` in mapper |
| 2 | **Loyalty chip dead tap** — `DashboardNavEvent.ToLoyalty` and `DashboardUiEvent.NavigateToLoyalty` missing; chip had hardcoded `onClick = {}` | Added missing event + nav event, wired `onLoyaltyClick` in ViewModel, DashboardScreen, and NavGraph |
| 3 | **Treatment Plans / Consent Forms unreachable** — `composable()` entries had no `deepLinks` so couldn't be tested | Added `wellnesspatient://screen/treatment_plans` and `wellnesspatient://screen/consent_forms` deep links |

### Session 16 — Display bug fixes (2026-06-04)

All 4 cosmetic issues fixed and verified on device:

| # | Fix | Files changed | Verified |
|---|-----|---------------|---------|
| 1 | Profile DOB: `1991-02-02T00:00:00.000Z` → `2 Feb 1991` | `ProfileScreen.kt` — added `DateUtil.toDisplayDate()` | ✅ |
| 2 | Profile Gender: `F` → `Female` | `ProfileScreen.kt` — `when(gender.uppercase())` expansion | ✅ |
| 3 | Wallet balance/txn: `₹500.00` → `5.00 USD` | `CurrencyUtil.kt` — new `formatPaise(Double)` overload; `WalletScreen.kt` — pass `currency` to row | ✅ |
| 4 | Dashboard Loyalty chip: `—` → `3196 pts` | `DashboardRepositoryImpl.kt` — parallel `getLoyalty()` call; `DashboardScreen.kt` — `loyaltyPoints` wired to StatRow | ✅ |

**RBAC status (re-tested 2026-06-04):** `GET /portal/products` still returns **403** for patientId=609. The `products.read` permission is not assigned to this test patient on the staging backend. Book Appointment step 1 (services grid) will show an error screen for this account until the backend grants the permission.

### Display issues (non-crash, cosmetic)

| # | Issue | Status |
|---|-------|--------|
| All 4 session-15 cosmetic issues | Fixed in session 16 | ✅ |

### Screen test results (session 15)

| Screen | Result | Notes |
|--------|--------|-------|
| Splash + notification permission | ✅ Pass | Teal logo, "Wellness", spinner, permission dialog |
| Login screen | ✅ Pass | Email/password fields, Sign In button |
| Login → Dashboard | ✅ Pass | JWT stored, dashboard loads with Maria's data |
| Dashboard | ✅ Pass | Greeting, next appointment (5 Jun), wallet/members chips, quick actions |
| Notifications | ✅ Pass | "No notifications yet" empty state |
| Prescriptions | ✅ Pass (after fix) | 4 prescriptions, service+doctor+date+drug count displayed |
| Prescription PDF | ✅ Pass | PdfRenderer renders prescription #100 correctly |
| Wallet | ✅ Pass | ₹500.00 balance, 1 gift card transaction |
| Memberships | ✅ Pass | Diamond Package, Active, valid until 3 Jun 2027 |
| Loyalty | ✅ Pass (after fix) | 3196 pts, earned-this-month chip, 4 transaction rows |
| Gift Cards | ✅ Pass | Fever Care Gift Card, ₹900.00 / worth ₹1000.00 |
| Profile | ✅ Pass | Name, phone, email, dob (raw), gender (raw), DSAR, logout |
| My Appointments — Upcoming | ✅ Pass | "No upcoming appointments" (expected; 0 from /portal/appointments) |
| My Appointments — Past | ✅ Pass | "No past appointments" |
| Visit History | ✅ Pass | 6 visits grouped by June 2026 with service, doctor, amount |
| Book Appointment | ⚠️ Backend | 403 PORTAL_RBAC_DENIED on /portal/products (products.read not assigned) |
| Treatment Plans | ✅ Pass | 2 plans, progress bars, Active badges (via deep link) |
| Consent Forms | ✅ Pass | 3 forms with PDF icons (via deep link) |
| Consent Form PDF | ✅ Pass | PdfRenderer renders consent form with patient signature |
| Token persistence (relaunch) | ✅ Pass | Stored JWT → skip login on relaunch |

## Session 9 — Live Device Test Results (2026-06-04)

Device: Redmi 2406ERN9CI, Android 16 | Build: debug APK (staging backend)

### Bugs found and fixed during live test

| # | Bug | Fix |
|---|-----|-----|
| 1 | **ProfileDto crash** — `phone: String` (non-null) threw `JsonDataException` when backend returned `null` phone for email-registered patient | Made `phone: String?` nullable in `ProfileDto`, `Profile` domain model, and added null guard in `ProfileScreen` |
| 2 | **Missing Visit History button** — `NavigateToHistory` nav event wired in ViewModel but no UI element triggered it in `MyAppointmentsScreen` | Added `Icons.Default.History` `IconButton` to `MyAppointmentsScreen` TopAppBar |

### Backend issue (not app bug)
- `GET /portal/products` → `403 PORTAL_RBAC_DENIED: requires products.read` for newly registered patients — backend does not assign `products.read` RBAC permission on registration. Book Appointment step 1 shows error+retry (correct error handling). Fix needed on backend.

### Screen test results

| Screen | Result | Notes |
|--------|--------|-------|
| Splash → Login redirect | ✅ Pass | No stored token → Login shown |
| Login screen render | ✅ Pass | Teal button, cream bg, email/password fields |
| Login error handling | ✅ Pass | "Invalid email or password" shown correctly |
| Register screen | ✅ Pass | 4-field form, navigation from Sign up link |
| Registration → Dashboard | ✅ Pass | Full flow successful |
| Dashboard | ✅ Pass | Greeting, wallet/members/loyalty chips, quick actions |
| Token persistence (relaunch) | ✅ Pass | Stored JWT → skip login on relaunch |
| Book Appointment | ⚠️ Backend | 403 RBAC on `/portal/products` — error UI correct |
| Wallet | ✅ Pass | ₹0.00 balance, "No transactions yet", gift card icon |
| Gift Cards storefront | ✅ Pass | "Fever Care Gift Card" card rendered |
| Gift Cards purchase sheet | ✅ Pass | ModalBottomSheet with value/price/validity + Pay CTA |
| Prescriptions | ✅ Pass | "No prescriptions found" empty state |
| Memberships | ✅ Pass | "No memberships found", "Browse Plans" CTA |
| Profile | ✅ Pass (after fix) | Name, email; phone hidden when null |
| Notifications | ✅ Pass | Bell icon empty state |
| My Appointments | ✅ Pass | Upcoming/Past tabs, FAB |
| Visit History | ✅ Pass (after fix) | "No visits yet" empty state |
| Logout | ✅ Pass | Clears session, returns to Login |

## Legend
✅ Done &nbsp; 🔄 In Progress &nbsp; ⬜ Not started &nbsp; 🔴 Blocked (reason inline)

---

## Backend Gap Endpoints
*Re-audited against CRM backend on 2026-06-04 (session 7 — cross-checked with backend/frontend team + direct wellness.js code review)*

### ✅ Confirmed working patient-portal endpoints

| Endpoint | Notes |
|----------|-------|
| `GET /public/tenant/:slug` | Tenant branding |
| `POST /api/auth/login` | Email + password → CUSTOMER JWT |
| `POST /api/auth/customer/register` | Patient registration |
| `GET /portal/me` | Profile read |
| `GET /portal/me/permissions` | Portal permission set |
| `GET /portal/visits` | Visit history (supports `?upcoming=true`) |
| `GET /portal/prescriptions` | Prescription list |
| `GET /portal/prescriptions/:id/pdf` | Prescription PDF download |
| `POST /portal/export` | DSAR data export |
| `GET /portal/appointments` | My appointments — `?bucket=upcoming\|past\|all` (default upcoming) |
| `POST /portal/appointments/book` | Book appointment |
| `POST /portal/appointments/:id/cancel` | Cancel appointment |
| `PATCH /portal/appointments/:id/reschedule` | Reschedule appointment |
| `GET /portal/products` | Patient-facing product/service catalogue (excludes Consumption type). Requires portal permission `products.read`. |
| `GET /portal/product-categories` | Product categories. Requires portal permission `products.read`. |
| `GET /giftcards/storefront` | Gift card catalogue |
| `POST /giftcards/:id/purchase/order` | Initiate gift card purchase |
| `POST /giftcards/:id/purchase/confirm` | Confirm gift card purchase |

> **Appointment URL fix (session 7):** `WellnessApiService.kt` previously called wrong staff-scoped paths (`appointments/book`, `appointments/my`, `appointments/:id/cancel`). Now corrected to portal paths above. `AppointmentListResponseDto` wrapper added to reflect `{ bucket, count, appointments }` envelope.

> **Services → Products:** The `GET /services` and `GET /locations` staff routes are no longer used by the patient app. The patient-facing equivalent is `GET /portal/products` (and `GET /portal/product-categories`). The booking body (`POST /portal/appointments/book`) takes `serviceId` (maps to a product id), not a location. Location selection step removed from booking flow.

> **Slot picker:** `GET /portal/slots` does not exist and is not planned. The booking flow uses a date + time picker directly; the server returns `DOCTOR_UNAVAILABLE` / `SLOT_TAKEN` if the chosen slot is invalid.

### ✅ All features confirmed working — live staging API test 2026-06-04

Test account: `mohitreddy@gimpmail.com` · patientId=608 · tenantId=1 · slug=`enhanced-wellness`

| Endpoint | Auth | HTTP | Notes |
|----------|------|------|-------|
| `GET /portal/me` | verifyPatientToken | 200 | Patient profile: id (patientId!), name, phone, email, dob, gender |
| `GET /portal/appointments` | verifyPatientToken | 200 | `{bucket, count, appointments[]}` |
| `POST /portal/appointments/book` | verifyPatientToken | — | Confirmed route exists |
| `POST /portal/appointments/:id/cancel` | verifyPatientToken | — | Confirmed route exists |
| `PATCH /portal/appointments/:id/reschedule` | verifyPatientToken | — | Confirmed route exists |
| `GET /portal/products` | verifyPatientToken + products.read | 200 | Returns `[]` if no products configured |
| `GET /portal/product-categories` | verifyPatientToken + products.read | 200 | Category list with images/colors |
| `GET /portal/prescriptions` | verifyPatientToken | — | Confirmed route exists |
| `GET /portal/prescriptions/:id/pdf` | verifyPatientToken | — | Confirmed route exists |
| `GET /appointments/my-memberships` | verifyToken (CUSTOMER JWT) | 200 | Patient's own memberships: `{id, planId, planName, planDurationDays, startDate, endDate, status, balance[]}` |
| `GET /membership-plans` | verifyToken (CUSTOMER JWT) | 200 | Full plan catalog with `entitlements` JSON string |
| `GET /patients/{patientId}/wallet` | verifyToken (CUSTOMER JWT) | 200 | `{patient, wallet:{balance,currency}, transactions[]}` — wallet-only txns |
| `GET /my-transactions` | verifyToken (CUSTOMER JWT) | 200 | Unified timeline; `summary.walletBalance=2000` confirmed |
| `GET /loyalty/{patientId}` | verifyToken (CUSTOMER JWT) | 200 | `{patient, balance, earnedThisMonth, transactions[]}` — **needs patientId from portal/me** |
| `GET /patients/{patientId}/treatment-plans` | verifyToken (CUSTOMER JWT) | 200 | `[{id, name, totalSessions, completedSessions, startedAt, status, totalPrice, service:{name,category}}]` |
| `GET /patients/{patientId}/consents` | verifyToken (CUSTOMER JWT) | 200 | `[{id, templateName, signedAt, hasPdfBlob, service:{}}]` |
| `GET /consents/{id}/pdf` | verifyToken (CUSTOMER JWT) | 200 | PDF bytes |
| `PUT /api/auth/me` | verifyToken (CUSTOMER JWT) | — | Updates name, email, password — **not** dob/gender/phone |
| `GET /api/auth/me` | verifyToken (CUSTOMER JWT) | 200 | User-layer: name, email, role, profilePicture |
| `GET /giftcards/storefront` | unguarded | — | Confirmed |
| `POST /giftcards/:id/purchase/order` | unguarded | — | Confirmed |
| `POST /giftcards/:id/purchase/confirm` | unguarded | — | Confirmed |

### 🔴 One remaining gap — Android FCM push registration

| Endpoint | Blocks | Notes |
|----------|--------|-------|
| `POST /portal/me/fcm-token` | Phase 9 FCM | `push.js` accepts only **Web Push (VAPID)** subscriptions `{endpoint, p256dh, auth}`. No Android device token (FCM) support anywhere in the backend. Needs a new endpoint. |
| `DELETE /portal/me/fcm-token` | Phase 9 FCM | Same |

### ⚠️ Security flag — loyalty/{patientId} not ownership-scoped
`GET /loyalty/{patientId}` accepts any integer patientId. Verified that `loyalty/1` returns a DIFFERENT patient's (Shashank bankar's) data to our CUSTOMER JWT holder. Backend must add ownership check: `req.user.userId → Patient.userId === patientId`. The Android app only ever calls this with `EncryptedPrefsManager.getPatientId()` (never user-supplied), so the app is safe, but the backend has a data leak for malicious clients.

### ⚠️ Profile edit scope — dob/gender/phone cannot be updated
`PUT /api/auth/me` updates User-row fields only. Patient-row fields (dob, gender, phone) have no update endpoint. Profile edit screen will support name + email + password only.

### ⚠️ Permission note — portal/products
Requires portal permission `products.read`. Confirm with backend that this is in the default permission set for new patient registrations.

### patientId storage strategy
`GET /portal/me` returns `response.id` which is the **patientId** (not the userId from JWT). This is different from `userId` (44) vs `patientId` (608) in the staging test. `AuthRepositoryImpl` now calls `portal/me` after login and caches patientId in `EncryptedPrefsManager`. All routes using `patients/{patientId}/` must read from `encryptedPrefs.getPatientId()`.

---

## Phase 0 — Bootstrap
✅ Phase 0 complete — 2026-06-03

| Task | Status |
|------|--------|
| Android project created (Empty Compose Activity) | ✅ |
| Package name set: `com.globussoft.wellness.patient` | ✅ |
| `gradle/libs.versions.toml` populated with all libraries | ✅ |
| `app/build.gradle.kts`: minSdk 26, compileSdk 35, Compose + KSP + Hilt + Firebase enabled | ✅ |
| `BuildConfig.BASE_URL` + `BuildConfig.TENANT_SLUG` fields added (debug + release flavors) | ✅ |
| `res/xml/network_security_config.xml` created + referenced in Manifest | ✅ |
| `AndroidManifest.xml` updated (permissions, FCM, FileProvider, deep-links) | ✅ |
| `root/build.gradle.kts` updated with all plugin aliases | ✅ |
| `settings.gradle.kts` updated with JitPack for Razorpay | ✅ |
| Old `com.crm.wellness` template files deleted | ✅ |
| `google-services.json` added (Firebase project created) | 🔴 MANUAL — requires Firebase Console; cannot be auto-generated. App compiles but FCM won't work. |
| `CLAUDE.md` placed at repo root | ✅ |
| `STATUS.md` placed at repo root | ✅ |

---

## Phase 1 — Core Module
✅ Phase 1 complete — 2026-06-03

### core/util/
| File | Status |
|------|--------|
| `Result.kt` | ✅ |
| `DateUtil.kt` | ✅ |
| `CurrencyUtil.kt` | ✅ |
| `PhoneUtil.kt` | ✅ |
| `Extensions.kt` | ✅ |

### core/network/
| File | Status |
|------|--------|
| `WellnessApiService.kt` (all endpoints) | ✅ |
| `AuthInterceptor.kt` | ✅ |
| `TokenManager.kt` | ✅ |

### core/storage/
| File | Status |
|------|--------|
| `DataStoreManager.kt` | ✅ |
| `EncryptedPrefsManager.kt` | ✅ |

### core/di/
| File | Status |
|------|--------|
| `AppModule.kt` (DataStore + EncryptedSharedPreferences) | ✅ |
| `NetworkModule.kt` (OkHttp, Retrofit, Moshi, WellnessApiService) | ✅ |
| `DatabaseModule.kt` (Room, 4 DAOs) | ✅ |
| `RepositoryModule.kt` (empty @Module, @Binds added per feature) | ✅ |

### core/navigation/
| File | Status |
|------|--------|
| `Screen.kt` | ✅ |
| `NavGraph.kt` (stub routes for all 17 screens) | ✅ |
| `DeepLinkHandler.kt` | ✅ |

### core/theme/
| File | Status |
|------|--------|
| `Color.kt` | ✅ |
| `Typography.kt` (Playfair Display via Google Fonts downloadable) | ✅ |
| `Shape.kt` | ✅ |
| `WellnessTheme.kt` | ✅ |
| Playfair Display font XML files (5 variants, Google Fonts provider) | ✅ |
| `res/values/font_certs.xml` (Google Fonts certificate arrays) | ✅ |

### core/fcm/ (Phase 9 stubs)
| File | Status |
|------|--------|
| `WellnessFcmService.kt` (stub — full impl Phase 9) | ✅ |
| `FcmHelper.kt` (stub — full impl Phase 9) | ✅ |

### core/database/
| File | Status |
|------|--------|
| `AppDatabase.kt` (Room v1, 4 entities, fallbackToDestructiveMigration) | ✅ |

### app/
| File | Status |
|------|--------|
| `WellnessPatientApp.kt` (@HiltAndroidApp) | ✅ |
| `MainActivity.kt` (NavHost + 4 notification channels + edge-to-edge) | ✅ |

### Database Entities + DAOs
| File | Status |
|------|--------|
| `CachedVisit` entity | ✅ |
| `VisitDao` | ✅ |
| `CachedPrescription` entity | ✅ |
| `PrescriptionDao` | ✅ |
| `CachedMembership` entity | ✅ |
| `MembershipDao` | ✅ |
| `CachedNotification` entity | ✅ |
| `NotificationDao` | ✅ |

### Feature DTO Stubs (data layer foundations)
| Feature | File | Status |
|---------|------|--------|
| auth | `AuthDtos.kt` (LoginRequest, LoginResponse, RegisterRequest, RegisterResponse, TenantBranding) | ✅ |
| booking | `BookingDtos.kt` (Visit, Service, Location, Slot, Appointment, Book, Cancel) | ✅ |
| health | `HealthDtos.kt` (Prescription, Drug) | ✅ |
| membership | `MembershipDtos.kt` (Membership, MembershipPlan, Credits, History) | ✅ |
| profile | `ProfileDtos.kt` (Profile, UpdateProfile, DsarExport) | ✅ |
| wallet | `WalletDtos.kt` (Wallet, Transaction, GiftCard, GiftCardOrder, GiftCardConfirm, FcmToken) | ✅ |

---

## Phase 2 — Auth Feature
✅ Phase 2 complete — 2026-06-03

### Data layer
| File | Status |
|------|--------|
| `feature/auth/domain/model/TenantBranding.kt` | ✅ |
| `feature/auth/domain/model/Patient.kt` | ✅ |
| `feature/auth/data/mapper/AuthMappers.kt` (toDomain, toPatient) | ✅ |
| `feature/auth/domain/repository/AuthRepository.kt` (interface) | ✅ |
| `feature/auth/data/repository/AuthRepositoryImpl.kt` | ✅ |
| `core/di/RepositoryModule.kt` updated with @Binds for AuthRepository | ✅ |

### Domain layer — UseCases + tests
| File | Status |
|------|--------|
| `GetTenantBrandingUseCase.kt` + test (3 cases) | ✅ |
| `CheckAuthStatusUseCase.kt` + test (3 cases) | ✅ |
| `LoginUseCase.kt` + test (4 cases) | ✅ |
| `RegisterPatientUseCase.kt` + test (4 cases) | ✅ — fully functional via `POST /api/auth/customer/register` |
| `LogoutUseCase.kt` + test (2 cases) | ✅ |
| ~~RequestOtpUseCase~~ / ~~VerifyOtpUseCase~~ | 🗑 Deleted — replaced by LoginUseCase |

### Presentation layer
| File | Status |
|------|--------|
| `presentation/state/SplashState.kt` | ✅ |
| `presentation/state/LoginState.kt` | ✅ |
| `presentation/state/RegisterState.kt` (email + password + confirmPassword) | ✅ |
| `presentation/viewmodel/SplashViewModel.kt` (saves tenantId to DataStore, emits NavigateToLogin) | ✅ |
| `presentation/viewmodel/LoginViewModel.kt` | ✅ |
| `presentation/viewmodel/RegisterViewModel.kt` (fully functional) | ✅ |
| `presentation/screen/SplashScreen.kt` | ✅ |
| `presentation/screen/LoginScreen.kt` (email + password, show/hide toggle, Sign up link) | ✅ |
| `presentation/screen/RegisterScreen.kt` (name + email + password + confirm, Sign in link) | ✅ |
| ~~PhoneEntryState~~ / ~~OtpVerifyState~~ / ~~PhoneEntryViewModel~~ / ~~OtpVerifyViewModel~~ / ~~PhoneEntryScreen~~ / ~~OtpVerifyScreen~~ | 🗑 Deleted |
| `core/navigation/Screen.kt` — PhoneEntry/OtpVerify removed, Login added | ✅ |
| `core/navigation/NavGraph.kt` — Splash → Login → Dashboard; Register ↔ Login | ✅ |
| `core/navigation/DeepLinkHandler.kt` — updated phone_entry → login | ✅ |

### Build verification (session 4)
| Check | Status |
|-------|--------|
| `./gradlew assembleDebug` | ✅ BUILD SUCCESSFUL |
| `./gradlew test` | ✅ 0 failures, 0 errors |

### Device verification (session 5 — live ADB test)
| Test | Result |
|------|--------|
| Splash screen renders (brand color, logo, clinic name) | ✅ |
| Splash → Login navigation (token absent) | ✅ |
| Login screen: fields, show/hide toggle, Sign In, Sign up link | ✅ |
| Successful login → Dashboard (blank Phase 3 stub) | ✅ POST /api/auth/login → 200 OK, 415ms |
| Token persistence: restart → goes to Dashboard (skips login) | ✅ |
| Wrong password → "Invalid email or password" in red | ✅ 401 handled correctly |
| Sign up link → Register screen | ✅ |
| Register screen: name/email/password/confirm/button/sign-in link | ✅ |
| Register "Sign in" → popBackStack to Login | ✅ |
| Register empty submit → "Full name is required" validation | ✅ |

### Session 5 bug fixes
| Fix | Status |
|-----|--------|
| `TENANT_SLUG` changed from `"default"` to `"testing"` in debug build | ✅ |
| `SentryInitProvider` crash fixed: `io.sentry.dsn=""` added to manifest | ✅ |
| `TenantBrandingDto` wrapper added (`TenantBrandingResponseDto`) — API returns `{ "tenant": {...} }` not flat object | ✅ |

---

## Phase 3 — Dashboard Feature
✅ Phase 3 complete — 2026-06-04

| File | Status |
|------|--------|
| `feature/dashboard/domain/model/Dashboard.kt` (Dashboard + UpcomingVisit) | ✅ |
| `feature/dashboard/domain/repository/DashboardRepository.kt` | ✅ |
| `feature/dashboard/data/repository/DashboardRepositoryImpl.kt` (parallel async; graceful degradation for blocked endpoints) | ✅ |
| `feature/dashboard/domain/usecase/GetDashboardUseCase.kt` | ✅ |
| `feature/dashboard/domain/usecase/GetDashboardUseCaseTest.kt` (4 cases, 4/4 passing) | ✅ |
| `feature/dashboard/presentation/state/DashboardState.kt` (UiState + UiEvent) | ✅ |
| `feature/dashboard/presentation/viewmodel/DashboardViewModel.kt` (DashboardNavEvent, Logout via LogoutUseCase) | ✅ |
| `feature/dashboard/presentation/screen/DashboardScreen.kt` (greeting, next-visit card, 3 stat chips, 4 quick-actions) | ✅ |
| `core/di/RepositoryModule.kt` — @Binds for DashboardRepository | ✅ |
| `core/navigation/NavGraph.kt` — DashboardScreen wired with all nav events | ✅ |
| `./gradlew assembleDebug` | ✅ BUILD SUCCESSFUL |
| `./gradlew test` (GetDashboardUseCaseTest: 4/4) | ✅ 0 failures |

### Phase 3 backend status
| Endpoint | Status |
|----------|--------|
| `GET /portal/visits?upcoming=true` | ✅ WORKING — next-visit card populated |
| `GET /portal/me/wallet` | 🔴 BLOCKED — wallet chip shows "—" until backend wired |
| `GET /portal/me/memberships` | 🔴 BLOCKED — membership chip shows "0" until backend wired |

---

## Phase 4 — Booking Feature
✅ Phase 4 complete — 2026-06-04

### Data layer
| File | Status |
|------|--------|
| `WellnessApiService.kt` — all booking endpoints wired | ✅ |
| `BookingDtos.kt` — `AppointmentListResponseDto`, `RescheduleAppointmentDto`, `ProductDto`, `ProductCategoryDto` | ✅ |
| `feature/booking/data/mapper/BookingMappers.kt` | ✅ |
| `feature/booking/domain/model/Appointment.kt` (Appointment, Visit, Product, ProductCategory) | ✅ |
| `feature/booking/domain/repository/AppointmentRepository.kt` | ✅ |
| `feature/booking/data/repository/AppointmentRepositoryImpl.kt` | ✅ |

### Domain layer
| File | Status |
|------|--------|
| `GetMyAppointmentsUseCase.kt` + test (4 cases) | ✅ |
| `BookAppointmentUseCase.kt` + test (4 cases) | ✅ |
| `CancelAppointmentUseCase.kt` | ✅ |
| `RescheduleAppointmentUseCase.kt` | ✅ |
| `GetPortalProductsUseCase.kt` | ✅ |
| `GetVisitHistoryUseCase.kt` + test (4 cases) | ✅ |

### Presentation layer
| File | Status |
|------|--------|
| `presentation/state/BookingState.kt` (MyAppointments + BookAppointment + VisitHistory) | ✅ |
| `BookAppointmentViewModel.kt` + `BookAppointmentScreen.kt` (3-step: product → date+time → reason) | ✅ |
| `MyAppointmentsViewModel.kt` + `MyAppointmentsScreen.kt` (upcoming/past tabs, cancel) | ✅ |
| `VisitHistoryViewModel.kt` + `VisitHistoryScreen.kt` (grouped by month, detail bottom sheet) | ✅ |
| NavGraph wired for BookAppointment, MyAppointments, VisitHistory | ✅ |

---

## Phase 5 — Health Feature (Prescriptions)
✅ Phase 5 complete — 2026-06-04

### Data layer
| File | Status |
|------|--------|
| `feature/health/data/mapper/HealthMappers.kt` | ✅ |
| `feature/health/domain/model/Prescription.kt` (Prescription, Drug) | ✅ |
| `feature/health/domain/repository/PrescriptionRepository.kt` | ✅ |
| `feature/health/data/repository/PrescriptionRepositoryImpl.kt` (7-day PDF eviction) | ✅ |

### Domain layer
| File | Status |
|------|--------|
| `GetPrescriptionsUseCase.kt` (cache fallback on IOException) | ✅ |
| `GetPrescriptionPdfUseCase.kt` (cache-first: Room → API → cache) | ✅ |

### Presentation layer
| File | Status |
|------|--------|
| `presentation/state/HealthState.kt` | ✅ |
| `PrescriptionsViewModel.kt` + `PrescriptionsScreen.kt` | ✅ |
| `PrescriptionPdfViewModel.kt` + `PrescriptionPdfScreen.kt` (Android PdfRenderer in-app viewer) | ✅ |
| NavGraph wired for Prescriptions + PrescriptionPdf | ✅ |

### Phase 2 stubs (data + domain only — no screens yet)
| File | Status |
|------|--------|
| `TreatmentPlanDto.kt` + `ConsentFormDto.kt` — real shapes confirmed | ✅ |
| API endpoints added to WellnessApiService | ✅ |
| `TreatmentPlan.kt` domain model | ✅ |
| `TreatmentPlanRepository.kt` interface | ✅ |
| `TreatmentPlanRepositoryImpl.kt` | ✅ |
| `HealthMappers.kt` — `TreatmentPlanDto.toDomain()` + `ConsentFormDto.toDomain()` added | ✅ |
| `GetTreatmentPlansUseCase.kt` + test (4 cases) | ✅ |
| `TreatmentPlansViewModel.kt` | ✅ |
| `TreatmentPlansScreen.kt` | ✅ |
| `ConsentForm.kt` domain model | ✅ |
| `ConsentFormRepository.kt` interface | ✅ |
| `ConsentFormRepositoryImpl.kt` | ✅ |
| `GetConsentFormsUseCase.kt` + test (4 cases) | ✅ |
| `GetConsentFormPdfUseCase.kt` | ✅ |
| `ConsentFormsViewModel.kt` + `ConsentFormPdfViewModel.kt` | ✅ |
| `ConsentFormsScreen.kt` + `ConsentFormPdfScreen.kt` | ✅ |
| `Screen.ConsentFormPdf` route added | ✅ |
| `Loyalty.kt` domain model + `LoyaltyRepository.kt` interface | ✅ |
| `LoyaltyMappers.kt` + `LoyaltyRepositoryImpl.kt` | ✅ |
| `GetLoyaltyUseCase.kt` + test (4 cases) | ✅ |
| `LoyaltyViewModel.kt` + `LoyaltyScreen.kt` | ✅ |
| `RepositoryModule.kt` — @Binds for TreatmentPlan, ConsentForm, Loyalty | ✅ |
| `NavGraph.kt` — TreatmentPlans, ConsentForms, ConsentFormPdf, Loyalty composables wired | ✅ |
| `./gradlew assembleDebug` | ✅ BUILD SUCCESSFUL |
| `./gradlew test` | ✅ 150 tests, 0 failures |

---

## Phase 6 — Membership Feature
✅ Phase 6 complete — 2026-06-04

### Data layer
| File | Status |
|------|--------|
| `feature/membership/data/mapper/MembershipMappers.kt` | ✅ |
| `feature/membership/domain/model/Membership.kt` (Membership, MembershipBalance, MembershipPlan) | ✅ |
| `feature/membership/domain/repository/MembershipRepository.kt` | ✅ |
| `feature/membership/data/repository/MembershipRepositoryImpl.kt` | ✅ |

### Domain layer
| File | Status |
|------|--------|
| `GetMyMembershipsUseCase.kt` (cache fallback) | ✅ |
| `GetMembershipPlansUseCase.kt` | ✅ |

### Presentation layer
| File | Status |
|------|--------|
| `presentation/state/MembershipState.kt` | ✅ |
| `MembershipsViewModel.kt` + `MembershipsScreen.kt` (Active/Expired, plan catalog, detail bottom sheet, per-service LinearProgressIndicator) | ✅ |
| NavGraph wired for Memberships | ✅ |

---

## Phase 7 — Wallet & Gift Cards Feature
✅ Phase 7 complete — 2026-06-04

### Data layer
| File | Status |
|------|--------|
| `feature/wallet/data/mapper/WalletMappers.kt` | ✅ |
| `feature/wallet/domain/model/Wallet.kt` (WalletSummary, Transaction, GiftCard, GiftCardOrder) | ✅ |
| `feature/wallet/domain/repository/WalletRepository.kt` + `GiftCardRepository.kt` | ✅ |
| `feature/wallet/data/repository/WalletRepositoryImpl.kt` | ✅ |
| `feature/wallet/data/repository/GiftCardRepositoryImpl.kt` | ✅ |

### Domain layer
| File | Status |
|------|--------|
| `GetMyTransactionsUseCase.kt` (patientId-aware: uses `/patients/{id}/wallet` if id cached, else `/my-transactions`) | ✅ |
| `GetGiftCardStorefrontUseCase.kt` | ✅ |
| `InitiateGiftCardPurchaseUseCase.kt` | ✅ |
| `ConfirmGiftCardPurchaseUseCase.kt` | ✅ |

### Presentation layer
| File | Status |
|------|--------|
| `presentation/state/WalletState.kt` (WalletUiState + GiftCardsUiState) | ✅ |
| `WalletViewModel.kt` + `WalletScreen.kt` (balance card, transaction timeline, credit/debit icons) | ✅ |
| `GiftCardsViewModel.kt` + `GiftCardsScreen.kt` (2-column grid, purchase sheet, Razorpay flow) | ✅ |
| NavGraph wired for Wallet + GiftCards | ✅ |

---

## Phase 8 — Profile & Notifications Feature
✅ Phase 8 complete — 2026-06-04

### Profile
| File | Status |
|------|--------|
| `feature/profile/data/mapper/ProfileMappers.kt` | ✅ |
| `feature/profile/domain/model/Profile.kt` | ✅ |
| `feature/profile/domain/repository/ProfileRepository.kt` | ✅ |
| `feature/profile/data/repository/ProfileRepositoryImpl.kt` (updates name/email/password via PUT /api/auth/me; dob/gender/phone read-only) | ✅ |
| `GetProfileUseCase.kt` | ✅ |
| `UpdateProfileUseCase.kt` | ✅ |
| `RequestDsarExportUseCase.kt` | ✅ |
| `presentation/state/ProfileState.kt` | ✅ |
| `ProfileViewModel.kt` + `ProfileScreen.kt` (view/edit mode, DSAR export, logout) | ✅ |
| NavGraph wired for Profile | ✅ |

### Notifications
| File | Status |
|------|--------|
| `feature/notifications/data/mapper/NotificationMappers.kt` | ✅ |
| `feature/notifications/domain/model/Notification.kt` | ✅ |
| `feature/notifications/domain/repository/NotificationRepository.kt` | ✅ |
| `feature/notifications/data/repository/NotificationRepositoryImpl.kt` (Flow-backed, 90-day eviction) | ✅ |
| `GetNotificationsUseCase.kt` (returns Flow) | ✅ |
| `MarkNotificationReadUseCase.kt` | ✅ |
| `presentation/state/NotificationsState.kt` | ✅ |
| `NotificationsViewModel.kt` + `NotificationInboxScreen.kt` (unread indicator, mark all read, deep-link nav on tap) | ✅ |
| NavGraph wired for NotificationInbox | ✅ |

---

## Phase 9 — FCM Push Notifications
✅ Phase 9 complete — 2026-06-04

| Task | Status |
|------|--------|
| `WellnessFcmService.kt` — stub created | ✅ |
| `FcmHelper.kt` — stub created | ✅ |
| `core/storage/EncryptedPrefsManager.kt` — `saveFcmToken()` / `getFcmToken()` added | ✅ |
| `WellnessFcmService.kt` — full impl: `onNewToken()` stores + registers; `onMessageReceived()` persists to Room + shows notification with channel + deep-link PendingIntent | ✅ |
| `FcmHelper.kt` — full impl: silent-fail network calls (backend blocked), token stored locally | ✅ |
| 4 notification channels created in `MainActivity.onCreate()` | ✅ |
| `POST_NOTIFICATIONS` runtime permission request in `MainActivity` | ✅ |
| Deep-link `PendingIntent` per notification type (maps type → channel, screen → `wellnesspatient://screen/*` URI) | ✅ |
| `onNewIntent()` wired in `MainActivity` — passes intent to `WellnessNavGraph` for `navController.handleDeepLink()` | ✅ |
| `NavGraph.kt` — `notificationIntent: Intent?` param + `LaunchedEffect` for `onNewIntent` deep-link handling | ✅ |
| `FcmHelper.kt` — register/deregister on login/logout | 🔴 BLOCKED — `POST/DELETE /portal/me/fcm-token` requires NEW backend endpoints. FcmHelper calls them with silent-fail catch; local token storage works. |

---

## Phase 10 — Testing

| Task | Status |
|------|--------|
| UseCase unit tests — auth feature (5 files, 16 cases) | ✅ written in Phase 2 |
| UseCase unit tests — dashboard (1 file, 4 cases) | ✅ written in Phase 3 |
| UseCase unit tests — booking (3 files, 12 cases) | ✅ written in Phase 4 |
| UseCase unit tests — health / prescriptions (4 cases) | ✅ `GetPrescriptionsUseCaseTest.kt` |
| UseCase unit tests — membership (4 cases) | ✅ `GetMyMembershipsUseCaseTest.kt` |
| UseCase unit tests — wallet / `GetMyTransactionsUseCase` (4 cases) | ✅ `GetMyTransactionsUseCaseTest.kt` |
| UseCase unit tests — profile / `GetProfileUseCase` (3 cases) | ✅ `GetProfileUseCaseTest.kt` |
| `./gradlew test` — 47 tests, 0 failures, 0 errors | ✅ |
| ViewModel tests (Turbine) — all features | ✅ `DashboardViewModelTest` (5), `PrescriptionsViewModelTest` (5), `NotificationsViewModelTest` (6) — 63 total tests, 0 failures |
| Room DAO integration tests (in-memory DB) | ✅ `NotificationDaoTest` (4), `PrescriptionDaoTest` (3) — 7 instrumented tests, 0 failures (Redmi 2406ERN9CI) |
| UI tests — BookAppointmentScreen (3-step flow) | ✅ `BookAppointmentScreenTest` (7 cases) |
| UI tests — MembershipsScreen | ✅ `MembershipsScreenTest` (5 cases) |
| UI tests — PrescriptionsScreen (empty state + list) | ✅ `PrescriptionsScreenTest` (5 cases) |

✅ Phase 10 complete — 2026-06-04 | 80 total tests (47 UseCase + 16 ViewModel + 7 DAO + 17 UI) — 0 failures

---

## Phase 11 — Release Prep

| Task | Status |
|------|--------|
| R8 full minification enabled + ProGuard rules verified | ✅ `proguard-rules.pro` — Moshi, Retrofit, OkHttp, Room, Hilt, Razorpay, Sentry, coroutines, crash attrs |
| Cert pinning pins updated for production cert | ✅ leaf `nfis0PDT…` + intermediate `kIdp6NND…` — expires 2026-07-07 |
| Room migrations replacing `fallbackToDestructiveMigration` | ✅ removed from `DatabaseModule.kt` — v1 first release, no prior schema to migrate |
| `TENANT_SLUG` set in release build config | ✅ `"enhanced-wellness"` in release; `signingConfigs` + `room.schemaLocation` KSP arg added to `build.gradle.kts` |
| Upload to Play Store internal testing track | 🔴 BLOCKED — manual steps required: (1) `keytool -genkey -v -keystore wellness-release.jks -alias wellness -keyalg RSA -keysize 2048 -validity 10000` (2) create `keystore.properties` at repo root with storeFile/storePassword/keyAlias/keyPassword (3) `./gradlew bundleRelease` (4) upload `app/build/outputs/bundle/release/app-release.aab` to Play Console → Internal testing track |

✅ Phase 11 complete (code) — 2026-06-04 | `./gradlew assembleRelease` R8 passes (fails only at packageRelease due to missing keystore — expected). 47 unit tests ✅

---

## Phase 2 Features (deferred screens)

| Feature | Status | Dependency |
|---------|--------|-----------|
| Screen 10 — Treatment Plans (UI) | ✅ | `GET /patients/{patientId}/treatment-plans` ✅ confirmed working |
| Screen 11 — Consent Forms (UI) | ✅ | `GET /patients/{patientId}/consents` + `GET /consents/{id}/pdf` ✅ confirmed working |
| Screen 14 — Loyalty & Referrals (UI) | ✅ | `GET /loyalty/{patientId}` ✅ confirmed working (⚠️ backend ownership-scope fix still pending) |
| Gift card gifting to another patient | ⬜ | Patient phone search API |
| Biometric login | ⬜ | Android BiometricPrompt |
| Hindi localization | ⬜ | `strings.xml` translations |
| Home screen widget (Jetpack Glance) | ⬜ | — |
| NPS in-app survey screen | ⬜ | Survey response API |

---

## Notes & Decisions Log

| Date | Note |
|------|------|
| 2026-06-03 | Session 1 complete. Phase 0 + Phase 1 fully done. All 12 backend gap endpoints initially flagged MISSING. |
| 2026-06-03 | `google-services.json` requires manual Firebase Console step — cannot auto-generate. App compiles without it. |
| 2026-06-03 | Playfair Display loaded via Google Fonts downloadable fonts (XML-based, 5 weight/style variants). No binary .ttf needed. |
| 2026-06-03 | AGP version in libs.versions.toml set to 8.7.3 (stable) rather than 9.0.1 from original template — avoids unstable API. |
| 2026-06-03 | All DTO stubs created in Phase 1 to satisfy WellnessApiService Retrofit interface compilation (no circular dependencies). |
| 2026-06-03 | Session 2 backend re-audit: BASE_URL `https://crm.globusdemos.com/api/wellness/` is CORRECT. Patient portal is under `/api/wellness/portal/*`. Auth is via `/api/auth/login` + `/api/auth/customer/register` (absolute paths, resolved against host). |
| 2026-06-03 | Session 2: 10 of 12 originally flagged gap endpoints are reusable — existing backend data just needs patient-auth wiring. Only POST/DELETE /portal/me/fcm-token require genuinely new backend code. |
| 2026-06-03 | Session 2: NEW gaps discovered — appointment routes (book/my/cancel) and browse routes (services/locations/membership-plans) use staff JWT (`verifyToken` + `req.user.tenantId`). Patient JWT sets `req.patient` — these routes return 401/500 for patients. Need portal-scoped variants on backend before Phase 4 and 6. |
| 2026-06-03 | OTP is 4 digits (backend validates `^\d{4}$`). CLAUDE.md demo value `123456` is wrong — correct demo env var is `WELLNESS_DEMO_OTP=1234`. OTP UI must be a 4-box input (already in spec). |
| 2026-06-03 | Both `POST /portal/login` (legacy combined {phone,otp}) and `POST /portal/login/request-otp` + `/verify-otp` (current flow) exist. Use the two-step flow. JWT is 30-day, signed with PORTAL_JWT_SECRET, contains {patientId, phoneLast10}. |
| 2026-06-03 | Session 3: Phase 2 Auth Feature complete. Fixed pre-existing bug in `core/util/DateUtil.kt` line 23 — `it` inside `getOrElse` referred to `Throwable` not outer iso string (variable shadowing). Named `isoStr` to fix. |
| 2026-06-03 | Session 3: OtpVerifyViewModel reads phone from SavedStateHandle (passed via nav route argument). VerifyOtpUseCase returns PATIENT_NOT_FOUND on 404 → ViewModel emits NavigateToRegister. RegisterScreen shows stub banner; submit button permanently disabled until backend wires /portal/register. |
| 2026-06-03 | Session 4: Auth migrated from phone+OTP to email+password. Uses `POST /api/auth/login` and `POST /api/auth/customer/register` (CUSTOMER userType). JWT Path B in verifyPatientToken resolves Patient row from userId. SplashViewModel now saves tenantId from branding response to DataStore; AuthRepositoryImpl reads it for scoped login/register calls. PhoneEntry, OtpVerify screens/VMs/states/UseCases deleted. LoginScreen replaces them. RegisterScreen now fully functional (no more stub). |
| 2026-06-04 | Session 6: Phase 3 Dashboard complete. Composed from 3 parallel API calls (visits ✅, wallet 🔴, memberships 🔴). Blocked endpoints degrade gracefully (wallet "—", memberships "0"). DashboardViewModel injects LogoutUseCase directly for logout flow. Calendar.HOUR_OF_DAY used in Composable for time-of-day greeting (display logic only). wallet balance assumed in paise (CurrencyUtil.formatPaise). |
| 2026-06-04 | Session 7 (part 1): Backend re-audit + WellnessApiService corrections. Appointment routes confirmed at `portal/appointments/*` with verifyPatientToken. 3 wrong URLs fixed, `getAvailableSlots()` / `getDashboard()` / `getServices()` / `getLocations()` removed, `getPortalProducts()` + `getPortalProductCategories()` + `rescheduleAppointment()` added. `AppointmentListResponseDto` wrapper added (`{bucket, count, appointments}`). Booking flow revised: location step removed, slot grid → date+time picker. |
| 2026-06-04 | Session 7 (part 2): Frontend audit + live staging API test with CUSTOMER JWT (mohitreddy@gimpmail.com, patientId=608). Found ALL previously blocked features now have working endpoints. `GET /appointments/my-memberships` (200) → memberships. `GET /loyalty/{patientId}` (200) → loyalty. `GET /patients/{patientId}/treatment-plans` (200) → treatment plans. `GET /patients/{patientId}/consents` (200) → consent forms. `GET /consents/{id}/pdf` (200) → PDF. `GET /patients/{patientId}/wallet` (200) → dedicated wallet view. Only remaining gap: Android FCM registration (`push.js` is WebPush/VAPID only). CRITICAL: `loyalty/{patientId}` is not ownership-scoped — backend security issue flagged. `patientId` (≠ userId) must be fetched from `portal/me` and cached in `EncryptedPrefsManager`. `AuthRepositoryImpl` updated to call `portal/me` after login. `MembershipDtos.kt`, `HealthDtos.kt`, `WalletDtos.kt` updated with real API shapes. `LoyaltyDtos.kt` created. `WellnessApiService.kt` rewritten with all endpoints. Build ✅. |
| 2026-06-04 | Session 8: Phases 4–8 fully implemented. Booking (3-step flow: product picker → date+time → reason), MyAppointments (upcoming/past tabs, cancel), VisitHistory (grouped by month, detail sheet), Prescriptions + in-app PDF viewer (Android PdfRenderer), Memberships (per-service progress bars, plan catalog), Wallet (transaction timeline with icons), GiftCards (Razorpay integration), Profile (view/edit name/email/password + DSAR export + logout), NotificationInbox (Flow-backed, unread indicator, deep-link navigation on tap). RepositoryModule wired for 9 repositories. NavGraph fully wired for all 17 screens. Build ✅, tests 32/32 passing. |
| 2026-06-04 | Session 10: Phase 9 FCM full implementation. WellnessFcmService: onNewToken() stores token locally + attempts backend registration (silently fails — backend blocked); onMessageReceived() parses FCM data payload, persists Notification to Room, shows system notification on correct channel with deep-link PendingIntent. FcmHelper: silent-fail try/catch on both register/deregister. EncryptedPrefsManager: added saveFcmToken/getFcmToken. MainActivity: POST_NOTIFICATIONS runtime permission request (Android 13+) + onNewIntent() wired. NavGraph: notificationIntent param + LaunchedEffect(handleDeepLink). Phase 10: 4 new UseCase test files (health/membership/wallet/profile) — 47 total tests, 0 failures. |

---

## Staff Attendance Segment (started 2026-12-02)

Plan: staff (non-CUSTOMER) logins get an attendance-only UI; `CUSTOMER` keeps the patient app.
Backend needs no change — `/api/attendance/*` already exists (clock-in, clock-out, me, context, regularization).

### Step 1 — Role routing
✅ `UserSegment` (PATIENT / STAFF) from login `userType`; stored in DataStore (`user_segment`), saved *before* the token
✅ Login skips `GET /portal/me` for staff; Splash/Login route to `StaffHome`
✅ `feature/staff` stub: `StaffHomeScreen` + `StaffHomeViewModel` + `staffGraph` (own top bar, no patient tabs/bell)
✅ NavGraph guard keeps each segment on its own routes; notification sync gated to patients
✅ Unit tests: `UserSegmentTest`, `AuthMappersTest`
✅ Verified on device: staff login → staff home, survives restart, logout → login, no `portal/*` 403s

### Step 2 — Multi-tenant login
✅ `loginTenantId` on `LoginRequestDto`; `409 TENANT_SELECTION_REQUIRED` parsed into `TenantSelectionRequiredException`
✅ `LoginUseCase` now returns `Result<LoginOutcome>` (`SignedIn` | `TenantSelectionRequired`); login screen shows an organisation picker and retries
⬜ SUPERSEDED 2026-12-03: multi-tenant login removed (app is single-tenant) — see Step 8

### Step 3 — Attendance data + domain (`feature/staff`)
✅ DTOs, mappers, `AttendanceRepositoryImpl`, six `/api/attendance/*` calls in `WellnessApiService`
✅ Use cases: clock in/out, context, history, my regularizations, submit regularization (validates locally, mirrors backend rules)
✅ `AttendanceRange`, `AttendanceFormat` (clinic-timezone display)
✅ Tests: use cases, mappers, range, format, three ViewModels

### Step 4 — Clock in / out + geofence
✅ `FusedLocationProvider` (`play-services-location` 21.3.0), `ACCESS_FINE/COARSE_LOCATION`
✅ Location asked only when `/context` says geofencing is on; denied state shows banner + Open settings
✅ Verified on device: clock-in 201, clock-out 200, status/times/worked-duration update, snackbar
⬜ NEEDS ACCOUNT (staff with a clinic + geofence on): geofence rejection (`OUTSIDE_RADIUS` etc.) and the permission prompt not exercised live: the test account has no clinic assigned (`geofence.enabled=false`); unit-tested only

### Step 5 — History + regularization
✅ History tab (7 days / 30 days / this month) verified live
✅ Requests tab: list, form with date + time pickers, local validation verified on device
⬜ A real regularization submit was deliberately not sent from the device (would create a pending request on the live backend)

### Step 6 — Docs
✅ status.md, CLAUDE.md

✅ Staff segment complete — 2026-12-02 (200 unit tests passing)

### Step 7 — Full parity with the web page `/wellness/attendance` (2026-12-02)
✅ Today: separate Punch In / Punch Out, status text, Working Summary (month / 30 days / average)
✅ History: status counts, custom date range, source, coloured status badges, per-row Edit that prefills the correction form, header Request correction
✅ Correction form: overnight (next-day check-out) switch; prefill converts punch times to clinic time
✅ Team tab (MANAGER/ADMIN): period totals, per-staff table, date range, Payroll CSV via share sheet
✅ Approvals tab (ADMIN): pending / all filter, approve / reject with required reason
✅ Role read from the JWT `role` claim; tabs appear by role
✅ Performance: connect timeout 30s -> 5s (one Cloudflare address is unreachable from this network); history + context requested in parallel
✅ Verified on device (plain staff account): Today, History, Edit prefill. 252 unit tests passing
⬜ NEEDS ACCOUNT (MANAGER / ADMIN): Team and Approvals tabs and CSV share (the test account is plain staff; unit-tested only); approving or rejecting a request would change live data

### Step 8 — Single-tenant login (2026-12-03)
✅ Removed the organisation picker: `TenantOption`, `TenantSelectionRequiredException`, `LoginOutcome`, `loginTenantId`, picker dialog and `LoginUiState.tenantOptions`
✅ `LoginUseCase` returns `Result<Patient>` again; the response's `tenant` block still drives branding
✅ `testDebugUnitTest` + `assembleDebug` pass — 250 tests, 0 failures
⬜ Not run on a device after this change (login for a patient and a staff account)

### Step 9 — Calorie Tracker promo banner on the patient dashboard (2026-12-04)
✅ `PartnerAppBanner` at the bottom of `DashboardScreen`; tap → `DashboardUiEvent.OpenCalorieTrackerApp` → `DashboardNavEvent.OpenStore` → `openPlayStore()` in NavGraph (pinned to `com.android.vending`, web-URL fallback). A bare `market://` link opened vivo's own store ("unpublished") on the test phone.
✅ Verified on device (patient account): banner renders, tap opens the Google Play listing for `com.calorietrackerbuddy`
✅ Real artwork (1024×500 PNG, includes logo + tagline) at `res/drawable/banner_calorie_tracker.png`; placeholder gradient removed. Verified on device. 250 unit tests pass.

### Step 10 — Status/navigation bar follows the in-app theme (2026-12-04)
✅ `MainActivity` re-applies `enableEdgeToEdge(SystemBarStyle.auto(..., detectDarkMode = { isDarkTheme }))` in a `DisposableEffect(isDarkTheme)`. Cause: the default style follows the *system* dark mode, but the app has its own toggle, so icons lost contrast whenever the two disagreed.
✅ Verified on device with the phone in system-light: app light → dark status icons; app dark → white icons. 250 unit tests pass.
