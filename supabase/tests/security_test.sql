-- Testes de segurança (RLS, validação, partilhas). Executar como postgres.
-- O bloco termina com uma exceção que mostra o resumo e reverte todas as alterações de teste.
create temp table t_results (n serial, test text, ok boolean, info text);
grant all on t_results to authenticated;
grant usage on sequence t_results_n_seq to authenticated;

create or replace function pg_temp.as_user(uid text, role text default 'parent') returns void language plpgsql as $$
begin
  perform set_config('request.jwt.claims', json_build_object('sub', uid, 'role', 'authenticated', 'email', uid || '@t',
    'app_metadata', json_build_object('role', role))::text, true);
  execute 'set local role authenticated';
end $$;

create or replace function pg_temp.t_check(name text, ok boolean, info text default '') returns void language sql as $$
  insert into t_results (test, ok, info) values (name, ok, info)
$$;

do $$
declare
  a text := '00000000-0000-0000-0000-00000000000a';
  b text := '00000000-0000-0000-0000-00000000000b';
  c text := '00000000-0000-0000-0000-00000000000c';
  child jsonb := '{"id":"child-1","userId":"x","fullName":"Criança Teste","birthDate":"2025-01-15","gender":"F","bloodType":"","allergies":"","chronicConditions":"","emergencyContactName":"Mãe","emergencyContactPhone":"+244900000000","secondaryContactName":"","secondaryContactPhone":"","healthCenter":"","photoUri":"","updatedAt":0}';
  vac jsonb := '{"id":"vac-1","userId":"","childId":"child-1","vaccineCode":"BCG","vaccineName":"BCG","doseLabel":"Única","targetAgeMonths":0,"status":"UPCOMING","scheduledDate":"2025-01-15","administeredDate":"","batchNumber":"","manufacturer":"","healthPost":"","vaccinatorName":"","notes":"","updatedAt":0}';
  share jsonb; snap jsonb; n int; uid_in_json text; pid text;
