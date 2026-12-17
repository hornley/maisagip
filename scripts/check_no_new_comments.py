import argparse
import ast
import collections
import pathlib
import subprocess
import sys

import yaml
from tree_sitter_language_pack import get_parser


PARSERS = {
    ".gitignore": "gitignore",
    ".css": "css",
    ".html": "html",
    ".ini": "ini",
    ".json": "json",
    ".js": "javascript",
    ".kt": "kotlin",
    ".kts": "kotlin",
    ".xml": "xml",
    ".properties": "properties",
    ".py": "python",
    ".sh": "bash",
    ".toml": "toml",
    ".yaml": "yaml",
    ".yml": "yaml",
}
JAVASCRIPT_TYPES = {"", "module", "text/javascript", "application/javascript", "text/ecmascript", "application/ecmascript"}
JSON_TYPES = {"application/json", "application/ld+json"}
NON_CODE = {
    ".md",
    ".rst",
    ".txt",
    ".csv",
    ".lock",
    ".svg",
    ".png",
    ".jpg",
    ".jpeg",
    ".webp",
    ".gif",
    ".ico",
    ".pdf",
    ".ttf",
}


def git(*args):
    return subprocess.run(["git", *args], check=True, capture_output=True).stdout


def changed_files(base):
    result = git("diff", "--name-status", "-M", base, "--").decode().splitlines()
    changes = []
    for row in result:
        fields = row.split("\t")
        if fields[0].startswith("R"):
            changes.append((fields[2], fields[1]))
        elif fields[0] != "D":
            changes.append((fields[1], fields[1]))
    tracked = {new for new, _ in changes}
    untracked = git("ls-files", "--others", "--exclude-standard").decode().splitlines()
    changes.extend((path, path) for path in untracked if path not in tracked)
    return changes


def belongs_to_nested_repository(path):
    target = pathlib.Path(path)
    return (target.is_dir() and (target / ".git").exists()) or any(
        (parent / ".git").exists() for parent in target.parents if parent != pathlib.Path(".")
    )


def contents(revision, path):
    if revision == "WORKTREE":
        return pathlib.Path(path).read_bytes()
    return git("show", f"{revision}:{path}")


def parser_comments(data, language, filename):
    tree = get_parser(language).parse(data)
    if tree.root_node.has_error:
        raise ValueError(f"embedded {language} parse failed in {filename}")
    found = []
    stack = [tree.root_node]
    while stack:
        node = stack.pop()
        if node.type in {"comment", "line_comment", "block_comment", "multiline_comment"}:
            found.append(("comment", data[node.start_byte:node.end_byte].decode("utf-8")))
        stack.extend(node.children)
    return found


def html_attributes(element, data):
    start_tag = next((child for child in element.named_children if child.type == "start_tag"), None)
    if start_tag is None:
        return {}
    attributes = {}
    for child in start_tag.named_children:
        if child.type != "attribute" or not child.named_children:
            continue
        name = data[child.named_children[0].start_byte:child.named_children[0].end_byte].decode("utf-8").lower()
        value = child.named_children[1] if len(child.named_children) > 1 else None
        if value is None:
            attributes[name] = ""
        elif value.type == "quoted_attribute_value":
            value = next((part for part in value.named_children if part.type == "attribute_value"), None)
            attributes[name] = data[value.start_byte:value.end_byte].decode("utf-8") if value else ""
        else:
            attributes[name] = data[value.start_byte:value.end_byte].decode("utf-8")
    return attributes


def embedded_html_comments(node, data, filename):
    if node.type not in {"script_element", "style_element"}:
        return []
    attributes = html_attributes(node, data)
    raw_text = next((child for child in node.named_children if child.type == "raw_text"), None)
    body = data[raw_text.start_byte:raw_text.end_byte] if raw_text else b""
    if not body.strip():
        return []
    if node.type == "script_element":
        if "src" in attributes:
            return []
        script_type = attributes.get("type", "").lower().split(";", 1)[0].strip()
        if script_type in JAVASCRIPT_TYPES:
            return parser_comments(body, "javascript", filename)
        if script_type in JSON_TYPES:
            tree = get_parser("json").parse(body)
            if tree.root_node.has_error:
                raise ValueError(f"embedded JSON parse failed in {filename}")
            return []
        raise ValueError(f"unsupported inline script type {script_type!r} in {filename}")
    style_type = attributes.get("type", "text/css").lower().strip()
    if style_type not in {"", "text/css"}:
        raise ValueError(f"unsupported inline style type {style_type!r} in {filename}")
    return parser_comments(body, "css", filename)


