-- Run as authenticated with a disposable signed-in test identity.
begin;
do $$
declare
  account_id uuid := gen_random_uuid();
  label_id uuid := gen_random_uuid();
  tx_id uuid := gen_random_uuid();
  base jsonb := '{"created_at_ms":1,"updated_at_ms":10}';
  tx jsonb := base || jsonb_build_object('id',tx_id,'type','EXPENSE','amount',29000,
    'source_account_id',account_id,'date_time_ms',1);
begin
  perform public.save_finance_row('accounts',base || jsonb_build_object('id',account_id,'name','demo'),'{}');
  perform public.save_finance_row('tags',base || jsonb_build_object('id',label_id,'name',label_id::text),'{}');
  perform public.save_finance_row('transactions',tx,array[label_id]);
  if public.save_finance_row('transactions',tx || '{"updated_at_ms":9,"amount":1}','{}')
    then raise exception 'stale write accepted'; end if;
  begin
    perform public.save_finance_row('transactions',tx || '{"amount":2}',array[gen_random_uuid()]);
    raise exception 'invalid link accepted';
  exception when foreign_key_violation or insufficient_privilege then null;
  end;
  if not exists(select from public.transactions t join public.transaction_tags l on t.id=l.transaction_id
    where t.id=tx_id and t.amount=29000 and l.tag_id=label_id) then raise exception 'lost row or links'; end if;
  if not public.save_finance_row('transactions',tx || '{"amount":3}','{}')
    then raise exception 'tie failed'; end if;
  if exists(select from public.transaction_tags where transaction_id=tx_id)
    then raise exception 'tie or link removal failed'; end if;
end $$;
rollback;
