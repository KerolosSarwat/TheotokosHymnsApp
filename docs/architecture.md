# Architecture and data-source policy

## Source of truth

The Android application uses the Supabase project `otcxwupgzimgpslodznm` as its only remote backend.

- Authentication and session refresh: Supabase Auth and the `login-with-code` Edge Function.
- Student applications: `submit-student-application` Edge Function.
- Student, servant, class, attendance, and grade data: Supabase Data API and authorized RPCs.
- Academic calendar: current-year terms from `academic_years` and `academic_terms`, subject to the signed-in user's RLS permissions.
- Curriculum content: Supabase curriculum tables and read-only Java REST clients.
- Files: Supabase Storage buckets.
- Local preferences and offline curriculum cache: Android SharedPreferences.

No Firebase SDK, Firebase configuration, Firebase Messaging service, or Firebase runtime initialization should be added back.

## Curriculum clients

- `SupabaseHymnClient`: published hymn curriculum and audio paths.
- `SupabaseLessonClient`: Agpeya and ritual curricula.
- `SupabaseCopticClient`: published Coptic curriculum, lesson items, and Coptic media paths.

The current Coptic lesson screen remains in place and reads the existing Supabase curriculum. The former learning dashboard (alphabet, standalone vocabulary, and sentence exercises) was removed because it was a separate Firestore-backed subsystem and its legacy data model is not currently populated in Supabase. The published Coptic curriculum screen is the supported Coptic learning entry point.

## Firebase removal and temporarily unavailable integrations

The old Firebase-backed banner, app-config listener, and broadcast-push paths were removed.

The current Supabase schema does not contain an equivalent app-settings/configuration table or a banner table/storage bucket. The Android app now reads active academic-term date ranges from `academic_years` and `academic_terms` and caches them locally; the current database rows have null start/end dates, so previously cached term ranges are preserved; when no cached ranges exist, term classification falls back to the cached current term (or term one). Grading weights are not represented in Supabase yet, so any existing locally cached weights are preserved and a fresh install still needs a Supabase settings model before it can calculate weighted grades. The home banner carousel is hidden until banner assets and metadata are made available through Supabase.

Firebase Cloud Messaging was removed. Remote push notifications are intentionally disabled until a separate provider and its server-side token-delivery workflow are selected. This does not remove the app's unrelated local notification code.

The obsolete standalone `StudentAdapter` that wrote attendance to Firebase was removed. The current QR attendance flow records attendance through the Supabase `record_stage_attendance` RPC.

## Data safety

This migration changes Android source/configuration only. It does not delete, backfill, or modify Supabase records, tables, policies, or storage objects.
