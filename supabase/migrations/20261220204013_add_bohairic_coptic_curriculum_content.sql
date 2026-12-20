-- Migration: add_bohairic_coptic_curriculum_content
-- Additive only: no existing student, class, lesson or curriculum data is deleted.

create table if not exists public.coptic_vocabulary (
  id uuid primary key default gen_random_uuid(),
  entry_type text not null check (entry_type in ('letter', 'word', 'phrase')),
  dialect text not null default 'bohairic' check (dialect = 'bohairic'),
  coptic_text text not null,
  transliteration text,
  pronunciation text,
  arabic_meaning text not null,
  category text,
  display_order integer not null default 0 check (display_order >= 0),
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists coptic_vocabulary_active_order_idx
  on public.coptic_vocabulary (dialect, entry_type, is_active, display_order);

create table if not exists public.coptic_lesson_items (
  id uuid primary key default gen_random_uuid(),
  lesson_id uuid not null references public.lessons(id) on delete cascade,
  item_type text not null check (item_type in ('letter', 'word', 'phrase', 'text', 'instruction', 'activity')),
  vocabulary_id uuid references public.coptic_vocabulary(id) on delete restrict,
  coptic_text text,
  arabic_text text,
  transliteration text,
  pronunciation text,
  description text,
  display_order integer not null default 0 check (display_order >= 0),
  created_at timestamptz not null default now(),
  constraint coptic_lesson_items_lesson_order_key unique (lesson_id, display_order)
);

create index if not exists coptic_lesson_items_lesson_idx
  on public.coptic_lesson_items (lesson_id, display_order);
create index if not exists coptic_lesson_items_vocabulary_idx
  on public.coptic_lesson_items (vocabulary_id);

create table if not exists public.coptic_media (
  id uuid primary key default gen_random_uuid(),
  lesson_item_id uuid references public.coptic_lesson_items(id) on delete cascade,
  vocabulary_id uuid references public.coptic_vocabulary(id) on delete cascade,
  media_type text not null check (media_type in ('image', 'audio')),
  storage_path text not null,
  alt_text text,
  mime_type text,
  display_order integer not null default 0 check (display_order >= 0),
  duration_seconds integer check (duration_seconds is null or duration_seconds >= 0),
  created_at timestamptz not null default now(),
  constraint coptic_media_single_parent_check
    check ((lesson_item_id is not null and vocabulary_id is null)
        or (lesson_item_id is null and vocabulary_id is not null))
);

create index if not exists coptic_media_lesson_item_idx
  on public.coptic_media (lesson_item_id, media_type, display_order);
create index if not exists coptic_media_vocabulary_idx
  on public.coptic_media (vocabulary_id, media_type, display_order);

alter table public.coptic_vocabulary enable row level security;
alter table public.coptic_lesson_items enable row level security;
alter table public.coptic_media enable row level security;

drop policy if exists "Admins manage Coptic vocabulary" on public.coptic_vocabulary;
create policy "Admins manage Coptic vocabulary"
  on public.coptic_vocabulary for all to authenticated
  using (app_private.is_general_admin())
  with check (app_private.is_general_admin());

drop policy if exists "Public reads active Coptic vocabulary" on public.coptic_vocabulary;
create policy "Public reads active Coptic vocabulary"
  on public.coptic_vocabulary for select to anon, authenticated
  using (is_active = true and dialect = 'bohairic');

drop policy if exists "Admins manage Coptic lesson items" on public.coptic_lesson_items;
create policy "Admins manage Coptic lesson items"
  on public.coptic_lesson_items for all to authenticated
  using (app_private.is_general_admin())
  with check (app_private.is_general_admin());

drop policy if exists "Public reads published Coptic lesson items" on public.coptic_lesson_items;
create policy "Public reads published Coptic lesson items"
  on public.coptic_lesson_items for select to anon, authenticated
  using (
    exists (
      select 1
      from public.lessons l
      join public.subjects s on s.id = l.subject_id
      where l.id = coptic_lesson_items.lesson_id
        and l.is_published = true
        and s.code = 'COPTIC'
        and s.is_active = true
    )
  );

drop policy if exists "Admins manage Coptic media metadata" on public.coptic_media;
create policy "Admins manage Coptic media metadata"
  on public.coptic_media for all to authenticated
  using (app_private.is_general_admin())
  with check (app_private.is_general_admin());

drop policy if exists "Public reads published Coptic media metadata" on public.coptic_media;
create policy "Public reads published Coptic media metadata"
  on public.coptic_media for select to anon, authenticated
  using (
    (vocabulary_id is not null and exists (
      select 1 from public.coptic_vocabulary v
      where v.id = coptic_media.vocabulary_id
        and v.is_active = true
        and v.dialect = 'bohairic'
    ))
    or
    (lesson_item_id is not null and exists (
      select 1
      from public.coptic_lesson_items i
      join public.lessons l on l.id = i.lesson_id
      join public.subjects s on s.id = l.subject_id
      where i.id = coptic_media.lesson_item_id
        and l.is_published = true
        and s.code = 'COPTIC'
        and s.is_active = true
    ))
  );

grant select on public.coptic_vocabulary, public.coptic_lesson_items, public.coptic_media to anon, authenticated;
grant insert, update, delete on public.coptic_vocabulary, public.coptic_lesson_items, public.coptic_media to authenticated;

drop policy if exists "Public visitors read active Coptic subject" on public.subjects;
create policy "Public visitors read active Coptic subject"
  on public.subjects for select to anon
  using (code = 'COPTIC' and is_active = true);

drop policy if exists "Public visitors read published lesson curricula" on public.lesson_curricula;
create policy "Public visitors read published lesson curricula"
  on public.lesson_curricula for select to anon, authenticated
  using (
    is_published = true
    and subject_id in (
      select s.id from public.subjects s
      where s.code in ('TAKS', 'AGBYA', 'HYMNS', 'COPTIC')
        and s.is_active = true
    )
  );

drop policy if exists "Public visitors read published Coptic lessons" on public.lessons;
create policy "Public visitors read published Coptic lessons"
  on public.lessons for select to anon, authenticated
  using (
    is_published = true
    and subject_id in (
      select s.id from public.subjects s
      where s.code = 'COPTIC' and s.is_active = true
    )
  );

drop policy if exists "Public visitors read published lesson curriculum lessons" on public.lesson_curriculum_lessons;
create policy "Public visitors read published lesson curriculum lessons"
  on public.lesson_curriculum_lessons for select to anon, authenticated
  using (
    exists (
      select 1
      from public.lesson_curricula c
      join public.lessons l on l.id = lesson_curriculum_lessons.lesson_id
      join public.subjects s on s.id = c.subject_id
      where c.id = lesson_curriculum_lessons.curriculum_id
        and c.is_published = true
        and l.is_published = true
        and l.subject_id = c.subject_id
        and s.is_active = true
        and (
          s.code = 'HYMNS'
          or exists (
            select 1 from public.class_stages cs
            where cs.class_id = c.class_id
              and cs.stage_id = l.stage_id
              and cs.is_active = true
          )
        )
    )
  );

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'coptic-media',
  'coptic-media',
  true,
  26214400,
  array[
    'image/jpeg', 'image/png', 'image/webp',
    'audio/mpeg', 'audio/mp4', 'audio/aac', 'audio/wav', 'audio/ogg'
  ]
)
on conflict (id) do nothing;

drop policy if exists "Admins manage Coptic media storage" on storage.objects;
create policy "Admins manage Coptic media storage"
  on storage.objects for all to authenticated
  using (bucket_id = 'coptic-media' and app_private.is_general_admin())
  with check (bucket_id = 'coptic-media' and app_private.is_general_admin());

insert into public.lesson_curricula
  (subject_id, class_id, curriculum_year_id, term_code, is_published, display_order)
select s.id, c.id, y.id, terms.term_code, false, 0
from public.subjects s
cross join public.classes c
cross join public.lesson_curriculum_years y
cross join (values ('first'), ('second'), ('third')) as terms(term_code)
where s.code = 'COPTIC'
  and s.is_active = true
  and c.is_active = true
  and y.is_active = true
on conflict (subject_id, class_id, curriculum_year_id, term_code) do nothing;
