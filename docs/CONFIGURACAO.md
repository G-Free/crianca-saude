# Configuração e publicação

O backend é um projeto **Supabase** (Postgres + autenticação + Edge Functions):

| | |
|---|---|
| Projeto | `CriancaSaude` (`lhreqzgcajdetwtxwcza`) |
| URL | `https://lhreqzgcajdetwtxwcza.supabase.co` |
| Chave publicável (na app) | `sb_publishable_fUY1eGrdFyrRCtipA_qPpA_cAoi0Gsa` |

A chave publicável é pública por natureza: só permite o que as políticas RLS e as funções do servidor
autorizam. **Nunca** coloque a chave `service_role`/secreta na app nem no repositório.

A base de dados (tabelas, RLS, funções e lista branca de campos) já está aplicada a partir de
`supabase/migrations/`. Os testes de segurança estão em `supabase/tests/security_test.sql`.

## 1. E-mails com a sua conta Gmail (códigos de 6 dígitos)

A confirmação de conta e a recuperação da palavra-passe enviam um **código de 6 dígitos** que o
utilizador escreve na app. Os e-mails saem da sua conta Gmail por SMTP.

### 1.1 Palavra-passe de aplicação Google

1. Na conta Google que vai enviar os e-mails, ative a **Verificação em dois passos**
   (myaccount.google.com › Segurança).
2. Abra myaccount.google.com/apppasswords, crie uma palavra-passe com o nome `CriancaSaude` e copie
   os 16 caracteres. Esta palavra-passe só serve para enviar e-mail e pode ser revogada a qualquer momento.

> Não envie esta palavra-passe a ninguém (nem por chat): cole-a apenas no painel do Supabase.

### 1.2 SMTP no Supabase

Painel Supabase › **Authentication › Emails › SMTP Settings** › *Enable custom SMTP*:

| Campo | Valor |
|---|---|
| Sender email | o seu endereço Gmail (ex.: `criancasaude.app@gmail.com`) |
| Sender name | `CriançaSaúde` |
| Host | `smtp.gmail.com` |
| Port | `587` |
| Username | o mesmo endereço Gmail |
| Password | a palavra-passe de aplicação (16 caracteres, sem espaços) |
| Minimum interval | `30` segundos |

Depois, em **Authentication › Rate Limits**, ajuste *Rate limit for sending emails* (ex.: 100 por hora).
O Gmail permite cerca de 500 e-mails por dia; para volumes maiores use uma conta Google Workspace ou um
serviço de e-mail transacional (Resend, Brevo, Amazon SES) com o seu domínio — basta trocar estes campos.

### 1.3 Ativar a confirmação por e-mail

**Authentication › Sign In / Providers › Email**: *Enable Email provider* ligado, *Confirm email* ligado,
*Secure email change* ligado, *Email OTP Length* = `6`, *Email OTP Expiration* = `3600`.
Em **Authentication › Policies** (palavras-passe): mínimo 10 caracteres, letras e números.

### 1.4 Modelos de e-mail com o código

**Authentication › Emails › Templates**. Em cada modelo use `{{ .Token }}` (o código) em vez do link.

**Confirm signup** — Assunto: `O seu código CriançaSaúde: {{ .Token }}`

```html
<h2>Confirme a sua conta CriançaSaúde</h2>
<p>Introduza este código na app para ativar a sua conta:</p>
<p style="font-size:32px;font-weight:bold;letter-spacing:8px">{{ .Token }}</p>
<p>O código é válido durante 1 hora. Se não criou esta conta, ignore este e-mail.</p>
```

**Reset password** — Assunto: `Recuperar palavra-passe CriançaSaúde: {{ .Token }}`

```html
<h2>Recuperação da palavra-passe</h2>
<p>Introduza este código na app para definir uma nova palavra-passe:</p>
<p style="font-size:32px;font-weight:bold;letter-spacing:8px">{{ .Token }}</p>
<p>Se não pediu a recuperação, ignore este e-mail. A sua palavra-passe não foi alterada.</p>
```

**Magic link** e **Change email address** — mesmo formato, com `{{ .Token }}`.

Teste: crie uma conta na app; deve receber o código no Gmail em segundos (veja também o *spam*).

## 2. Endereço de regresso à app

**Authentication › URL Configuration**:
- *Site URL*: `ao.gfree.criancasaude://login-callback`
- *Redirect URLs*: `ao.gfree.criancasaude://login-callback`

## 3. Outros métodos de entrada (opcionais)

Os botões aparecem sempre; um método ainda não configurado mostra "ainda não está ativo".

**Google** (Android e iOS) — Google Cloud Console › APIs e serviços › Credenciais:
1. Crie um ID de cliente **Aplicação Web**. Copie o ID e o segredo para Supabase ›
   Authentication › Providers › Google.
