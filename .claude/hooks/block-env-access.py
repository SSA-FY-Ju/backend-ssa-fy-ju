"""Claude가 .env 파일을 읽거나 고치거나 지우지 못하게 막는다.

.env에는 API 키와 비밀번호가 있고, Claude가 읽은 내용은 대화 기록에 남는다.
파일 도구(Read, Edit, Write 등)와 Bash 명령을 모두 검사한다. .env.example 같은 견본은 허용한다.

종료 코드 2 = 차단. stderr 내용은 Claude에게 전달된다.
"""
import fnmatch
import json
import os
import re
import sys

from shell_commands import split_commands

ENV_NAME = r"\.env(?:\.(?!(?:example|sample|template)\b)[\w.-]+)?"
ENV_FILE = re.compile(rf"^{ENV_NAME}$", re.I)
ENV_IN_TEXT = re.compile(rf"(?<![\w*)\]}}.]){ENV_NAME}(?![\w/.-])", re.I)

# 파일 내용을 보여주거나 바꾸지 않는 명령. 커밋 메시지나 파일 목록에 .env가 나와도 된다.
SAFE_COMMANDS = {"git", "gh", "echo", "printf", "ls", "find", "test", "["}
GIT_SHOWS_CONTENT = {"show", "diff", "cat-file", "grep", "archive", "hash-object"}
# 첫 번째 인자가 파일이 아니라 검색어나 식인 명령
PATTERN_FIRST = {"grep", "egrep", "fgrep", "rg", "jq", "sed", "awk"}
# 검색어를 옵션으로 준 경우. 예: -e 값, -e값, -ne 값, --regexp=값
PATTERN_OPTION = re.compile(r"^(-[a-zA-Z]*[ef]|--(regexp|expression|file)(=|$))")
INTERPRETER_HEREDOC = re.compile(
    r"\b(?:python3?|bash|sh|zsh|node|ruby|perl)\b[^\n]*<<-?\s*(['\"]?)(\w+)\1[^\n]*\n(.*?)^\s*\2\s*$", re.S | re.M)


def block():
    print("차단: .env에는 비밀값이 있어 읽기·수정·삭제를 하지 않는다. 우회하지 말고, 필요한 값이 있으면 "
          "변수 이름만 사용자에게 물어볼 것. (grep -r은 --exclude='.env*'를 붙이거나 git grep을 쓸 것)", file=sys.stderr)
    sys.exit(2)


def is_env_path(path):
    return any(ENV_FILE.match(os.path.basename(p)) for p in (path, os.path.realpath(path)))


def mentions_env(token):
    if ENV_IN_TEXT.search(token):
        return True
    name = os.path.basename(token)  # .e*, .en? 처럼 .env로 펼쳐지는 패턴
    return name.startswith(".") and any(c in name for c in "*?[") and fnmatch.fnmatch(".env", name)


def recursive_grep_reaches_env(args, files, cwd):
    if not any(re.match(r"^(-[a-zA-Z]*[rR]|--(dereference-)?recursive$)", arg) for arg in args):
        return False
    excludes = [arg.split("=", 1)[1] for arg in args if arg.startswith("--exclude=")]
    targets = [os.path.realpath(os.path.join(cwd, f)) for f in files or ["."]]
    for folder, subfolders, names in os.walk(os.path.realpath(os.environ.get("CLAUDE_PROJECT_DIR", cwd))):
        subfolders[:] = [s for s in subfolders if s not in {".git", ".gradle", "build"}]
        for name in names:
            if any(fnmatch.fnmatch(name, pattern) for pattern in excludes):
                continue
            if ENV_FILE.match(name) and any(os.path.join(folder, name).startswith(t) for t in targets):
                return True
    return False


def check_command(text, cwd):
    for match in INTERPRETER_HEREDOC.finditer(text):
        if ENV_IN_TEXT.search(match.group(3)):
            block()

    commands, redirects = split_commands(text)
    if any(mentions_env(target) for target in redirects):
        block()
    if any(tokens[0] == "xargs" for tokens in commands) and ENV_IN_TEXT.search(text):
        block()

    for tokens in commands:
        # 따옴표 안의 $(...)와 `...`도 실행되는 명령이다.
        for token in tokens:
            for inner in re.findall(r"\$\((.*)\)|`([^`]*)`", token, re.S):
                check_command(inner[0] or inner[1], cwd)

        while tokens and re.match(r"^\w+=", tokens[0]):
            if mentions_env(tokens[0]):
                block()
            tokens = tokens[1:]
        if not tokens:
            continue

        name, args = os.path.basename(tokens[0]), tokens[1:]
        if name == "cd" and args:
            cwd = os.path.join(cwd, os.path.expanduser(args[0]))
        if name in SAFE_COMMANDS:
            shows_content = (name == "git" and GIT_SHOWS_CONTENT & set(args)) or (
                name == "find" and {"-exec", "-execdir", "-ok", "-delete"} & set(args))
            if not shows_content:
                continue
        if name in PATTERN_FIRST:
            files = [arg for arg in args if not arg.startswith("-")]
            if not any(PATTERN_OPTION.match(arg) for arg in args):
                files = files[1:]
            if name.endswith("grep") and recursive_grep_reaches_env(args, files, cwd):
                block()
            args = files
        if any(mentions_env(arg) for arg in args):
            block()


def main():
    data = json.load(sys.stdin)
    tool_input = data.get("tool_input", {})
    if data.get("tool_name") == "Bash":
        check_command(tool_input.get("command", ""), data.get("cwd") or os.getcwd())
        return
    for key in ("file_path", "notebook_path", "path", "glob"):
        value = tool_input.get(key)
        if value and (is_env_path(value) or mentions_env(value)):
            block()


main()
