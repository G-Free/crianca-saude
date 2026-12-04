# Migração para a versão 2 (Android + iOS)

Esta versão responde à auditoria de arquitetura e segurança de dezembro de 2026. A tabela mostra como
cada constatação foi tratada.

## Constatações de segurança

| # | Constatação | Correção |
|---|---|---|
| S1 | PIN fixo `1234`, exposto, sem persistência nem limite | PIN de 6 dígitos definido no primeiro uso, PINs triviais rejeitados, hash PBKDF2 com sal em preferências cifradas, bloqueio progressivo, alteração exige PIN atual (`security/AppLock.kt`, `ui/security/PinLockScreen.kt`) |
| S2 | Biometria simulada | BiometricPrompt com `CryptoObject` e chave do Keystore que exige biometria forte (Android); LocalAuthentication (iOS); ativação exige verificação biométrica |
| S3 | Papéis escolhidos no cliente | Seletor removido; papel vem de *custom claims* atribuídos por administrador via `setUserRole`; portal profissional só para papéis verificados e com código de partilha |
| S4 | Base SQLite em claro e incluída em backups | Registos cifrados AES-256-GCM (Keystore/Keychain); base e anexos fora de backups; `allowBackup=false` e regras de extração restritivas |
| S5 | Logout não apagava dados locais | Terminar sessão apaga base, anexos, preferências e PIN; dados sem conta são adotados pela conta ao iniciar sessão |
| S6 | Código de partilha de 4 dígitos, local, sem expiração | Código de 120 bits gerado no servidor, só hash guardado, validade ≤ 7 dias, revogação, módulos escolhidos, limites de tentativas, auditoria de cada acesso |
| S7 | Release sem R8, App Check de depuração incluído, falhas silenciosas | R8 + `shrinkResources`; fornecedor de depuração só em `androidDebug`; Play Integrity / App Attest; todas as funções com `enforceAppCheck` |
| S8 | Lacunas nas regras Firestore | Regras geradas: `hasOnly`, `id`/`userId` ligados ao caminho, `updatedAt == request.time`, datas validadas, criança tem de existir, e-mail verificado; eliminação em cascata por função |
| S9 | Dados pessoais em logs | `AppLog` sem saída em release e sem dados pessoais; R8 remove `Log.d/i/w` |
| S10 | FileProvider expunha todo o diretório interno | Apenas `cache/shared/`; ficheiros apagados após partilha / ao arrancar |
| S11 | Dados clínicos enviados à IA sem consentimento | Consentimento explícito (verificado também no servidor); contexto pseudonimizado no dispositivo e de novo no servidor; IA chamada via Cloud Function com limites |
| S12 | Palavra-passe de 6 caracteres, sem verificação de e-mail, enumeração | Mínimo 10 caracteres com letras e números; e-mail de verificação e sincronização só após confirmação; mensagens genéricas; recomendação de ativar a proteção de enumeração |
| S13 | `fallbackToDestructiveMigration` | Sem migração destrutiva; `exportSchema = true` (o esquema é gerado em `composeApp/schemas` na primeira build e deve ser versionado para testar migrações futuras) |
| S14 | Sem bloqueio automático nem proteção de ecrã | Bloqueio ao voltar do segundo plano (configurável); `FLAG_SECURE`; capa de privacidade no iOS |
| S15 | Dependências não usadas/desatualizadas | Retrofit, OkHttp, Moshi, Coil e Firebase AI removidos; versões alinhadas num único catálogo |

## Funcionalidades que eram simuladas

| Funcionalidade | Agora |
|---|---|
| Medicação, metas, médicos, marcos, rotinas, antecedentes, anexos, consentimentos | Persistidos (cifrados) e sincronizados (anexos: só no dispositivo) |
| Sincronização offline | Outbox real com reintentos + WorkManager (Android) + sincronização ao abrir a app |
| Partilha com médico | Ponta a ponta: geração no servidor → portal profissional → registos gravados pelo servidor |
| Auditoria | Registo no servidor (gatilhos Firestore + funções), visível pelos pais |
| Exportação JSON | Exportação real (folha de partilha do sistema) |
| Lembrete "adiar 15 min" | Calcula a próxima toma real a partir da frequência |
| Dados de demonstração (Kafuxi, Nzola) | Removidos; ecrã inicial para registar a primeira criança; calendário PAV gerado da data de nascimento |

## Outras alterações

- **Multiplataforma:** Kotlin Multiplatform + Compose Multiplatform; app iOS em `iosApp/`.
- **Métodos de entrada / criação de conta:** e-mail e palavra-passe, Google, Apple (iOS e Android),
  Microsoft (Outlook/Hotmail/Office 365) e número de telemóvel por SMS. Contas criadas automaticamente no
  primeiro acesso. Sign in with Apple é exigido pela App Store quando há login social.
- **Identificadores:** pacote `ao.gfree.criancasaude` (antes `com.example` / `com.aistudio…`). É preciso
  registar as novas apps no Firebase (ver `docs/CONFIGURACAO.md`). Os dados da versão 1 ficavam apenas no
  telemóvel sem cifra; não são migrados automaticamente. Os dados já sincronizados na nuvem (crianças,
  vacinas, crescimento) continuam acessíveis com a mesma conta.
- **PDF:** gerado em Kotlin comum; deixou de usar o cabeçalho "República de Angola • Ministério da Saúde",
  que podia fazer o documento passar por oficial.
- **Valores por defeito perigosos:** o grupo sanguíneo deixou de ser "O+" por defeito e os contactos de
  emergência fictícios foram removidos.
- **Estado nutricional:** a classificação por peso absoluto foi retirada (fica "por avaliar") até serem
  usadas as tabelas OMS por idade e sexo.
- **CI:** GitHub Actions compila Android (debug e release) e iOS, e testa código comum, funções e regras.

## Próximos passos recomendados

1. Validar o calendário PAV com o Ministério da Saúde (o calendário original tem uma dose de VPI repetida
   — 14 semanas e 4 meses — que deve ser confirmada).
2. Curvas de crescimento com as tabelas OMS (z-scores por idade/sexo).
3. Lembretes com notificações locais (vacinas, medicação).
4. Teste de intrusão independente (OWASP MASVS) e revisão jurídica de proteção de dados.

## Mudança de backend: Firebase → Supabase

- Base de dados Postgres com RLS por utilizador e validação de cada registo no servidor; funções
  `SECURITY DEFINER` para partilhas, portal profissional, auditoria e eliminação de conta.
- A app passou a exigir conta (o modo "usar só neste dispositivo" foi removido).
- Confirmação de conta e recuperação da palavra-passe por código de 6 dígitos enviado por e-mail
  (SMTP Gmail ou outro), introduzido na app.
- Entrada com Google, Apple, Microsoft (Azure) e SMS através do Supabase Auth.

