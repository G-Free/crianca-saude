# Arquitetura

## Visão geral

```
┌──────────────────────── composeApp (Kotlin Multiplatform) ────────────────────────┐
│  UI (Compose Multiplatform)  →  App.kt (portões: SOS → onboarding → conta → PIN)   │
│        │                                                                           │
│  HealthRepository  ── fonte única de verdade para a UI (StateFlows)                │
│        │                     │                         │                           │
│  RecordStore (Room KMP)   SyncEngine (outbox)       CloudApi (Functions)           │
│  JSON cifrado AES-GCM     ⇅ Firestore (GitLive SDK)  partilhas, IA, conta          │
│        │                                                                           │
│  CryptoBox / SecureSettings / PinManager / AppLockController / BlobVault           │
└───────────────┬───────────────────────────────────────────────┬────────────────────┘
        androidMain                                         iosMain + iosApp (Swift)
  Keystore AES-GCM, BiometricPrompt              CryptoKit + Keychain, LocalAuthentication
  + CryptoObject, Credential Manager,            Google/Apple Sign-In, PHPicker,
  Photo Picker, WorkManager, FLAG_SECURE         capa de privacidade, App Attest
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
O `SyncEngine` envia a última versão de cada registo (com reintentos e limite de tentativas) e ouve as
coleções `users/{uid}/…` no Firestore, aplicando alterações remotas mais recentes sem sobrepor
alterações locais pendentes. Remoções remotas propagam-se. A cache persistente do Firestore está
desligada, para que a única cópia local seja a cifrada.

**Modo sem conta.** A app funciona sem Firebase (dados do dono `local`). Ao iniciar sessão, os dados
locais passam a pertencer ao utilizador e são enviados. Terminar sessão apaga todos os dados do dispositivo.

**Lógica sensível no servidor.** Partilhas com profissionais, acesso profissional, assistente IA,
auditoria, exportação/eliminação de conta e atribuição de papéis são Cloud Functions com App Check
obrigatório. O cliente nunca decide papéis nem valida códigos de partilha.

**Injeção de dependências manual.** `AppContainer` cria os serviços uma vez por processo (simples e
multiplataforma; dispensa frameworks de DI).

## Modelo de dados no Firestore

```
users/{uid}
  children/{id}  vaccines/{id}  growth/{id}  medications/{id}  consultations/{id}
  exams/{id}  diary/{id}  goals/{id}  doctors/{id}  milestones/{id}  routines/{id}
  history/{id}  consents/{id}
  shares/{shareId}        (só leitura no cliente; escrito pelas Functions)
  auditLogs/{id}          (só leitura no cliente; escrito pelas Functions)
shares/{sha256(código)}   (só Functions)
rateLimits/{chave}        (só Functions; ative TTL no campo expireAt)
facilitySuggestions/*, facilityReports/*, roleAssignments/*   (só Functions)
```

Os DTOs (`data/remote/Dtos.kt`) são gerados a partir dos modelos por `scripts/gen_dtos.py`, e as regras
por `scripts/gen_rules.py` — assim a lista branca de campos das regras coincide sempre com a app.

## Fluxos

- **Arranque:** splash → onboarding → conta (ou "usar só neste dispositivo") → definir/introduzir PIN →
  app. O SOS está acessível em qualquer ponto, incluindo no ecrã de bloqueio.
- **Bloqueio automático:** ao voltar do segundo plano após o tempo configurado (por defeito 1 min).
- **Partilha:** pais geram um código (120 bits, validade ≤ 7 dias, módulos escolhidos) → profissional
  verificado introduz o código no portal → servidor devolve apenas os módulos autorizados e regista a
  consulta → registos criados pelo profissional são gravados pelo servidor e auditados.
- **Assistente IA:** consentimento explícito → contexto pseudonimizado gerado no dispositivo →
  Cloud Function verifica consentimento e limites, remove nomes/contactos novamente e chama o Gemini.

## Testes

- `composeApp/src/commonTest`: PIN/bloqueio, PBKDF2 (vetor RFC 7914), preferências cifradas,
  calendário PAV, pseudonimização, PDF, notificações (correm em Android e no simulador iOS).
- `functions/test`: códigos de partilha, validação de registos profissionais, pseudonimização.
- `tests/rules`: regras Firestore no emulador (isolamento entre utilizadores, hasOnly, carimbo do
  servidor, e-mail verificado, coleções internas).
- CI (`.github/workflows/ci.yml`): Android (debug + release R8 + testes + lint), iOS (Kotlin/Native +
  app Xcode), Functions e regras.
