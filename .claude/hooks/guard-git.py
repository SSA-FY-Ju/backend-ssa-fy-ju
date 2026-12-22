"""Claude가 실행하는 git 명령을 검사해 두 가지를 막는다.

1. main 푸시: main에 푸시하면 운영에 배포된다.
2. .env, application-local.yaml 추가·커밋: 비밀값이 공개 저장소에 올라간다.

종료 코드 2 = 차단. stderr 내용은 Claude에게 전달된다.
"""
import fnmatch
import json
import os
import re
import sys

from shell_commands import block, git, parse_git, split_commands

SECRET = re.compile(r"^(\.env(\..+)?|application-local\.(ya?ml|properties))$")
SECRET_TEMPLATE = re.compile(r"^\.env\.(example|sample|template)$")
PUSH_OPTIONS_WITH_VALUE = {"-o", "--push-option", "--repo", "--receive-pack", "--exec"}


def check_push(args, on_main):
    reason = "main에 푸시하면 운영에 배포된다. 필요하면 사용자에게 직접 실행해 달라고 요청할 것."
    positional, skip_next = [], False
    for arg in args:
        if skip_next:
            skip_next = False
        elif arg in PUSH_OPTIONS_WITH_VALUE:
            skip_next = True
        elif arg in {"--all", "--branches", "--mirror"}:
            block(reason)
        elif not arg.startswith("-"):
            positional.append(arg)

    refspecs = positional[1:]  # 첫 번째는 원격 이름
    if not refspecs and on_main:
        block(reason)
    for refspec in refspecs:
        if "$" in refspec or "`" in refspec:
            block("푸시할 브랜치를 변수나 명령 치환으로 적으면 main인지 확인할 수 없다. 브랜치 이름을 직접 적을 것.")
        target = refspec.lstrip("+").split(":")[-1]
        if target in {"HEAD", "@"}:
            target = "main" if on_main else target
        if refspec.lstrip("+") == ":" or target == "main" or fnmatch.fnmatch("refs/heads/main", target):
            block(reason)


def check_secrets(paths):
    for path in paths:
        name = os.path.basename(path)
        if SECRET.match(name) and not SECRET_TEMPLATE.match(name):
            block(f"{path}에는 비밀값이 들어 있어 커밋하지 않는다. 이미 스테이징했다면 git restore --staged로 뺄 것.")


def main():
    data = json.load(sys.stdin)
    text = data.get("tool_input", {}).get("command", "")
    if "git" not in text:
        return
    cwd = data.get("cwd") or os.getcwd()
    switched_to_main = False

    commands, _ = split_commands(text)
    for tokens in commands:
        if tokens[0] == "cd" and len(tokens) > 1:
            cwd = os.path.join(cwd, os.path.expanduser(tokens[1]))
            continue
        parsed = parse_git(tokens, cwd)
        if not parsed:
            continue
        repo, subcommand, args = parsed

        if subcommand in {"checkout", "switch"}:
            names = [arg for arg in args if not arg.startswith("-")]
            switched_to_main = switched_to_main or names == ["main"]
        elif subcommand == "push":
            current = git(repo, "branch", "--show-current").strip()
            check_push(args, switched_to_main or current == "main")
        elif subcommand == "add":
            check_secrets(arg for arg in args if not arg.startswith("-"))
            added = git(repo, "add", "--dry-run", *args).splitlines()
            check_secrets(line[5:-1] for line in added if line.startswith("add '"))
        elif subcommand == "commit":
            check_secrets(git(repo, "diff", "--cached", "--name-only", "--diff-filter=d", "-z").split("\0"))


main()
