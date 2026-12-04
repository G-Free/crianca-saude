# Arquitetura

## Visão geral

```
┌──────────────────────── composeApp (Kotlin Multiplatform) ────────────────────────┐
│  UI (Compose Multiplatform)  →  App.kt (portões: SOS → onboarding → conta → PIN)   │
│        │                                                                           │
│  HealthRepository  ── fonte única de verdade para a UI (StateFlows)                │
│        │                     │                         │                           │
│  RecordStore (Room KMP)   SyncEngine (outbox)       CloudApi (RPC + Edge Fn)       │
│  JSON cifrado AES-GCM     ⇅ Supabase Postgres (RLS)  partilhas, IA, conta          │
│        │                                                                           │
│  CryptoBox / SecureSettings / PinManager / AppLockController / BlobVault           │
└───────────────┬───────────────────────────────────────────────┬────────────────────┘
        androidMain                                         iosMain + iosApp (Swift)
  Keystore AES-GCM, BiometricPrompt              CryptoKit + Keychain, LocalAuthentication
  + CryptoObject, Credential Manager,            Google/Apple Sign-In, PHPicker,
  Photo Picker, WorkManager, FLAG_SECURE         capa de privacidade
```

## Decisões principais

**Kotlin Multiplatform + Compose Multiplatform.** Reaproveita ~90 % do código Compose da versão Android
original; a mesma interface corre em Android e iOS. O que depende do sistema operativo está atrás de
interfaces (`PlatformActions`, `CryptoBox`, `BiometricAuthenticator`, `IdentityProvider`, `PrivateFiles`).

**Base local como fonte de verdade.** Todos os módulos (crianças, vacinas, crescimento, medicação,
consultas, exames, diário, metas, médicos, marcos, rotinas, antecedentes, consentimentos, anexos) são
persistidos numa única tabela Room `records`, com o conteúdo em JSON **cifrado com AES-256-GCM**.
Apenas metadados de pesquisa (dono, tipo, criança, data) ficam em claro. A base vive em
`noBackupFilesDir` (Android) / Application Support excluído de backup (iOS).

**Sincronização com outbox.** Cada escrita local de um utilizador autenticado entra numa fila (`outbox`).
O `SyncEngine` envia a última versão de cada registo em lotes (*upsert* na tabela `records`, com
reintentos e limite de tentativas) e recebe as linhas alteradas desde o último carimbo do servidor
(`updated_at`), sem sobrepor alterações locais pendentes. Remoções são lápides (`deleted = true`) para se
propagarem a todos os dispositivos. Sincroniza ao entrar, a cada minuto, ao voltar à app e em segundo
plano (WorkManager no Android).

**Conta obrigatória.** A app só abre com sessão iniciada (e-mail confirmado por código de 6 dígitos,
Google, Apple, Microsoft ou SMS). A sessão Supabase é guardada cifrada (AES-GCM, chave no Keystore/
Keychain). Sem rede, a app abre com os dados locais e sincroniza quando houver ligação.
Terminar sessão apaga todos os dados do dispositivo (os da conta mantêm-se no servidor).

**Lógica sensível no servidor.** Partilhas com profissionais, acesso profissional, auditoria, eliminação
de conta e atribuição de papéis são funções Postgres `SECURITY DEFINER` com limites de uso; o assistente
IA é uma Edge Function que exige sessão. O cliente nunca decide papéis nem valida códigos de partilha.

**Injeção de dependências manual.** `AppContainer` cria os serviços uma vez por processo (simples e
multiplataforma; dispensa frameworks de DI).

## Modelo de dados (Supabase / Postgres)

```
records(owner, kind, id, child_id, data jsonb, deleted, updated_at, updated_by)
  RLS: cada utilizador só lê/escreve as suas linhas; sem DELETE no cliente (lápides)
  gatilho validate_record: lista branca de campos/tipos/tamanhos (record_schema), criança tem de existir,
                           carimbo do servidor, userId = dono
audit_logs       só leitura pelo titular; escrita por gatilho e pelas funções
shares           hash SHA-256 do código; lido pela vista my_shares (sem o hash)
rate_limits, role_assignments, facility_suggestions, facility_reports
RPC: create_share, revoke_share, redeem_share, professional_write, delete_my_account, set_user_role
Edge Function: assistant-chat (Gemini)
```

A lista branca (`supabase/migrations/20261204000002_record_schema.sql`) é gerada a partir dos modelos
Kotlin por `scripts/gen_schema_sql.py`, para coincidir sempre com a app.

## Fluxos

- **Arranque:** splash → onboarding → conta (obrigatória) → definir/introduzir PIN → app.
- **Criar conta por e-mail:** registo → e-mail (Gmail SMTP) com código de 6 dígitos → código na app →
  sessão iniciada. Recuperação da palavra-passe: código por e-mail → nova palavra-passe na app. O SOS está acessível em qualquer ponto, incluindo no ecrã de bloqueio.
- **Bloqueio automático:** ao voltar do segundo plano após o tempo configurado (por defeito 1 min).
- **Partilha:** pais geram um código (120 bits, validade ≤ 7 dias, módulos escolhidos) → profissional
  verificado introduz o código no portal → servidor devolve apenas os módulos autorizados e regista a
  consulta → registos criados pelo profissional são gravados pelo servidor e auditados.
- **Assistente IA:** consentimento explícito → contexto pseudonimizado gerado no dispositivo →
  Edge Function verifica sessão, consentimento e limites, remove nomes/contactos novamente e chama o Gemini.

## Testes

- `composeApp/src/commonTest`: PIN/bloqueio, PBKDF2 (vetor RFC 7914), preferências cifradas,
  calendário PAV, pseudonimização, PDF, notificações (correm em Android e no simulador iOS).
- `supabase/tests/security_test.sql`: 24 testes de segurança da base (isolamento RLS, lista branca,
  criança existente, consentimento de partilha, papéis, módulos, contactos ocultos, auditoria,
  revogação, lápides, eliminação de conta). Corre numa transação revertida (SQL Editor).
- CI (`.github/workflows/ci.yml`): Android (debug + release R8 + testes + lint), iOS (Kotlin/Native +
  app Xcode), Edge Function (Deno) e coerência da lista branca com os modelos.