begin
  insert into auth.users (id, instance_id, aud, role, email, raw_app_meta_data, raw_user_meta_data, created_at, updated_at)
  values
   ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', 'pais@teste.ao', '{}', '{}', now(), now()),
   ('00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', 'pediatra@teste.ao', '{"role":"pediatrician"}', '{}', now(), now()),
   ('00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', 'intruso@teste.ao', '{}', '{}', now(), now());

  -- 1. Titular cria criança e vacina
  perform pg_temp.as_user(a);
  insert into public.records (kind, id, data) values ('CHILD', 'child-1', child);
  select data->>'userId' into uid_in_json from public.records where kind = 'CHILD' and id = 'child-1';
  perform pg_temp.t_check('userId forjado é substituído pelo dono', uid_in_json = a, uid_in_json);
  insert into public.records (kind, id, data) values ('VACCINE', 'vac-1', vac);
  perform pg_temp.t_check('titular cria registos', true);

  begin
    insert into public.records (kind, id, data) values ('CHILD', 'child-2', child || '{"id":"child-2","isAdmin":true}');
    perform pg_temp.t_check('campo desconhecido rejeitado', false);
  exception when others then perform pg_temp.t_check('campo desconhecido rejeitado', true, sqlerrm); end;

  begin
    insert into public.records (kind, id, data) values ('VACCINE', 'vac-x', vac || '{"id":"vac-x","childId":"nao-existe"}');
    perform pg_temp.t_check('registo sem criança rejeitado', false);
  exception when others then perform pg_temp.t_check('registo sem criança rejeitado', true, sqlerrm); end;

  begin
    insert into public.records (kind, id, data) values ('VACCINE', 'vac-y', vac || '{"id":"vac-y","status":"HACKED"}');
    perform pg_temp.t_check('enumeração validada', false);
  exception when others then perform pg_temp.t_check('enumeração validada', true, sqlerrm); end;

  begin
    insert into public.records (owner, kind, id, data) values (c::uuid, 'CHILD', 'child-9', child || '{"id":"child-9"}');
    perform pg_temp.t_check('não grava em nome de outro', false);
  exception when others then perform pg_temp.t_check('não grava em nome de outro', true, sqlerrm); end;

  begin
    perform public.create_share('child-1', 'Dra. Teste', array['vacinas'], 24);
    perform pg_temp.t_check('partilha exige consentimento', false);
  exception when others then perform pg_temp.t_check('partilha exige consentimento', true, sqlerrm); end;

  insert into public.records (kind, id, data) values ('CONSENT', 'consent_clinical_share',
    '{"id":"consent_clinical_share","title":"Partilha","description":"","granted":true,"updatedAtLabel":""}');
  share := public.create_share('child-1', 'Dra. Teste', array['vacinas','crescimento','hack'], 24);
  perform pg_temp.t_check('partilha criada com código de 24 caracteres', length(share->>'token') = 24, share->>'token');
  execute 'reset role';

  -- 2. Intruso (titular de outra conta)
  perform pg_temp.as_user(c);
  select count(*) into n from public.records;
  perform pg_temp.t_check('outra conta não vê registos alheios', n = 0, n::text);
  select count(*) into n from public.audit_logs;
  perform pg_temp.t_check('outra conta não vê auditoria alheia', n = 0, n::text);
  update public.records set data = data where kind = 'CHILD';
  get diagnostics n = row_count;
  perform pg_temp.t_check('outra conta não altera registos alheios', n = 0, n::text);
  begin
    perform public.redeem_share(share->>'token');
    perform pg_temp.t_check('pais não podem usar códigos de partilha', false);
  exception when others then perform pg_temp.t_check('pais não podem usar códigos de partilha', true, sqlerrm); end;
  execute 'reset role';

  -- 3. Pediatra verificado
  perform pg_temp.as_user(b, 'pediatrician');
  begin
    perform public.redeem_share('CS-0000-0000-0000-0000-0000-0000');
    perform pg_temp.t_check('código errado rejeitado', false);
  exception when others then perform pg_temp.t_check('código errado rejeitado', true, sqlerrm); end;
  snap := public.redeem_share('cs-' || lower(share->>'token'));
  perform pg_temp.t_check('pediatra acede com código', snap->'child'->>'fullName' = 'Criança Teste');
  perform pg_temp.t_check('só módulos autorizados', jsonb_array_length(snap->'vaccines') = 1 and jsonb_array_length(snap->'consultations') = 0);
  perform pg_temp.t_check('contactos ocultos sem módulo emergência', snap->'child'->>'emergencyContactPhone' = '');
  pid := public.professional_write(share->>'token', 'growth', '{"weightKg":9.5,"heightCm":75,"ageMonths":10,"hack":1}');
  perform pg_temp.t_check('pediatra regista crescimento autorizado', pid is not null, pid);
  begin
    perform public.professional_write(share->>'token', 'consultation', '{"diagnosis":"x"}');
    perform pg_temp.t_check('módulo não autorizado rejeitado', false);
  exception when others then perform pg_temp.t_check('módulo não autorizado rejeitado', true, sqlerrm); end;
  select count(*) into n from public.records;
  perform pg_temp.t_check('pediatra não lê a tabela diretamente', n = 0, n::text);
  execute 'reset role';

  -- 4. Titular vê auditoria e revoga
  perform pg_temp.as_user(a);
  select count(*) into n from public.audit_logs where action = 'Consulta por profissional';
  perform pg_temp.t_check('acesso profissional auditado', n = 1, n::text);
  select count(*) into n from public.records where kind = 'GROWTH' and data->>'hack' is null;
  perform pg_temp.t_check('campos extra do profissional descartados', n = 1, n::text);
  perform public.revoke_share(share->>'shareId');
  execute 'reset role';
  perform pg_temp.as_user(b, 'pediatrician');
  begin
    perform public.redeem_share(share->>'token');
    perform pg_temp.t_check('código revogado deixa de funcionar', false);
  exception when others then perform pg_temp.t_check('código revogado deixa de funcionar', true, sqlerrm); end;
  execute 'reset role';

  -- 5. Lápide e eliminação de conta
  perform pg_temp.as_user(a);
  update public.records set deleted = true where kind = 'VACCINE' and id = 'vac-1';
  select count(*) into n from public.records where kind = 'VACCINE' and id = 'vac-1' and deleted and data = '{}'::jsonb;
  perform pg_temp.t_check('remoção apaga o conteúdo clínico', n = 1, n::text);
  perform public.delete_my_account();
  execute 'reset role';
  select count(*) into n from public.records where owner = a::uuid;
  perform pg_temp.t_check('eliminação de conta apaga tudo', n = 0 and not exists (select 1 from auth.users where id = a::uuid), n::text);

  -- A exceção final reverte TODAS as alterações deste bloco (utilizadores e dados de teste).
  raise exception E'RESULTADOS (revertidos)\n%', (select string_agg(r.n || '. ' || case when r.ok then 'OK   ' else 'FALHA' end || ' ' || r.test || coalesce(' — ' || left(r.info, 70), ''), E'\n' order by r.n) from t_results r);
end $$;

