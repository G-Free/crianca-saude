-- CriançaSaúde — esquema principal (Supabase / Postgres)
--
-- Princípios:
-- * Cada família só acede às suas linhas (RLS por auth.uid()).
-- * Os registos clínicos são JSON validados por lista branca (public.record_schema).
-- * updated_at é sempre o relógio do servidor; remoções são "lápides" (deleted = true) para sincronizar.
-- * Partilhas, papéis profissionais, auditoria e limites de pedidos só via funções SECURITY DEFINER.

create extension if not exists pgcrypto with schema extensions;

-- ---------------------------------------------------------------------------
-- Lista branca de campos por tipo de registo (preenchida pela migração 0002)
-- ---------------------------------------------------------------------------
create table public.record_schema (
  kind text not null,
  field text not null,
  json_type text not null check (json_type in ('string', 'number', 'boolean', 'array')),
  max_len int,
  allowed text[],
  primary key (kind, field)
);
alter table public.record_schema enable row level security;
-- Sem políticas: inacessível pela API (usada apenas pelo gatilho).

-- ---------------------------------------------------------------------------
-- Registos clínicos
-- ---------------------------------------------------------------------------
create table public.records (
  owner uuid not null default auth.uid() references auth.users (id) on delete cascade,
  kind text not null check (kind in ('CHILD','VACCINE','GROWTH','MEDICATION','CONSULTATION','EXAM','DIARY','GOAL','DOCTOR','MILESTONE','ROUTINE','HISTORY','CONSENT')),
  id text not null check (id ~ '^[A-Za-z0-9_-]{1,128}$'),
  child_id text not null default '' check (length(child_id) <= 128),
  data jsonb not null default '{}'::jsonb,
  deleted boolean not null default false,
  updated_at timestamptz not null default now(),
  updated_by uuid,
  primary key (owner, kind, id)
);
create index records_owner_updated_idx on public.records (owner, updated_at);
create index records_owner_child_idx on public.records (owner, child_id, kind);

alter table public.records enable row level security;
create policy "records: dono lê" on public.records for select to authenticated using (owner = (select auth.uid()));
create policy "records: dono cria" on public.records for insert to authenticated with check (owner = (select auth.uid()));
create policy "records: dono altera" on public.records for update to authenticated
  using (owner = (select auth.uid())) with check (owner = (select auth.uid()));
-- Sem DELETE para clientes: as remoções são lápides; a eliminação da conta apaga tudo em cascata.

create or replace function public.validate_record() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  k text;
  v jsonb;
  s record;
  child_bound boolean := new.kind in ('VACCINE','GROWTH','MEDICATION','CONSULTATION','EXAM','DIARY','GOAL','MILESTONE','ROUTINE','HISTORY');
