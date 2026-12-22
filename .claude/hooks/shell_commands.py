"""훅에서 함께 쓰는 함수."""
import os
import re
import shlex
import subprocess
import sys


def split_commands(text):
    """명령 줄을 (개별 명령의 토큰 목록, 리다이렉션 대상 파일 목록)으로 나눈다.

    따옴표 안의 글자는 나누지 않는다.
    """
    text = text.replace("\\\n", " ")
    # heredoc 본문(커밋 메시지 등)은 명령이 아니므로 뺀다.
    text = re.sub(r"<<-?\s*(['\"]?)(\w+)\1([^\n]*)\n.*?^\s*\2\s*$", r"\3\n", text, flags=re.S | re.M)
    text = re.sub(r"\d*>&\d", " ", text)

    lexer = shlex.shlex(text, posix=True, punctuation_chars=";&|()<>\n")
    lexer.whitespace = " \t\r"
    lexer.whitespace_split = True
    lexer.commenters = ""
    try:
        tokens = list(lexer)
    except ValueError:  # 따옴표를 해석할 수 없으면 단순하게 나눈다.
        return [part.split() for part in re.split(r"[;&|()\n]+", text) if part.split()], []

    commands, redirects, current, is_redirect = [], [], [], False
    for token in tokens:
        if is_redirect:
            redirects.append(token)
            is_redirect = False
        elif token and set(token) <= set(";&|()<>\n"):
            if "<" in token or ">" in token:
                if current and current[-1].isdigit():
                    current.pop()
                is_redirect = True
            else:
                commands.append(current)
                current = []
        else:
            current.append(token)
    commands.append(current)
    return [command for command in commands if command], redirects


def block(reason):
    print(f"차단: {reason}", file=sys.stderr)
    sys.exit(2)


def git(cwd, *args):
    result = subprocess.run(
        ["git", "-C", cwd, "-c", "core.quotepath=off", *args],
        capture_output=True, text=True, stdin=subprocess.DEVNULL,
    )
    return result.stdout


def skip_prefix(tokens):
    """환경변수 지정이나 sudo처럼 실제 명령 앞에 붙는 말을 뺀다."""
    i = 0
    while i < len(tokens) and (re.match(r"^\w+=", tokens[i]) or tokens[i] in {
            "command", "env", "sudo", "time", "exec", "then", "do", "else", "if", "!", "{"}):
        i += 1
    return tokens[i:]


def parse_git(tokens, cwd):
    """git 명령이면 (작업 폴더, 하위 명령, 인자)를 돌려준다."""
    tokens = skip_prefix(tokens)
    if not tokens or os.path.basename(tokens[0]) != "git":
        return None
    i = 1
    while i < len(tokens) and tokens[i].startswith("-"):
        if tokens[i] in {"-C", "-c", "--git-dir", "--work-tree"}:
            if tokens[i] == "-C" and i + 1 < len(tokens):
                cwd = os.path.join(cwd, os.path.expanduser(tokens[i + 1]))
            i += 1
        i += 1
    if i >= len(tokens):
        return None
    return cwd, tokens[i], tokens[i + 1:]
