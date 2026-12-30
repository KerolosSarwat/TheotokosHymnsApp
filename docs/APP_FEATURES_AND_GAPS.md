# Theotokos Android App — Features, Status, and Remaining Gaps

**Reviewed:** 30 December 2026  
**Target branch:** `feature/supabase-code-login`  
**Source of truth:** Supabase project `otcxwupgzimgpslodznm`

This document describes the Android source on this branch. A feature marked **implemented** means that a code path or screen exists; it does not imply successful production/device validation. See the validation section before release.

## 1. Product and architecture

The Android app is a Java/XML Android application. It uses Supabase as its only remote backend:

- Code-based sign-in is mediated by the `login-with-code` Edge Function, followed by Supabase Auth token verification.
- Access and refresh tokens are encrypted with AES-GCM using an Android Keystore key.
- Student, servant, class, attendance, grade, and permission data are read through the Supabase Data API and authorized RPCs.
- Published curriculum is read through dedicated Java clients: `SupabaseHymnClient`, `SupabaseLessonClient`, and `SupabaseCopticClient`.
- Profile images use the private Supabase Storage bucket and authenticated RPCs.
- Local preferences and curriculum fallback/cache data are stored on the device.
- Firebase SDKs and Firebase runtime integrations are not part of the supported architecture. Do not reintroduce Firebase as a fallback backend.

The app currently uses Java, XML layouts, and hand-written HTTP clients. The longer-term recommendation is to introduce repositories and ViewModels incrementally, and use Kotlin/Compose for new screens where practical. A full rewrite is not required for the current repair work.

## 2. Student features

| Feature | Current status | Notes |
|---|---|---|
| Sign in with code | Implemented; security dependency remains | Supabase Edge Function returns a one-time sign-in token; the app verifies it and stores the Supabase session. Existing server-issued codes must be rotated and separated from student codes before release. |
| Sign-up application | Client screen implemented; submission currently blocked by server defect | The app submits a birth date in ISO `YYYY-MM-DD` format. The deployed `submit-student-application` Edge Function's date pattern must be corrected and rate limiting verified. |
| Home screen | Partial | Subject cards and navigation exist. Search, banners, and remote notifications are not functional. |
| Hymns | Implemented for published curriculum | Reads published Supabase curriculum. Player UI exists, but no active audio objects are currently available. |
| Taks / Rituals | Implemented for published curriculum | Reads the current Supabase curriculum. Lesson text line-break normalization is applied in the client. |
| Agpeya | Implemented for published curriculum | Reads the current Supabase curriculum. Lesson text line-break normalization is applied in the client. |
| Coptic curriculum | Implemented for published curriculum | Uses Supabase curriculum content and the bundled Avva Shenouda Coptic font. Device-level glyph/tracing validation is still required. |
| Student profile | Partial | Profile fields and private avatar upload/download are implemented. The profile now has a QR display action. |
| Grades by term | Partial / configuration-dependent | Existing term subject scores are read from `student_term_degrees`. Percentages require maximum-score settings that are not currently represented in Supabase. The UI now reports these percentages as unavailable rather than incorrectly showing 0%. |
| Attendance history | Partial | Reads attendance records and displays present/absent/late states. Only records marked present contribute to the attendance score. Term dates/week counts still need configuration. |
| Term results | Missing | `student_term_results` is not currently read by the app. Unpublished, missing, and zero results are not yet distinguished in a dedicated screen. |
| Daily readings | Not merged into this branch | Arabic Katameros readings are present on the separate `develop` workstream and need a reviewed merge into this branch. |

## 3. Servant features

| Feature | Current status | Notes |
|---|---|---|
| Assigned classes / stages | Partial | Class and stage overview screens exist. Access remains governed by Supabase RLS and staff-access RPCs. |
| Student roster | Partial | Loads students through class-to-stage mappings. The current implementation is bounded by a 1,000-row request and does not provide server-side paging/search. |
| QR attendance | Partial | QR scan submits to the authorized `record_stage_attendance` RPC. |
| Manual attendance | Missing | No session-based manual attendance screen or correction workflow. |
| Session view | Missing | No full class-session list/detail workflow. |
| Exams and grade entry | Missing | No exam creation, grade entry, or term-score write screens. |
| Permission refresh | Implemented for app resume | Staff access is refreshed on session restoration and when the app returns to the foreground; Supabase RLS remains the final authorization boundary. |
| Term-score access | Blocked by current data policy | The gap review found staff reads depend on enrollments, while the enrollments table is empty. The database policy/RPC needs a reviewed change; do not bypass RLS in the client. |

## 4. Administrator features

| Feature | Current status | Notes |
|---|---|---|
| Stage assignments | Implemented | Admin can assign/revoke servants to stages. |
| Class management | Implemented after client contract fix | The client now sends `p_stage_ids` using stage UUIDs and reads `stage_ids` when editing. |
| Class managers and servant permissions | Implemented | Existing screen covers class manager, student-view, attendance, and per-subject grade permissions. |
| Stage managers and stage permissions | Partial | API methods exist; a complete management screen is still required. |
| Student create/edit/link/export | Missing | Not implemented in the mobile app. |
| Servant invite/create/edit | Missing | Not implemented in the mobile app. |
| Academic years, terms, subjects, curriculum publishing | Missing | These operations remain portal/database administration tasks. |
| Exams, class degrees, reports, dashboard | Missing | Not implemented in the mobile app. |

