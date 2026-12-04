#!/usr/bin/env bash
# Publica as linhas relevantes de um log de build como um "check run" com texto completo,
# para que os erros fiquem visíveis na página do commit/PR sem descarregar artefactos.
set -euo pipefail
NAME="$1"
LOG="$2"
[ -f "$LOG" ] || { echo "Sem log"; exit 0; }

# Erros do compilador Kotlin/Swift, falhas Gradle e testes falhados primeiro; depois o fim do log.
{
  echo "### Erros"
  grep -E '^(e: |error:|.*\.swift:[0-9]+:[0-9]+: error)|FAILED|What went wrong|Could not (resolve|find)|not ok|AssertionError|Error:' "$LOG" | head -300 || true
  echo
  echo "### Contexto (What went wrong)"
  grep -A 25 'What went wrong' "$LOG" | head -150 || true
  echo
  echo "### Fim do log"
  tail -120 "$LOG"
} > report.txt

TEXT=$(head -c 60000 report.txt)
jq -n --arg name "$NAME" --arg sha "${GITHUB_SHA}" --arg text "$TEXT" \
  '{name:$name, head_sha:$sha, status:"completed", conclusion:"neutral",
    output:{title:$name, summary:"Extrato do log de build", text:("```\n" + $text + "\n```")}}' \
  > payload.json
gh api "repos/${GITHUB_REPOSITORY}/check-runs" --input payload.json > /dev/null || echo "Falha ao publicar check run"

# Também como anotações (máx. 10 por passo).
grep -E '^e: file://' "$LOG" | head -10 | sed -E 's#^e: file://([^:]+):([0-9]+):([0-9]+) (.*)#::error file=\1,line=\2,col=\3::\4#' || true
