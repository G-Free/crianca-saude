# Segurança e privacidade

## Reportar vulnerabilidades

Não abra *issues* públicas. Contacte os mantenedores em privado através da funcionalidade
*Security › Report a vulnerability* do GitHub.

## Modelo de proteção

| Ameaça | Controlo |
|---|---|
| Acesso ao telemóvel desbloqueado | PIN de 6 dígitos definido pelo utilizador (sem PIN por defeito), hash PBKDF2-HMAC-SHA256 com sal; bloqueio progressivo (30 s → 15 min); bloqueio automático ao voltar do segundo plano; biometria real (BiometricPrompt + CryptoObject / LocalAuthentication) |
| Roubo de ficheiros / backup | Registos cifrados AES-256-GCM com chave não exportável no Android Keystore / Keychain (`ThisDeviceOnly`); base e anexos fora dos backups; `allowBackup=false` e regras de extração vazias |
| Capturas de ecrã / ecrã de recentes | `FLAG_SECURE` (Android); capa de privacidade ao sair da app (iOS) |
| Dispositivo partilhado | Terminar sessão apaga base local, anexos, preferências e PIN |
| Acesso a dados de outra família | RLS no Postgres por `auth.uid()`, lista branca de campos no gatilho, carimbo do servidor, `userId` forçado ao dono, criança tem de existir; sessão só após confirmar o e-mail com código |
| Contas falsas / tomada de conta | Confirmação de e-mail e recuperação da palavra-passe por código de 6 dígitos (validade 1 h); mensagens que não revelam se o e-mail tem conta; limites de envio |
| Escalada de privilégios | Papéis só em `app_metadata` (não editável pelo utilizador), atribuídos por administrador; a app não permite escolher papéis |
| Partilha com profissionais | Código de 120 bits gerado no servidor, só o hash SHA-256 é guardado; validade máxima 7 dias; revogação imediata; módulos escolhidos pelos pais; profissional tem de ter papel verificado; limite de tentativas; cada acesso auditado |
| Abuso das APIs | Sessão obrigatória; tabelas internas sem acesso direto; limites por utilizador nas funções (partilhas, códigos, IA) |
| Fuga de dados para a IA | Consentimento explícito e revogável; contexto sem nome, data de nascimento, contactos nem unidade; o servidor volta a remover nomes, telefones e e-mails; instruções que impedem diagnóstico e dosagens |
| Registos de depuração | `AppLog` não escreve nada em release; R8 remove `Log.d/i/w`; nenhuma mensagem inclui dados pessoais |
| Ficheiros partilhados (PDF/JSON) | Escritos numa pasta temporária exposta apenas por `FileProvider` restrito e apagados automaticamente |
| Abuso de SMS (fraude de tarifação) | Limites de envio do Supabase Auth; ativar CAPTCHA (hCaptcha/Turnstile) antes do lançamento |
| Tráfego de rede | Só HTTPS (`cleartextTrafficPermitted=false`) |
| Direitos do titular | Exportação completa (JSON) e eliminação da conta com apagamento em cascata no servidor |
| Segredos | Palavra-passe SMTP (Gmail) e chave Gemini só no painel Supabase; a app contém apenas a chave publicável |

## Limitações conhecidas

- O SOS no ecrã de bloqueio mostra a ficha de emergência da criança selecionada (como a "Ficha Médica" do
  telemóvel). Avalie se pretende tornar esta opção configurável.
- Anexos fotográficos ficam apenas no dispositivo (não são sincronizados).
- O PIN protege a app; a proteção do sistema (bloqueio do telemóvel) continua a ser essencial.
- Recomenda-se um teste de intrusão independente (OWASP MASVS) antes do lançamento público.
