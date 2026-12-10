-- StudyVerse hosted-backend schema (Supabase/Postgres).
-- Run this file in the SQL Editor of a Supabase project after enabling Auth.
create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  display_name text not null,
  class_level text not null default 'Class 10',
  avatar_url text,
  created_at timestamptz not null default now()
);

-- Public directory fields only. Contact details stay in Supabase Auth.
alter table public.profiles add column if not exists username text;
create unique index if not exists profiles_username_lower_uidx
  on public.profiles (lower(username)) where username is not null;
create index if not exists profiles_username_search_idx on public.profiles (username);

-- Age is private and readable only by its owner; students are minors in many classes.
create table if not exists public.student_private_profiles (
  id uuid primary key references public.profiles(id) on delete cascade,
  age integer not null check (age between 10 and 25),
  updated_at timestamptz not null default now()
);

create table if not exists public.study_notes (
  id uuid primary key default gen_random_uuid(),
  author_id uuid not null references public.profiles(id) on delete cascade,
  title text not null,
  class_level text not null,
  subject text not null,
  chapter text not null,
  body text not null,
  resource_url text,
  is_published boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.study_groups (
  id uuid primary key default gen_random_uuid(),
  created_by uuid not null references public.profiles(id) on delete cascade,
  name text not null,
  description text not null default '',
  class_level text not null default 'All classes',
  is_public boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.group_members (
  group_id uuid not null references public.study_groups(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  role text not null default 'member' check (role in ('owner', 'moderator', 'member')),
  joined_at timestamptz not null default now(),
  primary key (group_id, user_id)
);

create table if not exists public.group_messages (
  id uuid primary key default gen_random_uuid(),
  group_id uuid not null references public.study_groups(id) on delete cascade,
  sender_id uuid not null references public.profiles(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 10000),
  attachment_url text,
  created_at timestamptz not null default now()
);

create table if not exists public.direct_messages (
  id uuid primary key default gen_random_uuid(),
  sender_id uuid not null references public.profiles(id) on delete cascade,
  recipient_id uuid not null references public.profiles(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 10000),
  created_at timestamptz not null default now(),
  constraint direct_message_not_self check (sender_id <> recipient_id)
);

create table if not exists public.friendships (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  friend_id uuid not null references public.profiles(id) on delete cascade,
  status text not null default 'accepted' check (status in ('pending', 'accepted', 'blocked')),
  created_at timestamptz not null default now(),
  constraint friendship_not_self check (user_id <> friend_id),
  constraint friendship_unique_pair unique (user_id, friend_id)
);

create table if not exists public.saved_notes (
  user_id uuid not null references public.profiles(id) on delete cascade,
  note_id uuid not null references public.study_notes(id) on delete cascade,
  saved_at timestamptz not null default now(),
  primary key (user_id, note_id)
);

create index if not exists study_notes_chapter_idx on public.study_notes(class_level, subject, chapter);
create index if not exists study_notes_author_idx on public.study_notes(author_id);
create index if not exists group_messages_group_time_idx on public.group_messages(group_id, created_at);
create index if not exists direct_messages_participants_idx on public.direct_messages(sender_id, recipient_id, created_at);
create index if not exists friendships_user_idx on public.friendships(user_id, status);
create index if not exists friendships_friend_idx on public.friendships(friend_id, status);

alter table public.profiles enable row level security;
alter table public.student_private_profiles enable row level security;
alter table public.study_notes enable row level security;
alter table public.study_groups enable row level security;
alter table public.group_members enable row level security;
alter table public.group_messages enable row level security;
alter table public.direct_messages enable row level security;
alter table public.friendships enable row level security;
alter table public.saved_notes enable row level security;

drop policy if exists "profiles visible to signed-in students" on public.profiles;
create policy "profiles visible to signed-in students"
on public.profiles for select to authenticated using (true);
drop policy if exists "students create own profile" on public.profiles;
create policy "students create own profile"
on public.profiles for insert to authenticated with check (id = auth.uid());
drop policy if exists "students update own profile" on public.profiles;
create policy "students update own profile"
on public.profiles for update to authenticated using (id = auth.uid()) with check (id = auth.uid());


drop policy if exists "students read own private profile" on public.student_private_profiles;
create policy "students read own private profile"
on public.student_private_profiles for select to authenticated using (id = auth.uid());
drop policy if exists "students create own private profile" on public.student_private_profiles;
create policy "students create own private profile"
on public.student_private_profiles for insert to authenticated with check (id = auth.uid());
drop policy if exists "students update own private profile" on public.student_private_profiles;
create policy "students update own private profile"
on public.student_private_profiles for update to authenticated using (id = auth.uid()) with check (id = auth.uid());

drop policy if exists "published notes readable by students" on public.study_notes;
create policy "published notes readable by students"
on public.study_notes for select to authenticated using (is_published or author_id = auth.uid());
drop policy if exists "students publish their own notes" on public.study_notes;
create policy "students publish their own notes"
on public.study_notes for insert to authenticated with check (author_id = auth.uid());
drop policy if exists "authors update their notes" on public.study_notes;
create policy "authors update their notes"
on public.study_notes for update to authenticated using (author_id = auth.uid()) with check (author_id = auth.uid());
drop policy if exists "authors delete their notes" on public.study_notes;
create policy "authors delete their notes"
on public.study_notes for delete to authenticated using (author_id = auth.uid());

drop policy if exists "public groups and own groups readable" on public.study_groups;
create policy "public groups and own groups readable"
on public.study_groups for select to authenticated using (is_public or created_by = auth.uid());
drop policy if exists "students create groups" on public.study_groups;
create policy "students create groups"
on public.study_groups for insert to authenticated with check (created_by = auth.uid());
drop policy if exists "group owners update groups" on public.study_groups;
create policy "group owners update groups"
on public.study_groups for update to authenticated using (created_by = auth.uid()) with check (created_by = auth.uid());
drop policy if exists "group owners delete groups" on public.study_groups;
create policy "group owners delete groups"
on public.study_groups for delete to authenticated using (created_by = auth.uid());

drop policy if exists "members can view group membership" on public.group_members;
create policy "members can view group membership"
on public.group_members for select to authenticated using (
  user_id = auth.uid() or exists (
    select 1 from public.study_groups g where g.id = group_id and g.created_by = auth.uid()
  )
);
drop policy if exists "students join open groups or owners add members" on public.group_members;
create policy "students join open groups or owners add members"
on public.group_members for insert to authenticated with check (
  user_id = auth.uid() and exists (
    select 1 from public.study_groups g where g.id = group_id and (g.is_public or g.created_by = auth.uid())
  )
);
drop policy if exists "members may leave or owners remove members" on public.group_members;
create policy "members may leave or owners remove members"
on public.group_members for delete to authenticated using (
  user_id = auth.uid() or exists (
    select 1 from public.study_groups g where g.id = group_id and g.created_by = auth.uid()
  )
);

drop policy if exists "group members read messages" on public.group_messages;
create policy "group members read messages"
on public.group_messages for select to authenticated using (
  exists (select 1 from public.group_members gm where gm.group_id = group_id and gm.user_id = auth.uid())
);
drop policy if exists "group members send as themselves" on public.group_messages;
create policy "group members send as themselves"
on public.group_messages for insert to authenticated with check (
  sender_id = auth.uid() and exists (select 1 from public.group_members gm where gm.group_id = group_id and gm.user_id = auth.uid())
);
drop policy if exists "senders delete own group messages" on public.group_messages;
create policy "senders delete own group messages"
on public.group_messages for delete to authenticated using (sender_id = auth.uid());

drop policy if exists "direct message participants read" on public.direct_messages;
create policy "direct message participants read"
on public.direct_messages for select to authenticated using (sender_id = auth.uid() or recipient_id = auth.uid());
drop policy if exists "students send direct messages as themselves" on public.direct_messages;
create policy "students send direct messages as themselves"
on public.direct_messages for insert to authenticated with check (
  sender_id = auth.uid() and exists (
    select 1 from public.friendships f
    where f.status = 'accepted'
      and ((f.user_id = auth.uid() and f.friend_id = recipient_id)
        or (f.friend_id = auth.uid() and f.user_id = recipient_id))
  )
);

drop policy if exists "students manage their friendships" on public.friendships;
create policy "students manage their friendships"
on public.friendships for select to authenticated using (user_id = auth.uid() or friend_id = auth.uid());
drop policy if exists "students add a friend" on public.friendships;
create policy "students add a friend"
on public.friendships for insert to authenticated with check (user_id = auth.uid() and status = 'accepted');
drop policy if exists "students remove own friendships" on public.friendships;
create policy "students remove own friendships"
on public.friendships for delete to authenticated using (user_id = auth.uid());

drop policy if exists "students manage their saved notes" on public.saved_notes;
create policy "students manage their saved notes"
on public.saved_notes for all to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());


-- Social notes feed migration (also supplied separately for incremental setup).

-- Explicit Data API privileges for SQL-created public tables.
grant select, insert, update on public.profiles to authenticated;
grant select, insert, update on public.student_private_profiles to authenticated;
grant select, insert, delete on public.friendships to authenticated;
grant select, insert on public.direct_messages to authenticated;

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

