-- StudyVerse social notes feed: text/photo posts, likes, comments, unique views.
create table if not exists public.study_posts (
  id uuid primary key default gen_random_uuid(),
  author_id uuid not null references public.profiles(id) on delete cascade,
  body text not null default '',
  image_path text,
  created_at timestamptz not null default now(),
  constraint study_posts_have_content check (char_length(trim(body)) > 0 or image_path is not null),
  constraint study_posts_body_length check (char_length(body) <= 12000)
);

create table if not exists public.post_likes (
  post_id uuid not null references public.study_posts(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (post_id, user_id)
);

create table if not exists public.post_comments (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.study_posts(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  body text not null check (char_length(trim(body)) between 1 and 2000),
  created_at timestamptz not null default now()
);

create table if not exists public.post_views (
  post_id uuid not null references public.study_posts(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  first_viewed_at timestamptz not null default now(),
  primary key (post_id, user_id)
);

create index if not exists study_posts_created_at_idx on public.study_posts(created_at desc);
create index if not exists study_posts_author_idx on public.study_posts(author_id, created_at desc);
create index if not exists post_comments_post_time_idx on public.post_comments(post_id, created_at);
create index if not exists post_likes_user_idx on public.post_likes(user_id);
create index if not exists post_views_user_idx on public.post_views(user_id);

alter table public.study_posts enable row level security;
alter table public.post_likes enable row level security;
alter table public.post_comments enable row level security;
alter table public.post_views enable row level security;

drop policy if exists "signed in students read shared notes" on public.study_posts;
create policy "signed in students read shared notes"
on public.study_posts for select to authenticated using (true);
drop policy if exists "students publish own notes" on public.study_posts;
create policy "students publish own notes"
on public.study_posts for insert to authenticated with check (author_id = (select auth.uid()));
drop policy if exists "students edit own shared notes" on public.study_posts;
create policy "students edit own shared notes"
on public.study_posts for update to authenticated
using (author_id = (select auth.uid()))
with check (author_id = (select auth.uid()));
drop policy if exists "students delete own shared notes" on public.study_posts;
create policy "students delete own shared notes"
on public.study_posts for delete to authenticated using (author_id = (select auth.uid()));

drop policy if exists "signed in students read note likes" on public.post_likes;
create policy "signed in students read note likes"
on public.post_likes for select to authenticated using (true);
drop policy if exists "students like notes as themselves" on public.post_likes;
create policy "students like notes as themselves"
on public.post_likes for insert to authenticated with check (user_id = (select auth.uid()));
drop policy if exists "students remove own note likes" on public.post_likes;
create policy "students remove own note likes"
on public.post_likes for delete to authenticated using (user_id = (select auth.uid()));

drop policy if exists "signed in students read note comments" on public.post_comments;
create policy "signed in students read note comments"
on public.post_comments for select to authenticated using (true);
drop policy if exists "students comment as themselves" on public.post_comments;
create policy "students comment as themselves"
on public.post_comments for insert to authenticated with check (user_id = (select auth.uid()));
drop policy if exists "students delete own comments" on public.post_comments;
create policy "students delete own comments"
on public.post_comments for delete to authenticated using (user_id = (select auth.uid()));

drop policy if exists "signed in students read note view totals" on public.post_views;
create policy "signed in students read note view totals"
on public.post_views for select to authenticated using (true);
drop policy if exists "students record own note views" on public.post_views;
create policy "students record own note views"
on public.post_views for insert to authenticated with check (user_id = (select auth.uid()));

grant usage on schema public to authenticated;

-- Explicit Data API privileges for SQL-created public tables.
grant select, insert, update on public.profiles to authenticated;
grant select, insert, update on public.student_private_profiles to authenticated;
grant select, insert, delete on public.friendships to authenticated;
grant select, insert on public.direct_messages to authenticated;

grant select, insert, update, delete on public.study_posts to authenticated;
grant select, insert, delete on public.post_likes to authenticated;
grant select, insert, delete on public.post_comments to authenticated;
grant select, insert on public.post_views to authenticated;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('studyverse-notes','studyverse-notes',false,5242880,array['image/jpeg','image/png','image/webp'])
on conflict (id) do update
set public=false, file_size_limit=5242880, allowed_mime_types=array['image/jpeg','image/png','image/webp'];

drop policy if exists "students can view shared study note photos" on storage.objects;
create policy "students can view shared study note photos"
on storage.objects for select to authenticated using (bucket_id='studyverse-notes');
drop policy if exists "students upload study photos into own folder" on storage.objects;
create policy "students upload study photos into own folder"
on storage.objects for insert to authenticated
with check (bucket_id='studyverse-notes' and (storage.foldername(name))[1] = (select auth.uid()::text));
drop policy if exists "students delete own study photos" on storage.objects;
create policy "students delete own study photos"
on storage.objects for delete to authenticated
using (bucket_id='studyverse-notes' and owner_id = (select auth.uid()::text));

