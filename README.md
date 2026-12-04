# CriançaSaúde (Crescer+ Saúde)

Caderneta digital de saúde infantil para pais e encarregados de educação em Angola: calendário vacinal PAV,
crescimento, consultas, exames, diário de sintomas, medicação, marcos de desenvolvimento, ficha SOS,
directório de unidades de saúde, partilha temporária com profissionais verificados e assistente IA.

**Plataformas:** Android e iOS a partir do mesmo código (Kotlin Multiplatform + Compose Multiplatform).

## Estrutura

| Pasta | Conteúdo |
|---|---|
| `composeApp/src/commonMain` | Interface (Compose), domínio, dados, sincronização e segurança — partilhado por Android e iOS |
| `composeApp/src/androidMain` | Implementações Android (Keystore, BiometricPrompt, Credential Manager, WorkManager) |
| `composeApp/src/iosMain` | Implementações iOS em Kotlin (LocalAuthentication, ficheiros, ponte para Swift) |
| `iosApp/` | App iOS (SwiftUI + ponte nativa: CryptoKit/Keychain, Google/Apple Sign-In, PHPicker) — projeto Xcode gerado com XcodeGen |
| `functions/` | Cloud Functions (TypeScript): partilhas, portal profissional, assistente IA, auditoria, conta |
| `firestore.rules` | Regras de segurança (geradas por `scripts/gen_rules.py`) |
| `tests/rules/` | Testes das regras no emulador Firestore |
| `docs/` | Arquitetura, configuração, segurança e notas de migração |

## Compilar

Pré-requisitos: JDK 17+, Android SDK 36; para iOS, macOS com Xcode 16+ e [XcodeGen](https://github.com/yonaskolb/XcodeGen).

```bash
# Android
./gradlew :composeApp:assembleDebug
./gradlew :composeApp:testDebugUnitTest

# iOS
./gradlew :composeApp:iosSimulatorArm64Test
cd iosApp && xcodegen generate && open iosApp.xcodeproj

# Cloud Functions
cd functions && npm ci && npm run build && npm test

# Regras Firestore (emulador)
cd tests/rules && npm ci && npm test
```

Sem ficheiros de configuração Firebase a app compila e funciona **apenas localmente** (sem conta nem nuvem).
Para ligar ao Firebase siga [docs/CONFIGURACAO.md](docs/CONFIGURACAO.md).

## Documentação

- [Arquitetura](docs/ARQUITETURA.md)
- [Configuração Firebase, App Check, IA e publicação](docs/CONFIGURACAO.md)
- [Modelo de segurança e privacidade](SECURITY.md)
- [O que mudou face à versão 1 (correspondência com a auditoria)](docs/MIGRACAO.md)

## Aviso clínico

A aplicação é um registo familiar e uma ferramenta informativa. Não substitui o Cartão de Saúde da Criança
oficial, o pediatra nem os serviços de emergência. O calendário PAV embarcado deve ser validado contra o
calendário oficial do Ministério da Saúde antes de cada publicação.
