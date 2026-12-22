#!/bin/bash
# 커밋 메시지와 PR 본문에 AI 표기(Co-Authored-By: Claude 등)가 있으면 실행을 막는다.
# 종료 코드 2 = 차단. stderr 내용은 Claude에게 전달된다.

command=$(jq -r '.tool_input.command // empty')

# git commit / gh pr create·edit 명령만 검사한다.
grep -qE '(^|[^[:alnum:]_-])(git[[:space:]].*commit|gh[[:space:]]+pr[[:space:]]+(create|edit))' <<< "$command" || exit 0

if grep -qiE 'co-authored-by:.*(claude|anthropic)|generated with.*claude|noreply@anthropic\.com' <<< "$command"; then
  echo "차단: 커밋 메시지와 PR 본문에 AI 표기(Co-Authored-By: Claude, Generated with Claude Code 등)를 넣지 않는다. 해당 줄을 빼고 다시 실행할 것." >&2
  exit 2
fi