## 5. Security and data handling

- No Supabase service-role key is embedded in the Android source. The publishable key is used as intended for a client application; RLS and trusted server functions must enforce authorization.
- Session tokens are encrypted with Android Keystore AES-GCM.
- Local cached user/configuration snapshots are now encrypted with a separate Android Keystore AES-GCM key.
- The login credential field is omitted from the persisted user snapshot. The student/servant record UUID is used for the signed-in user's academic data lookup rather than persisting the login code for that lookup.
- Android automatic backup is disabled so local profile/session data is not copied into cloud/device backups.
- The obsolete external-storage permission request was removed.
- These client changes do **not** rotate the current server-issued login codes. Existing login codes reportedly match student codes; the backend must issue random, independent login codes and invalidate the old codes before release.
- Do not add service-role credentials, bypass RLS, or implement privileged account creation directly in the APK.

## 6. Repairs included in this update

1. Class management sends stage UUIDs as `p_stage_ids` and restores selections from `stage_ids`, matching the RPC contract.
2. Attendance scoring counts only records whose status is explicitly present (Arabic or English); absent and late records do not increase the attendance score.
3. When grade maximums are unavailable, the profile shows **غير متاح** instead of misleading 0% percentages.
4. A profile action opens the existing QR dialog for the student's attendance code.
5. Agpeya and Taks content normalizes escaped line breaks and uses actual paragraph breaks.
6. User/configuration cache values are encrypted at rest; the login credential is excluded from the persisted user JSON.
7. Staff permissions are reloaded when the app returns to the foreground.
8. Android backup is disabled and the unused external-storage permission/request is removed.

## 7. Remaining work, in priority order

### P0 — Required before release

- Fix the deployed `submit-student-application` Edge Function date validation and verify server-side rate limiting.
- Issue random login codes independent of `student_code`; rotate/revoke all existing codes. Define a safe distribution/reset process for students and servants.
- Add a Supabase-backed grade maximum/weight configuration contract. This requires an approved schema/API change; the Android client must not invent maximums.
- Configure academic term start/end dates and term week counts so attendance and term calculations can be correct.
- Review the staff term-score read policy/RPC because the current enrollment-dependent policy does not match the actual class/stage membership model.
- Build and run the app; validate student, servant, and admin accounts on physical devices, including login restore, logout, QR scanning, profile, curriculum, class save/edit, and RLS-denied requests.

### P1 — Student and servant completeness

- Implement the `student_term_results` screen and distinguish unpublished, missing, and zero results.
- Add manual attendance, class-session listing/details, and authorized correction workflows.
- Implement exam listing and grade entry with server-side permission enforcement.
- Add server-side roster paging and search.
- Upload and activate hymn audio files in Supabase Storage and verify playback with real records.
- Merge and validate Arabic daily readings from the `develop` branch.
- Add a permission refresh immediately before sensitive protected actions, in addition to the new app-resume refresh.

### P2 — Administration and data integration

- Add stage-manager and stage-permission management UI.
- Decide which portal-only administrator tasks are genuinely required on mobile. If required, implement student management/account linking first, then servant management, academic structure, curriculum publishing, and reports.
- Replace hardcoded subject UUIDs in the curriculum clients with database-loaded subject IDs/codes.
- Confirm whether all 787 student accounts should be enabled and coordinate activation with the login-code rotation/distribution process.

### P3 — Quality and later improvements

- Add automated unit/instrumentation tests for attendance rules, grade calculations, role/permission gates, session refresh, and data mapping.
- Verify the existing CI workflow and make debug/release builds part of required checks.
- Add broader offline support with user-scoped caching and a safe write queue where needed.
- Select and implement a push-notification provider and server-side token workflow; schedule notification work only after that decision.
- Add accessibility, localization/string-resource cleanup, and release hardening.
- Remove stale committed APK/AAB artifacts and publish only a build generated from the validated source commit.
- Continue gradual Kotlin/Compose, repository, and ViewModel adoption without breaking the existing Java/XML screens.

## 8. Validation record and limitations

The original gap analysis states that its review was static: it did not build or run the app, inspect Firebase rules, or verify CI/device behavior. The fixes in this update were applied through repository source changes. The first GitHub Actions attempt failed before Gradle ran because the setup action requested the obsolete SDK package `tools`. The next attempt failed during SDK setup while parsing the multiline package list; the workflow now uses a single space-separated package list (platform-tools, Android 36, Build Tools 35.0.0), but no successful run for that final workflow revision has been observed. Gradle has therefore not yet confirmed compilation. No emulator/physical-device run was available in this editing session. Therefore:

- Java/XML edits have been reviewed against the source contracts, but a successful `assembleDebug` / `test` result is **not claimed**.
- Supabase Edge Function code and live database schema/policies were not changed by this Android-only update.
- Production data, login codes, database rows, RLS policies, and Storage objects were not modified.
- The remaining list above is release-blocking where marked P0; do not publish the committed APK/AAB as a validated release.

## 9. Suggested verification commands

Run from the repository root with the project's configured JDK/Android SDK:

```bash
./gradlew clean testDebugUnitTest assembleDebug
./gradlew lintDebug
```

On Windows:

```powershell
.\gradlew.bat clean testDebugUnitTest assembleDebug
.\gradlew.bat lintDebug
```

Then install the newly built debug APK and execute the role-based manual test matrix described in section 8. Do not use the old APK/AAB under `app/release` as evidence of the current source state.
