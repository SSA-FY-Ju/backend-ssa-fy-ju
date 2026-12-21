"""커밋하거나 PR을 올리기 전에 형식과 코드 검사를 확인한다.

커밋: 제목이 "feat: 한국어 설명" 형식이고, 코드가 바뀌었으면 ./gradlew check(형식, 구조, 테스트)가 통과해야 한다.
PR: 대상 브랜치를 적어야 하고 main은 안 된다. 제목 형식은 커밋과 같고, 본문에 정해진 항목이 있어야 한다.

종료 코드 2 = 차단. stderr 내용은 Claude에게 전달된다.
"""
import json
import os
import re
import subprocess
import sys

from shell_commands import block, git, parse_git, skip_prefix, split_commands

TITLE = re.compile(r"^(feat|fix|refactor|docs|test|chore|ci|revert)(\([^)]+\))?!?: .*[가-힣]")
TITLE_RULE = ('"종류: 한국어 설명" 형식이어야 한다. '
              "종류는 feat, fix, refactor, docs, test, chore, ci, revert. 예: feat: 아이디 로그인 추가")
PR_SECTIONS = ["## 변경 내용", "## 테스트"]
AI_MARK = re.compile(r"co-authored-by:.*(claude|anthropic)|generated with.*claude|noreply@anthropic\.com", re.I)
CODE = re.compile(r"^SSAju/(src/|build\.gradle|settings\.gradle|gradle/)")
HEREDOC = r"""<<-?\s*(['"]?)(\w+)\1[^\n]*\n(.*?)\n?^\s*\2\s*$"""
CHECK_TIMEOUT = 280


def pull_heredocs(text):
    """-m "$(cat <<'EOF' ... EOF)"의 본문을 꺼내고 그 자리에 표시를 남긴다."""
    bodies = []

    def keep(match):
        bodies.append(match.group(3))
        return f"__HEREDOC_{len(bodies) - 1}__"

    text = re.sub(r"\$\(\s*cat\s+" + HEREDOC + r"\s*\)", keep, text, flags=re.S | re.M)
    stdin = re.search(HEREDOC, text, flags=re.S | re.M)
    return text, bodies, stdin.group(3) if stdin else ""


def option_values(args, short, long):
    """옵션 값을 모두 찾는다. 예: -m 값, -am 값, -m값, --message 값, --message=값"""
    values = []
    for i, arg in enumerate(args):
        if arg == long or re.match(rf"^-[a-zA-Z]*{short}$", arg):
            values.append(args[i + 1] if i + 1 < len(args) else "")
        elif arg.startswith(f"{long}="):
            values.append(arg.split("=", 1)[1])
        elif arg.startswith(f"-{short}"):
            values.append(arg[2:])
    return values


def read_text(path, cwd, stdin):
    if path == "-":
        return stdin
    path = os.path.join(cwd, os.path.expanduser(path))
    if not os.path.isfile(path):
        block(f"{path} 파일이 아직 없어 내용을 확인할 수 없다. 파일을 먼저 만들고 명령을 따로 실행할 것.")
    with open(path, encoding="utf-8") as file:
        text = file.read()
    if AI_MARK.search(text):
        block(f"{path}에 AI 표기(Co-Authored-By: Claude 등)가 있다. 해당 줄을 뺄 것.")
    return text


def check_title(kind, title):
    if not TITLE.match(title):
        block(f"{kind} 제목은 {TITLE_RULE}\n지금 제목: {title or '(없음)'}")


def check_code(repo):
    root = git(repo, "rev-parse", "--show-toplevel").strip()
    # git add와 commit을 한 번에 실행할 수 있으므로 스테이징 여부와 관계없이 바뀐 파일을 모두 본다.
    entries = git(root, "status", "--porcelain", "-uall", "--no-renames", "-z").split("\0")
    if not any(CODE.match(entry[3:]) for entry in entries):
        return
    try:
        result = subprocess.run(
            ["./gradlew", "check", "--console=plain"], cwd=os.path.join(root, "SSAju"),
            capture_output=True, text=True, stdin=subprocess.DEVNULL, timeout=CHECK_TIMEOUT,
        )
    except subprocess.TimeoutExpired:
        block(f"검사가 {CHECK_TIMEOUT}초 안에 끝나지 않았다. SSAju/에서 ./gradlew check로 원인을 확인할 것.")
    if result.returncode != 0:
        output = (result.stdout + result.stderr).strip().splitlines()[-40:]
        block("./gradlew check가 실패해 커밋하지 않는다. 형식 문제면 ./gradlew spotlessApply로, 테스트 실패면 원인을 고친 뒤 다시 커밋할 것.\n" + "\n".join(output))


def check_commit(args, repo, fill, stdin):
    if "--dry-run" in args:
        return
    messages = [fill(value) for value in option_values(args, "m", "--message")]
    messages += [read_text(path, repo, stdin) for path in option_values(args, "F", "--file")]
    # 메시지가 없는 경우(--amend --no-edit, 병합 커밋 등)는 기존 메시지를 쓰므로 제목을 보지 않는다.
    if messages:
        check_title("커밋", messages[0].strip().split("\n")[0])
    check_code(repo)


def check_pr(is_new, args, cwd, fill, stdin):
    bases = option_values(args, "B", "--base")
    if "main" in bases:
        block("main으로 PR을 올리지 않는다. main에 합치면 운영에 배포된다. 대상은 develop으로 할 것.")
    if is_new and not bases:
        block("--base를 적지 않으면 main으로 PR이 올라간다. --base develop을 붙일 것.")

    titles = [fill(value) for value in option_values(args, "t", "--title")]
    if titles or is_new:
        check_title("PR", titles[0].strip() if titles else "")

    bodies = [fill(value) for value in option_values(args, "b", "--body")]
    bodies += [read_text(path, cwd, stdin) for path in option_values(args, "F", "--body-file")]
    if bodies or is_new:
        lines = {line.strip() for line in "\n".join(bodies).split("\n")}
        missing = [section for section in PR_SECTIONS if section not in lines]
        if missing:
            block(f"PR 본문은 .github/pull_request_template.md 양식을 따를 것. 빠진 항목: {', '.join(missing)}")


def main():
    data = json.load(sys.stdin)
    text = data.get("tool_input", {}).get("command", "")
    if "commit" not in text and "pr" not in text:
        return
    cwd = data.get("cwd") or os.getcwd()
    text, heredocs, stdin = pull_heredocs(text)

    def fill(value):
        return re.sub(r"__HEREDOC_(\d+)__", lambda match: heredocs[int(match.group(1))], value)

    commands, _ = split_commands(text)
    for tokens in commands:
        if tokens[0] == "cd" and len(tokens) > 1:
            cwd = os.path.join(cwd, os.path.expanduser(tokens[1]))
            continue
        parsed = parse_git(tokens, cwd)
        if parsed and parsed[1] == "commit":
            check_commit(parsed[2], parsed[0], fill, stdin)
        words = skip_prefix(tokens)
        if words[:2] == ["gh", "pr"] and len(words) > 2 and words[2] in {"create", "new", "edit"}:
            check_pr(words[2] != "edit", words[3:], cwd, fill, stdin)


main()