begin
  if tg_op = 'UPDATE' and (new.owner <> old.owner or new.kind <> old.kind or new.id <> old.id) then
    raise exception 'chave imutável' using errcode = '42501';
  end if;
  new.updated_at := clock_timestamp();
  new.updated_by := auth.uid();

  if new.deleted then
    new.data := '{}'::jsonb;          -- lápide sem conteúdo clínico
    return new;
  end if;

  if jsonb_typeof(new.data) <> 'object' then
    raise exception 'dados inválidos' using errcode = '22023';
  end if;
  if octet_length(new.data::text) > 20000 then
    raise exception 'registo demasiado grande' using errcode = '22023';
  end if;
  if new.data->>'id' is distinct from new.id then
    raise exception 'id inconsistente' using errcode = '22023';
  end if;

  for k, v in select key, value from jsonb_each(new.data) loop
    select * into s from public.record_schema where kind = new.kind and field = k;
    if not found then
      raise exception 'campo não permitido: %', k using errcode = '22023';
    end if;
    if jsonb_typeof(v) <> s.json_type then
      raise exception 'tipo inválido: %', k using errcode = '22023';
    end if;
    if s.json_type = 'string' then
      if s.max_len is not null and length(v #>> '{}') > s.max_len then
        raise exception 'texto demasiado longo: %', k using errcode = '22023';
      end if;
      if s.allowed is not null and not ((v #>> '{}') = any (s.allowed)) then
        raise exception 'valor não permitido: %', k using errcode = '22023';
      end if;
    elsif s.json_type = 'array' then
      if jsonb_array_length(v) > 20 then
        raise exception 'lista demasiado longa: %', k using errcode = '22023';
      end if;
    end if;
  end loop;

  if new.kind = 'CHILD' then
    new.child_id := new.id;
    if coalesce(new.data->>'birthDate', '') !~ '^\d{4}-\d{2}-\d{2}$' or length(coalesce(new.data->>'fullName', '')) < 2 then
      raise exception 'criança inválida' using errcode = '22023';
    end if;
  elsif child_bound then
    new.child_id := coalesce(new.data->>'childId', '');
    if not exists (
      select 1 from public.records c
      where c.owner = new.owner and c.kind = 'CHILD' and c.id = new.child_id and not c.deleted
    ) then
      raise exception 'criança inexistente' using errcode = '23503';
    end if;
  else
    new.child_id := '';
  end if;

  -- userId no JSON é sempre o dono (não pode ser forjado).
  if new.data ? 'userId' then
    new.data := jsonb_set(new.data, '{userId}', to_jsonb(new.owner::text));
  end if;
  return new;
end $$;

create trigger records_validate before insert or update on public.records
  for each row execute function public.validate_record();

-- ---------------------------------------------------------------------------
-- Auditoria (só leitura para o titular)
-- ---------------------------------------------------------------------------
create table public.audit_logs (
  id bigint generated always as identity primary key,
  owner uuid not null references auth.users (id) on delete cascade,
  action text not null,
  actor_role text not null,
  actor_name text not null,
  child_id text not null default '',
  details text not null default '',
  at timestamptz not null default now()
);
create index audit_logs_owner_at_idx on public.audit_logs (owner, at desc);
alter table public.audit_logs enable row level security;
create policy "audit: dono lê" on public.audit_logs for select to authenticated using (owner = (select auth.uid()));

create or replace function public.app_role() returns text
language sql stable set search_path = '' as $$
  select coalesce(auth.jwt() -> 'app_metadata' ->> 'role', 'parent')
$$;

create or replace function public.role_label(r text) returns text
language sql immutable set search_path = '' as $$
  select case r when 'pediatrician' then 'Médico Pediatra' when 'nurse' then 'Enfermeiro(a)'
                when 'admin' then 'Administrador' else 'Titular da conta' end
$$;

create or replace function public.audit_record() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  actor uuid := auth.uid();
  op text;
begin
  if new.kind = 'CONSENT' then
    op := case when new.data->>'granted' = 'true' then 'Consentimento concedido' else 'Consentimento revogado' end;
  elsif new.deleted then
    op := 'Eliminação de registo';
  elsif tg_op = 'INSERT' then
    op := 'Criação de registo';
  else
    op := 'Alteração de registo';
  end if;
  insert into public.audit_logs (owner, action, actor_role, actor_name, child_id, details)
  values (
    new.owner,
    op || ' (' || lower(new.kind) || ')',
    case when actor = new.owner then 'Titular da conta' else public.role_label(public.app_role()) end,
    case when actor = new.owner then 'Titular' else coalesce(auth.jwt() ->> 'email', auth.jwt() ->> 'phone', 'Profissional') end,
    new.child_id,
    coalesce(new.data->>'title', new.data->>'vaccineName', new.data->>'specialty', '')
  );
  return null;
end $$;

create trigger records_audit after insert or update on public.records
  for each row execute function public.audit_record();

-- ---------------------------------------------------------------------------
-- Limites de pedidos (sem acesso direto)
-- ---------------------------------------------------------------------------
create table public.rate_limits (
  key text primary key,
  window_start timestamptz not null,
  count int not null
);
alter table public.rate_limits enable row level security;

create or replace function public.check_rate_limit(p_action text, p_max int, p_window_seconds int) returns void
language plpgsql security definer set search_path = '' as $$
declare
  k text := p_action || ':' || coalesce(auth.uid()::text, 'anon');
  r record;
begin
  select * into r from public.rate_limits where key = k for update;
  if not found or r.window_start < now() - make_interval(secs => p_window_seconds) then
    insert into public.rate_limits (key, window_start, count) values (k, now(), 1)
      on conflict (key) do update set window_start = now(), count = 1;
  elsif r.count >= p_max then
    raise exception 'Demasiados pedidos. Tente mais tarde.' using errcode = 'P0429';
  else
    update public.rate_limits set count = count + 1 where key = k;
  end if;
end $$;

-- ---------------------------------------------------------------------------
-- Partilha temporária com profissionais
-- ---------------------------------------------------------------------------
create table public.shares (
  hash text primary key,
  share_id text not null unique,
  owner uuid not null references auth.users (id) on delete cascade,
  child_id text not null,
  modules text[] not null,
  professional_title text not null,
  duration_hours int not null,
  expires_at timestamptz not null,
  revoked boolean not null default false,
  access_count int not null default 0,
  token_hint text not null,
  created_at timestamptz not null default now(),
  last_access_at timestamptz
);
create index shares_owner_idx on public.shares (owner);
alter table public.shares enable row level security;
-- O titular vê as suas partilhas através da vista abaixo (sem o hash).
create view public.my_shares with (security_invoker = true) as
  select share_id, child_id, modules, professional_title, duration_hours, expires_at, revoked, access_count, token_hint, created_at
  from public.shares;
create policy "shares: dono lê" on public.shares for select to authenticated using (owner = (select auth.uid()));

create or replace function public.normalize_share_token(p text) returns text
language sql immutable set search_path = '' as $$
  select translate(
    case when length(t) = 26 and left(t, 2) = 'CS' then substr(t, 3) else t end,
    'OIL', '011')
  from (select regexp_replace(upper(coalesce(p, '')), '[^A-Z0-9]', '', 'g') as t) s
$$;

create or replace function public.share_token_hash(token text) returns text
language sql immutable set search_path = '' as $$
  select encode(extensions.digest('cs-share:' || token, 'sha256'), 'hex')
$$;

create or replace function public.create_share(p_child_id text, p_professional_title text, p_modules text[], p_duration_hours int)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := auth.uid();
  alphabet text := '0123456789ABCDEFGHJKMNPQRSTVWXYZ';
  raw bytea := extensions.gen_random_bytes(15);
  bits bigint := 0; nbits int := 0; i int; token text := '';
  mods text[];
  hours int := least(greatest(coalesce(p_duration_hours, 24), 1), 168);
  h text; sid text; exp timestamptz;
  title text := left(btrim(coalesce(p_professional_title, '')), 120);
begin
  if uid is null then raise exception 'Sessão necessária.' using errcode = '28000'; end if;
  if title = '' then raise exception 'Indique o profissional.' using errcode = '22023'; end if;
  select array_agg(distinct m) into mods from unnest(p_modules) m
    where m in ('vacinas','crescimento','consultas','medicacao','exames','diario','antecedentes','emergencia');
  if mods is null then raise exception 'Escolha pelo menos um módulo.' using errcode = '22023'; end if;
  if not exists (select 1 from public.records where owner = uid and kind = 'CONSENT' and id = 'consent_clinical_share'
                 and not deleted and data->>'granted' = 'true') then
    raise exception 'Ative o consentimento de partilha com profissionais.' using errcode = 'P0001';
  end if;
  if not exists (select 1 from public.records where owner = uid and kind = 'CHILD' and id = p_child_id and not deleted) then
    raise exception 'Sincronize a criança antes de partilhar.' using errcode = 'P0001';
  end if;
  perform public.check_rate_limit('share', 20, 3600);

  -- 120 bits aleatórios em base32 Crockford (24 caracteres).
  for i in 0..14 loop
    bits := (bits << 8) | get_byte(raw, i);
    nbits := nbits + 8;
    while nbits >= 5 loop
      token := token || substr(alphabet, ((bits >> (nbits - 5)) & 31)::int + 1, 1);
      nbits := nbits - 5;
    end loop;
    bits := bits & ((1::bigint << nbits) - 1);
  end loop;

  h := public.share_token_hash(token);
  sid := left(h, 24);
  exp := now() + make_interval(hours => hours);
  insert into public.shares (hash, share_id, owner, child_id, modules, professional_title, duration_hours, expires_at, token_hint)
  values (h, sid, uid, p_child_id, mods, title, hours, exp, 'CS-…' || right(token, 4));
  insert into public.audit_logs (owner, action, actor_role, actor_name, child_id, details)
  values (uid, 'Partilha criada', 'Titular da conta', 'Titular', p_child_id, title || ' • ' || array_to_string(mods, ', ') || ' • ' || hours || 'h');
  return jsonb_build_object('shareId', sid, 'token', token, 'expiresAt', (extract(epoch from exp) * 1000)::bigint);
end $$;

create or replace function public.revoke_share(p_share_id text) returns void
language plpgsql security definer set search_path = '' as $$
declare s record;
begin
  update public.shares set revoked = true where share_id = p_share_id and owner = auth.uid() returning * into s;
  if not found then raise exception 'Partilha não encontrada.' using errcode = 'P0002'; end if;
  insert into public.audit_logs (owner, action, actor_role, actor_name, child_id, details)
  values (s.owner, 'Partilha revogada', 'Titular da conta', 'Titular', s.child_id, s.professional_title);
end $$;

create or replace function public.resolve_share(p_token text) returns public.shares
language plpgsql security definer set search_path = '' as $$
declare
  t text := public.normalize_share_token(p_token);
  s public.shares;
begin
  if public.app_role() not in ('pediatrician', 'nurse') then
    raise exception 'Disponível apenas para profissionais verificados.' using errcode = '42501';
  end if;
  perform public.check_rate_limit('redeem', 30, 900);
  if length(t) <> 24 or t !~ '^[0-9A-HJKMNP-TV-Z]+$' then
    raise exception 'Código inválido, expirado ou revogado.' using errcode = 'P0002';
  end if;
  select * into s from public.shares where hash = public.share_token_hash(t);
  if not found or s.revoked or s.expires_at < now() then
    raise exception 'Código inválido, expirado ou revogado.' using errcode = 'P0002';
  end if;
  return s;
end $$;

create or replace function public.redeem_share(p_token text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  s public.shares := public.resolve_share(p_token);
  child jsonb;
  result jsonb;
  module_kinds jsonb := '{"vacinas":"VACCINE","crescimento":"GROWTH","consultas":"CONSULTATION","medicacao":"MEDICATION","exames":"EXAM","diario":"DIARY","antecedentes":"HISTORY"}';
  key_for jsonb := '{"VACCINE":"vaccines","GROWTH":"growth","CONSULTATION":"consultations","MEDICATION":"medications","EXAM":"exams","DIARY":"diary","HISTORY":"history"}';
  m text; k text;
begin
  select data into child from public.records where owner = s.owner and kind = 'CHILD' and id = s.child_id and not deleted;
  if child is null then raise exception 'Registo indisponível.' using errcode = 'P0002'; end if;
  if not ('emergencia' = any (s.modules)) then
    child := child || jsonb_build_object('emergencyContactName', '', 'emergencyContactPhone', '', 'secondaryContactName', '', 'secondaryContactPhone', '');
  end if;
  child := child || jsonb_build_object('userId', '');

  result := jsonb_build_object('shareId', s.share_id, 'childId', s.child_id, 'modules', to_jsonb(s.modules),
    'expiresAt', (extract(epoch from s.expires_at) * 1000)::bigint, 'professionalTitle', s.professional_title, 'child', child,
    'vaccines', '[]'::jsonb, 'growth', '[]'::jsonb, 'consultations', '[]'::jsonb, 'medications', '[]'::jsonb,
    'exams', '[]'::jsonb, 'diary', '[]'::jsonb, 'history', '[]'::jsonb);
  foreach m in array s.modules loop
    k := module_kinds ->> m;
    continue when k is null;
    result := result || jsonb_build_object(key_for ->> k, coalesce((
      select jsonb_agg(r.data || jsonb_build_object('userId', '')) from public.records r
      where r.owner = s.owner and r.kind = k and r.child_id = s.child_id and not r.deleted), '[]'::jsonb));
  end loop;

  update public.shares set access_count = access_count + 1, last_access_at = now() where hash = s.hash;
  insert into public.audit_logs (owner, action, actor_role, actor_name, child_id, details)
  values (s.owner, 'Consulta por profissional', public.role_label(public.app_role()),
          coalesce(auth.jwt() ->> 'email', auth.jwt() ->> 'phone', 'Profissional'), s.child_id, 'Módulos: ' || array_to_string(s.modules, ', '));
  return result;
end $$;

create or replace function public.professional_write(p_token text, p_kind text, p_record jsonb) returns text
language plpgsql security definer set search_path = '' as $$
declare
  s public.shares := public.resolve_share(p_token);
  r text := public.app_role();
  v_kind text; v_module text; new_id text; existing jsonb; rec jsonb;
  today text := to_char(now() at time zone 'Africa/Luanda', 'YYYY-MM-DD');
begin
  case p_kind
    when 'consultation' then v_kind := 'CONSULTATION'; v_module := 'consultas';
    when 'medication' then v_kind := 'MEDICATION'; v_module := 'medicacao';
    when 'exam' then v_kind := 'EXAM'; v_module := 'exames';
    when 'vaccine' then v_kind := 'VACCINE'; v_module := 'vacinas';
    when 'growth' then v_kind := 'GROWTH'; v_module := 'crescimento';
    else raise exception 'Tipo de registo inválido.' using errcode = '22023';
  end case;
  if r = 'nurse' and v_kind not in ('VACCINE', 'GROWTH') then
    raise exception 'O seu perfil não pode criar este registo.' using errcode = '42501';
  end if;
  if not (v_module = any (s.modules)) then
    raise exception 'Módulo não autorizado pela família.' using errcode = '42501';
  end if;
  perform public.check_rate_limit('pwrite', 60, 3600);

  if v_kind = 'VACCINE' then
    new_id := p_record ->> 'id';
    select data into existing from public.records
      where owner = s.owner and kind = 'VACCINE' and id = new_id and child_id = s.child_id and not deleted;
    if existing is null then raise exception 'Vacina não encontrada.' using errcode = 'P0002'; end if;
    if coalesce(p_record ->> 'status', '') not in ('COMPLETED', 'UPCOMING', 'OVERDUE') then
      raise exception 'Estado de vacina inválido.' using errcode = '22023';
    end if;
    rec := existing || jsonb_build_object(
      'status', p_record ->> 'status',
      'administeredDate', case when p_record ->> 'status' = 'COMPLETED' then coalesce(nullif(p_record ->> 'administeredDate', ''), today) else '' end,
      'batchNumber', left(coalesce(p_record ->> 'batchNumber', ''), 50),
      'healthPost', left(coalesce(p_record ->> 'healthPost', ''), 150),
      'vaccinatorName', left(coalesce(p_record ->> 'vaccinatorName', ''), 100));
  else
    new_id := gen_random_uuid()::text;
    -- Só os campos do esquema são aceites (validados pelo gatilho); identidade imposta pelo servidor.
    rec := (select coalesce(jsonb_object_agg(e.key, e.value), '{}'::jsonb) from jsonb_each(p_record) e
            where exists (select 1 from public.record_schema rs where rs.kind = v_kind and rs.field = e.key))
           || jsonb_build_object('id', new_id, 'childId', s.child_id, 'userId', s.owner::text);
    if v_kind = 'GROWTH' and coalesce(rec ->> 'date', '') = '' then rec := rec || jsonb_build_object('date', today); end if;
    if v_kind = 'CONSULTATION' and coalesce(rec ->> 'date', '') = '' then rec := rec || jsonb_build_object('date', today); end if;
  end if;

  insert into public.records (owner, kind, id, child_id, data)
  values (s.owner, v_kind, new_id, s.child_id, rec)
  on conflict (owner, kind, id) do update set data = excluded.data, deleted = false;
  return new_id;
end $$;

-- ---------------------------------------------------------------------------
-- Directório: sugestões e reportes (só inserção; moderados pela equipa)
-- ---------------------------------------------------------------------------
create table public.facility_suggestions (
  id bigint generated always as identity primary key,
  submitted_by uuid not null default auth.uid() references auth.users (id) on delete cascade,
  payload jsonb not null check (octet_length(payload::text) <= 20000),
  status text not null default 'PENDENTE',
  created_at timestamptz not null default now()
);
alter table public.facility_suggestions enable row level security;
create policy "sugestões: inserir as próprias" on public.facility_suggestions for insert to authenticated
  with check (submitted_by = (select auth.uid()) and status = 'PENDENTE');

create table public.facility_reports (
  id bigint generated always as identity primary key,
  submitted_by uuid not null default auth.uid() references auth.users (id) on delete cascade,
  facility_id text not null check (length(facility_id) <= 128),
  facility_name text not null check (length(facility_name) <= 150),
  field text not null check (length(field) <= 60),
  details text not null check (length(details) <= 1000),
  status text not null default 'PENDENTE_REVISAO',
  created_at timestamptz not null default now()
);
alter table public.facility_reports enable row level security;
create policy "reportes: inserir os próprios" on public.facility_reports for insert to authenticated
  with check (submitted_by = (select auth.uid()) and status = 'PENDENTE_REVISAO');

-- ---------------------------------------------------------------------------
-- Papéis profissionais (atribuídos por administradores) e conta
-- ---------------------------------------------------------------------------
create table public.role_assignments (
  id bigint generated always as identity primary key,
  target uuid not null,
  role text not null,
  licence text not null,
  assigned_by uuid not null,
  at timestamptz not null default now()
);
alter table public.role_assignments enable row level security;

create or replace function public.set_user_role(p_user uuid, p_role text, p_licence text) returns void
language plpgsql security definer set search_path = '' as $$
begin
  if public.app_role() <> 'admin' then raise exception 'Apenas administradores.' using errcode = '42501'; end if;
  if p_role not in ('parent', 'pediatrician', 'nurse') then raise exception 'Papel inválido.' using errcode = '22023'; end if;
  if p_role <> 'parent' and coalesce(btrim(p_licence), '') = '' then
    raise exception 'Indique o número da cédula profissional verificada.' using errcode = '22023';
  end if;
  update auth.users set raw_app_meta_data = coalesce(raw_app_meta_data, '{}'::jsonb) || jsonb_build_object('role', p_role)
    where id = p_user;
  insert into public.role_assignments (target, role, licence, assigned_by) values (p_user, p_role, left(coalesce(p_licence, ''), 40), auth.uid());
end $$;

create or replace function public.delete_my_account() returns void
language plpgsql security definer set search_path = '' as $$
declare uid uuid := auth.uid();
begin
  if uid is null then raise exception 'Sessão necessária.' using errcode = '28000'; end if;
  delete from public.rate_limits where key like '%:' || uid::text;
  delete from auth.users where id = uid;  -- registos, partilhas e auditoria apagados em cascata
end $$;

-- ---------------------------------------------------------------------------
-- Permissões: só utilizadores autenticados chamam as funções públicas
-- ---------------------------------------------------------------------------
revoke all on function public.validate_record() from public, anon, authenticated;
revoke all on function public.audit_record() from public, anon, authenticated;
revoke all on function public.resolve_share(text) from public, anon, authenticated;
revoke all on function public.check_rate_limit(text, int, int) from public, anon;
grant execute on function public.check_rate_limit(text, int, int) to authenticated;
revoke all on function public.create_share(text, text, text[], int) from public, anon;
revoke all on function public.revoke_share(text) from public, anon;
revoke all on function public.redeem_share(text) from public, anon;
revoke all on function public.professional_write(text, text, jsonb) from public, anon;
revoke all on function public.set_user_role(uuid, text, text) from public, anon;
revoke all on function public.delete_my_account() from public, anon;
grant execute on function public.create_share(text, text, text[], int) to authenticated;
grant execute on function public.revoke_share(text) to authenticated;
grant execute on function public.redeem_share(text) to authenticated;
grant execute on function public.professional_write(text, text, jsonb) to authenticated;
grant execute on function public.set_user_role(uuid, text, text) to authenticated;
grant execute on function public.delete_my_account() to authenticated;

revoke all on public.records, public.audit_logs, public.shares, public.rate_limits, public.record_schema,
  public.role_assignments, public.facility_suggestions, public.facility_reports, public.my_shares from anon;
revoke all on public.records, public.audit_logs, public.shares, public.rate_limits, public.record_schema,
  public.role_assignments, public.facility_suggestions, public.facility_reports, public.my_shares from authenticated;
grant select, insert, update on public.records to authenticated;
grant select on public.audit_logs, public.my_shares, public.shares to authenticated;
grant insert on public.facility_suggestions, public.facility_reports to authenticated;
