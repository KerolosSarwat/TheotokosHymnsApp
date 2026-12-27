# Architecture and data-source policy

## Source of truth

The Android application uses the Supabase project `otcxwupgzimgpslodznm` as its only remote backend.

- Authentication and session refresh: Supabase Auth and the `login-with-code` Edge Function.
- Student applications: `submit-student-application` Edge Function.
- Student, servant, class, attendance, and grade data: Supabase Data API and authorized RPCs.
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

The current Supabase schema does not contain an equivalent app-settings/configuration table or a banner table/storage bucket. The academic-term rows currently have no start/end dates, so they are not a complete replacement for the old grading configuration. The app continues to use any locally cached `AppConfig`; a fresh install will not receive new grading weights or term-date configuration until a Supabase settings model is agreed and populated. The home banner carousel is hidden until banner assets and metadata are made available through Supabase.

Firebase Cloud Messaging was removed. Remote push notifications are intentionally disabled until a separate provider and its server-side token-delivery workflow are selected. This does not remove the app's unrelated local notification code.

The obsolete standalone `StudentAdapter` that wrote attendance to Firebase was removed. The current QR attendance flow records attendance through the Supabase `record_stage_attendance` RPC.

## Data safety

This migration changes Android source/configuration only. It does not delete, backfill, or modify Supabase records, tables, policies, or storage objects.
