# Configuração e publicação

## 1. Projeto Firebase

1. Na consola Firebase, registe as apps:
   - **Android** com o ID definido em `gradle.properties` (`app.applicationId`, por defeito `ao.gfree.criancasaude`;
     em debug é acrescentado `.debug` — registe também esse ID ou altere o sufixo).
     Adicione as impressões SHA-256 das chaves de assinatura (necessárias para Google Sign-In e Play Integrity).
   - **iOS** com o bundle `ao.gfree.criancasaude` (ver `iosApp/project.yml`).
2. Descarregue os ficheiros de configuração (não são versionados):
   - `google-services.json` → `composeApp/google-services.json`
   - `GoogleService-Info.plist` → `iosApp/iosApp/GoogleService-Info.plist`
3. Em `iosApp/project.yml`, substitua `GOOGLE_REVERSED_CLIENT_ID` pelo valor `REVERSED_CLIENT_ID` do plist.
4. **Authentication › Sign-in method** — ative os métodos que quer oferecer (os botões aparecem sempre; um
   método não ativado mostra "Este método de entrada ainda não está ativo"):

   | Método | O que configurar |
   |---|---|
   | E-mail/palavra-passe | Ativar. Em *Settings › User actions* ative a **proteção contra enumeração de e-mails**. |
   | Google | Ativar. Android: SHA-1/SHA-256 da chave de assinatura na app Android. iOS: `GOOGLE_REVERSED_CLIENT_ID` em `iosApp/project.yml`. |
   | Apple | Ativar. iOS: capacidade *Sign in with Apple*. Android (fluxo web): criar um *Services ID* na Apple, configurar o *Return URL* `https://<projeto>.firebaseapp.com/__/auth/handler` e preencher Services ID, Team ID, Key ID e chave privada no Firebase. |
   | Microsoft (Outlook/Hotmail/Office 365) | Registar uma aplicação no Microsoft Entra ID (*App registrations*), tipo de conta "pessoais e organizacionais", *Redirect URI* `https://<projeto>.firebaseapp.com/__/auth/handler`; copiar *Application (client) ID* e um *client secret* para o Firebase. |
   | Telemóvel (SMS) | Ativar (requer plano Blaze; cada SMS tem custo). Em *Settings › SMS region policy* permita apenas os países necessários (ex.: Angola, Portugal) para evitar fraude. Android: SHA-256 registado e Play Integrity. iOS: configurar APNs no Firebase (chave .p8) e `FIREBASE_ENCODED_APP_ID` (*Encoded App ID* da app iOS) em `iosApp/project.yml` para o reCAPTCHA de recurso. |

   Mantenha a opção predefinida **"Uma conta por endereço de e-mail"**: se alguém tentar entrar com outro método
   associado ao mesmo e-mail, a app pede-lhe que use o método original.
5. **Firestore:** a app usa a base nomeada definida em `AppConfig.FIRESTORE_DATABASE_ID`
   (`composeApp/.../app/AppContainer.kt`) e `functions/src/config.ts`. Se usar outra base, altere ambos e
   `firebase.json`. Ative uma **política TTL** na coleção `rateLimits`, campo `expireAt`.
6. **Região das Functions:** `europe-west1` em `functions/src/config.ts` e `AppConfig.FUNCTIONS_REGION`.
   Escolha a região mais próxima da base Firestore e mantenha os dois valores iguais.

## 2. App Check (obrigatório)

- Android release: **Play Integrity**; debug: fornecedor de depuração (o token aparece no logcat — registe-o
  em *App Check › Apps › Gerir tokens de depuração*).
- iOS release: **App Attest**; debug: fornecedor de depuração (token na consola do Xcode).
- Depois de verificar que as builds de produção obtêm tokens, **ative a imposição (enforce)** para
  Firestore e para Cloud Functions. Todas as funções já exigem App Check (`enforceAppCheck: true`).

## 3. Implantar regras e funções

```bash
npm i -g firebase-tools
firebase login
firebase use <id-do-projeto>
cd functions && npm ci && cd ..
firebase deploy --only firestore:rules,functions
```

Parâmetros das funções (pedidos no primeiro deploy ou em `functions/.env.<projeto>`):

| Parâmetro | Por defeito | Descrição |
|---|---|---|
| `GEMINI_MODEL` | `gemini-2.5-flash` | Modelo Gemini no Vertex AI. Confirme na consola qual está disponível. |
| `GEMINI_LOCATION` | `europe-west1` | Localização Vertex AI. |

Ative a **Vertex AI API** no projeto Google Cloud e conceda à conta de serviço das Functions o papel
*Vertex AI User*.

## 4. Papéis profissionais

Os papéis (`pediatrician`, `nurse`, `admin`) são *custom claims* atribuídos no servidor — nunca na app.

1. Atribua o primeiro administrador com o Admin SDK (uma vez, de uma máquina de confiança):
   ```js
   // node -e "..." com GOOGLE_APPLICATION_CREDENTIALS definido
   const { initializeApp } = require("firebase-admin/app");
   const { getAuth } = require("firebase-admin/auth");
   initializeApp(); getAuth().setCustomUserClaims("<UID>", { role: "admin" });
   ```
2. Depois de verificar a cédula profissional de um pediatra/enfermeiro, um administrador chama a função
   `setUserRole` com `{ uid, role: "pediatrician" | "nurse", licenceNumber }`. Fica registado em
   `roleAssignments`. O profissional deve terminar sessão e voltar a entrar (ou a app atualiza o token).

## 5. Assinatura e publicação

**Android:** defina `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` no ambiente de build
(nunca no repositório) e execute `./gradlew :composeApp:bundleRelease`. A build de release tem R8 ativo.

**iOS:** `cd iosApp && xcodegen generate`, abra o projeto, defina a equipa de assinatura e ative a
capacidade *Sign in with Apple* e *App Attest* no Apple Developer.

**Lojas:**
- Google Play: formulário *Segurança dos dados* (dados de saúde, e-mail; cifrados em trânsito; o
  utilizador pode pedir eliminação), declaração de app de saúde e conta de teste para revisão.
- App Store: `PrivacyInfo.xcprivacy` já incluído; preencha as *App Privacy Details* em conformidade.

## 6. Conformidade

Dados de saúde de menores são dados sensíveis. Antes do lançamento confirme com um jurista os requisitos
da Lei n.º 22/11 (Proteção de Dados Pessoais, Angola) junto da APD e, se aplicável, do RGPD — base legal,
notificação/autorização, transferência internacional (região Firestore/Vertex AI) e prazos de conservação.
Publique a política de privacidade e indique-a nas lojas.
