-- Profile photo sync.
-- Each person's photo lives in the private "avatars" bucket at avatars/<user id>/avatar.jpg.
-- avatar_version changes whenever the photo does, so other devices (which listen to
-- profiles in realtime) know to download it. Null means no photo.

alter table public.profiles add column if not exists avatar_version bigint;

-- Only the owner can see or change files in their own folder of the avatars bucket.
create policy "Owners read their avatar"
  on storage.objects for select to authenticated
  using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

create policy "Owners upload their avatar"
  on storage.objects for insert to authenticated
  with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

create policy "Owners replace their avatar"
  on storage.objects for update to authenticated
  using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text)
  with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

create policy "Owners delete their avatar"
  on storage.objects for delete to authenticated
  using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);
