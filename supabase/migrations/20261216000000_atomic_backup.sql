-- Older installations did not have a tag modification timestamp.
alter table public.tags add column if not exists updated_at_ms bigint;
update public.tags set updated_at_ms = created_at_ms where updated_at_ms is null;
alter table public.tags alter column updated_at_ms set not null;
grant select, insert, update, delete on public.accounts, public.tags,
  public.transactions, public.transaction_tags to authenticated;

-- Each call runs in one transaction as the signed-in user under existing RLS.
-- Compare timestamps inside ON CONFLICT while holding the row lock.
create or replace function public.save_finance_row(kind text, payload jsonb, tag_ids uuid[])
returns boolean language plpgsql security invoker set search_path = '' as $$
declare
  row_id uuid := (payload->>'id')::uuid;
  created bigint := (payload->>'created_at_ms')::bigint;
  modified bigint := (payload->>'updated_at_ms')::bigint;
  src uuid := (payload->>'source_account_id')::uuid;
  dst uuid := (payload->>'destination_account_id')::uuid;
begin
  if auth.uid() is null then raise exception 'Sign in required'; end if;
  case kind
    when 'accounts' then
      insert into public.accounts as a
        (id,name,institution,account_type,identifier_suffix,is_owned_by_user,created_at_ms,updated_at_ms)
      values (row_id,payload->>'name',coalesce(payload->>'institution',''),
        coalesce(payload->>'account_type',''),coalesce(payload->>'identifier_suffix',''),
        coalesce((payload->>'is_owned_by_user')::boolean,true),created,modified)
      on conflict (id) do update set name=excluded.name,institution=excluded.institution,
        account_type=excluded.account_type,identifier_suffix=excluded.identifier_suffix,
        is_owned_by_user=excluded.is_owned_by_user,updated_at_ms=excluded.updated_at_ms
      where a.updated_at_ms <= excluded.updated_at_ms;
      return found;
    when 'tags' then
      insert into public.tags as t (id,name,created_at_ms,updated_at_ms)
      values (row_id,payload->>'name',created,modified)
      on conflict (id) do update set name=excluded.name,updated_at_ms=excluded.updated_at_ms
      where t.updated_at_ms <= excluded.updated_at_ms;
      return found;
    when 'transactions' then
      if (src is not null and not exists (select from public.accounts where id=src))
        or (dst is not null and not exists (select from public.accounts where id=dst))
        or tag_ids is null then raise exception 'Missing account or tag list'; end if;
      insert into public.transactions as t
        (id,type,amount,date_time_ms,description,counterparty,source_account_id,
         destination_account_id,created_at_ms,updated_at_ms)
      values (row_id,payload->>'type',(payload->>'amount')::bigint,(payload->>'date_time_ms')::bigint,
        coalesce(payload->>'description',''),coalesce(payload->>'counterparty',''),src,dst,created,modified)
      on conflict (id) do update set type=excluded.type,amount=excluded.amount,
        date_time_ms=excluded.date_time_ms,description=excluded.description,
        counterparty=excluded.counterparty,source_account_id=excluded.source_account_id,
        destination_account_id=excluded.destination_account_id,updated_at_ms=excluded.updated_at_ms
      where t.updated_at_ms <= excluded.updated_at_ms;
      if not found then return false; end if;
      delete from public.transaction_tags where transaction_id=row_id;
      insert into public.transaction_tags(transaction_id, tag_id)
        select distinct row_id, unnest(tag_ids);
      return true;
    else raise exception 'Unsupported backup record';
  end case;
end;
$$;
revoke execute on function public.save_finance_row(text,jsonb,uuid[]) from public, anon;
grant execute on function public.save_finance_row(text,jsonb,uuid[]) to authenticated;

-- Evaluate auth.uid() once per statement. Retain both owner checks on links.
alter policy accounts_owner_all on public.accounts to authenticated
  using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()));
alter policy tags_owner_all on public.tags to authenticated
  using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()));
alter policy transactions_owner_all on public.transactions to authenticated
  using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()));
alter policy transaction_tags_owner_all on public.transaction_tags to authenticated
  using (
    exists (select from public.transactions t where t.id=transaction_id and t.owner_id=(select auth.uid()))
    and exists (select from public.tags g where g.id=tag_id and g.owner_id=(select auth.uid()))
  )
  with check (
    exists (select from public.transactions t where t.id=transaction_id and t.owner_id=(select auth.uid()))
    and exists (select from public.tags g where g.id=tag_id and g.owner_id=(select auth.uid()))
  );