2. Crie um ID de cliente **Android** (pacote `ao.gfree.criancasaude`, SHA-1 do certificado de assinatura;
   para a build de teste também `ao.gfree.criancasaude.debug`).
3. Crie um ID de cliente **iOS** (bundle `ao.gfree.criancasaude`).
4. No Supabase, em *Authorized Client IDs*, junte os IDs Web, Android e iOS (separados por vírgulas) e
   ative *Skip nonce check* (o SDK Google para iOS não envia nonce).
5. Na app: `AppConfig.GOOGLE_WEB_CLIENT_ID` (ID Web) em
   `composeApp/src/commonMain/.../app/AppContainer.kt`; em `iosApp/project.yml`, `GOOGLE_IOS_CLIENT_ID`
   e `GOOGLE_REVERSED_CLIENT_ID`.

**Apple** — Apple Developer: ative *Sign in with Apple* no App ID; crie um *Services ID* e uma chave.
Supabase › Providers › Apple: *Client IDs* = `ao.gfree.criancasaude` (iOS nativo) e o Services ID (Android,
pelo navegador), mais a chave secreta gerada.

**Microsoft (Outlook, Hotmail, Office 365)** — Portal Azure › Registos de aplicações: novo registo
"Contas em qualquer diretório organizacional e contas Microsoft pessoais"; URI de redirecionamento Web
`https://lhreqzgcajdetwtxwcza.supabase.co/auth/v1/callback`; crie um segredo. Supabase › Providers ›
Azure: ID da aplicação, segredo e URL `https://login.microsoftonline.com/common`.

**Telemóvel (SMS)** — Supabase › Providers › Phone: escolha um fornecedor de SMS (Twilio, MessageBird,
Vonage ou Textlocal) e introduza as credenciais. O envio de SMS tem custo por mensagem; limite as
tentativas em *Rate Limits*.

## 4. Assistente IA (Gemini)

1. Crie uma chave em aistudio.google.com › *Get API key*.
2. Supabase › **Edge Functions › Secrets**: `GEMINI_API_KEY` = a chave (opcional: `GEMINI_MODEL`,
   por defeito `gemini-2.5-flash`).

Sem a chave, o assistente responde "ainda não está configurado"; o resto da app funciona.
A função `assistant-chat` já está publicada; para a atualizar: `supabase functions deploy assistant-chat`.

## 5. Papéis profissionais

Os papéis (pediatra, enfermeiro, administrador) são atribuídos no servidor; a app não permite escolhê-los.
O primeiro administrador é definido no **SQL Editor** do Supabase:

```sql
update auth.users
set raw_app_meta_data = raw_app_meta_data || '{"role":"admin"}'
where email = 'o-seu-email@gmail.com';
```

Para dar a um profissional o papel de pediatra ou enfermeiro (depois de verificar a cédula profissional),
no SQL Editor:

```sql
update auth.users
set raw_app_meta_data = raw_app_meta_data || '{"role":"pediatrician"}'   -- ou "nurse"
where email = 'medico@exemplo.ao';

insert into public.role_assignments (target, role, licence, assigned_by)
select id, 'pediatrician', 'OMA-12345', id from auth.users where email = 'medico@exemplo.ao';
```

(Um administrador com sessão iniciada pode fazer o mesmo pela função `public.set_user_role`.)

O utilizador recebe o papel no próximo início de sessão (ou em Perfil › "Atualizar").

## 6. Base de dados

Alterações ao esquema: crie um ficheiro novo em `supabase/migrations/` e aplique com
`supabase db push` (ou pelo SQL Editor). Se mudar os modelos em `domain/Models.kt`, execute
`python3 scripts/gen_schema_sql.py` para atualizar a lista branca de campos (a CI verifica).

## 7. Assinatura e publicação

**Android:** defina `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` no ambiente de build
(nunca no repositório) e execute `./gradlew :composeApp:bundleRelease`. A build de release tem R8 ativo.

**iOS:** `cd iosApp && xcodegen generate`, abra o projeto, defina a equipa de assinatura e ative a
capacidade *Sign in with Apple*.

**Lojas:**
- Google Play: formulário *Segurança dos dados* (dados de saúde, e-mail; cifrados em trânsito; o
  utilizador pode pedir eliminação), declaração de app de saúde e conta de teste para revisão.
- App Store: `PrivacyInfo.xcprivacy` já incluído; preencha as *App Privacy Details* em conformidade.

## 8. Conformidade

Dados de saúde de menores são dados sensíveis. Antes do lançamento confirme com um jurista os requisitos
da Lei n.º 22/11 (Proteção de Dados Pessoais, Angola) junto da APD e, se aplicável, do RGPD — base legal,
notificação/autorização, transferência internacional (região do projeto Supabase e da API Gemini) e prazos
de conservação. Publique a política de privacidade e indique-a nas lojas.
