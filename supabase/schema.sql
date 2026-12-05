create extension if not exists postgis with schema extensions;

-- shortcut: en stored as jsonb and artist_bio inline; split only if adding a 3rd language or artist profile pages
create table if not exists public.artworks (
                                               id uuid primary key default gen_random_uuid(),
    collections text[] not null default '{}',
    type text,
    title text not null,
    artist text,
    year text,
    material text,
    dimensions text,
    context text,
    location geography(Point, 4326),
    address text,
    location_code text,
    entry_type text,
    accessibility text,
    public_transport text,
    web_links text[] not null default '{}',
    description text,
    artist_bio text,
    video_url text,
    en jsonb,
    updated_at timestamptz not null default now()
    );

create table if not exists public.artwork_images (
                                                     id uuid primary key default gen_random_uuid(),
    artwork_id uuid not null references public.artworks(id) on delete cascade,
    image_path text not null,
    caption text,
    sort_order integer not null default 0
    );

create index if not exists artworks_location_idx
    on public.artworks using gist (location);

create index if not exists artwork_images_artwork_order_idx
    on public.artwork_images (artwork_id, sort_order);

alter table public.artworks enable row level security;
alter table public.artwork_images enable row level security;

drop policy if exists "Public read artworks" on public.artworks;
create policy "Public read artworks"
  on public.artworks
  for select
                      to anon, authenticated
                      using (true);

drop policy if exists "Public read artwork images" on public.artwork_images;
create policy "Public read artwork images"
  on public.artwork_images
  for select
                      to anon, authenticated
                      using (true);

create or replace function public.nearby_artworks(
  user_lat double precision,
  user_lng double precision,
  radius_meters double precision default 500
)
returns table (
  id uuid,
  collections text[],
  type text,
  title text,
  title_en text,
  artist text,
  address text,
  cover_image_path text,
  lat double precision,
  lng double precision,
  distance_meters double precision
)
language sql
stable
set search_path = public, extensions
as $$
select
    a.id,
    a.collections,
    a.type,
    a.title,
    a.en->>'title' as title_en,
    a.artist,
    a.address,
    (
    select i.image_path
    from public.artwork_images i
    where i.artwork_id = a.id
    order by i.sort_order asc
    limit 1
    ) as cover_image_path,
    st_y(a.location::geometry) as lat,
    st_x(a.location::geometry) as lng,
    st_distance(
    a.location,
    st_setsrid(st_makepoint(user_lng, user_lat), 4326)::geography
    ) as distance_meters
from public.artworks a
where a.location is not null
  and st_dwithin(
    a.location,
    st_setsrid(st_makepoint(user_lng, user_lat), 4326)::geography,
    radius_meters
    )
order by distance_meters asc;
$$;