def extract(data, suffix, filename):
    text = data.decode("utf-8")
    parser_name = PARSERS[suffix]
    tree = get_parser(parser_name).parse(data)
    if tree.root_node.has_error:
        raise ValueError(f"syntax parse failed for {filename}")
    found = []
    stack = [tree.root_node]
    while stack:
        node = stack.pop()
        if node.type in {"comment", "line_comment", "block_comment", "multiline_comment"}:
            found.append(("comment", data[node.start_byte:node.end_byte].decode("utf-8")))
        if suffix == ".html":
            found.extend(embedded_html_comments(node, data, filename))
        stack.extend(node.children)
    if suffix in {".yaml", ".yml"}:
        documents = yaml.safe_load_all(text)
        pending = list(documents)
        visited = set()
        while pending:
            value = pending.pop()
            if isinstance(value, dict):
                if id(value) in visited:
                    continue
                visited.add(id(value))
                for key, child in value.items():
                    if key == "run":
                        if not isinstance(child, str):
                            raise ValueError(f"non-text run value in {filename}")
                        shell_data = child.encode("utf-8")
                        shell_tree = get_parser("bash").parse(shell_data)
                        if shell_tree.root_node.has_error:
                            raise ValueError(f"embedded Bash parse failed in {filename}")
                        shell_stack = [shell_tree.root_node]
                        while shell_stack:
                            shell_node = shell_stack.pop()
                            if shell_node.type == "comment":
                                found.append(("comment", shell_data[shell_node.start_byte:shell_node.end_byte].decode("utf-8")))
                            shell_stack.extend(shell_node.children)
                    pending.append(child)
            elif isinstance(value, list):
                if id(value) in visited:
                    continue
                visited.add(id(value))
                pending.extend(value)
    if suffix == ".py":
        module = ast.parse(text, filename=filename)
        for node in ast.walk(module):
            if isinstance(node, (ast.Module, ast.FunctionDef, ast.AsyncFunctionDef, ast.ClassDef)):
                body = node.body
            else:
                continue
            if body:
                first = body[0]
                if isinstance(first, ast.Expr) and isinstance(first.value, ast.Constant) and isinstance(first.value.value, str):
                    found.append(("docstring", first.value.value))
    return found


def main():
    cli = argparse.ArgumentParser()
    cli.add_argument("--base", required=True)
    args = cli.parse_args()
    failures = []
    checked = 0
    for candidate, prior in changed_files(args.base):
        if belongs_to_nested_repository(candidate):
            continue
        path = pathlib.Path(candidate)
        suffix = path.name if path.name in PARSERS else path.suffix.lower()
        if suffix in NON_CODE:
            continue
        if suffix not in PARSERS:
            failures.append(f"unsupported changed file type: {candidate}")
            continue
        try:
            current = extract(contents("WORKTREE", candidate), suffix, candidate)
            try:
                baseline_path = pathlib.Path(prior)
                baseline_suffix = baseline_path.name if baseline_path.name in PARSERS else baseline_path.suffix.lower()
                baseline = extract(contents(args.base, prior), baseline_suffix, prior)
            except subprocess.CalledProcessError:
                baseline = []
            remaining = collections.Counter(baseline)
            added = []
            for item in current:
                if remaining[item]:
                    remaining[item] -= 1
                else:
                    added.append(item)
            checked += 1
            failures.extend(f"new {kind} in {candidate}: {value!r}" for kind, value in added)
        except (UnicodeDecodeError, ValueError, SyntaxError, yaml.YAMLError, subprocess.CalledProcessError) as error:
            failures.append(f"cannot classify {candidate}: {error}")
    if failures:
        print("\n".join(failures), file=sys.stderr)
        return 1
    print(f"No new comments or docstrings in {checked} changed code files.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
