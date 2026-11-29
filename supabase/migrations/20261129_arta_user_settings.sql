-- ARTA account settings preferences (run once in Supabase SQL Editor).
-- This migration stores user-owned preferences only; it does not expose admin/session controls.
create table if not exists public.user_settings (
    user_id uuid primary key references auth.users(id) on delete cascade,
    notifications_enabled boolean not null default true,
    read_receipts_enabled boolean not null default true,
    show_online_status boolean not null default true,
    allow_message_requests boolean not null default true,
    updated_at timestamptz not null default now()
);

alter table public.user_settings enable row level security;

drop policy if exists "ARTA users can read own settings" on public.user_settings;
create policy "ARTA users can read own settings"
on public.user_settings for select
to authenticated
using (user_id = auth.uid());

drop policy if exists "ARTA users can create own settings" on public.user_settings;
create policy "ARTA users can create own settings"
on public.user_settings for insert
to authenticated
with check (user_id = auth.uid());

drop policy if exists "ARTA users can update own settings" on public.user_settings;
create policy "ARTA users can update own settings"
on public.user_settings for update
to authenticated
using (user_id = auth.uid())
with check (user_id = auth.uid());

grant select, insert, update on public.user_settings to authenticated;

create or replace function public.arta_touch_user_settings_updated_at()
returns trigger
language plpgsql
as $$
begin
    new.updated_at = now();
    return new;
end;
$$;

drop trigger if exists arta_user_settings_updated_at on public.user_settings;
create trigger arta_user_settings_updated_at
before update on public.user_settings
for each row execute function public.arta_touch_user_settings_updated_at();
