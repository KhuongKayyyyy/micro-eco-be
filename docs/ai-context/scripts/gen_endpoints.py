#!/usr/bin/env python3
"""Regenerate the endpoint tables in docs/ai-context/02-endpoints.md (stdlib only).

Usage (from anywhere):  python docs/ai-context/scripts/gen_endpoints.py [--check]

Scans every *Controller.java under <repo>/<service>/src/main/java/**/controller/ and rewrites ONLY the text between
the markers  <!-- endpoints:start -->  and  <!-- endpoints:end -->  in 02-endpoints.md. Hand-written text outside the
markers is kept. The "Total: N endpoints in M services" sentence is updated when present.
With --check nothing is written; the exit code is 1 when the file is out of date.

Access labels mirror api-gateway/.../security/AccessPolicy.java (keep resolve_access() in sync with it).
"""
import re
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[3]
DOC = REPO / "docs" / "ai-context" / "02-endpoints.md"
START = "<!-- endpoints:start -->"
END = "<!-- endpoints:end -->"

SERVICES = [
    ("productService", 8080), ("cartService", 8081), ("inventoryService", 8082), ("orderService", 8083),
    ("paymentService", 8084), ("shippingService", 8085), ("userService", 8086), ("reviewService", 8087),
    ("searchService", 8088), ("notificationService", 8089), ("analyticsService", 8090),
]

MAPPINGS = {
    "GetMapping": "GET", "PostMapping": "POST", "PutMapping": "PUT",
    "PatchMapping": "PATCH", "DeleteMapping": "DELETE",
}
CATALOG_PREFIXES = ["/api/v1/products", "/api/v1/brands", "/brand", "/product-categories", "/articles"]

STRING_RE = r'"((?:[^"\\]|\\.)*)"'


def matches(path, prefix):
    return path == prefix or path.startswith(prefix + "/")


def resolve_access(method, path):
    """Same decision order as AccessPolicy.resolve plus the /internal block done by AuthenticationGlobalFilter."""
    if path == "/internal" or path.startswith("/internal/"):
        return "blocked (404)"
    if matches(path, "/api/v1/auth"):
        return "public"
    if matches(path, "/api/v1/admin"):
        return "ADMIN"
    read = method in ("GET", "HEAD")
    if any(matches(path, p) for p in CATALOG_PREFIXES):
        return "public" if read else "ADMIN"
    if read and matches(path, "/api/v1/search"):
        return "public"
    if matches(path, "/api/v1/cart") or matches(path, "/api/v1/guest-cart"):
        if path.endswith("/merge-to-user") or path.endswith("/merge-from-guest"):
            return "USER"
        return "USER or GUEST"
    return "USER"


def read_annotation(lines, i):
    """Return (text, next_index) of the annotation starting at lines[i], following parentheses over several lines."""
    text = lines[i].strip()
    depth = paren_balance(text)
    j = i + 1
    while depth > 0 and j < len(lines):
        text += " " + lines[j].strip()
        depth = paren_balance(text)
        j += 1
    return text, j


def paren_balance(text):
    """Parentheses left open, ignoring the ones inside string literals."""
    stripped = re.sub(STRING_RE, '""', text)
    return stripped.count("(") - stripped.count(")")


def annotation_name(text):
    m = re.match(r"@(\w+)", text)
    return m.group(1) if m else ""


def annotation_args(text):
    m = re.match(r"@\w+\s*\((.*)\)\s*$", text, re.S)
    return m.group(1) if m else ""


def join_strings(segment):
    """Concatenate the string literals of an expression such as "a" + "b"."""
    return "".join(re.findall(STRING_RE, segment))


def attribute_segment(args, names):
    """Value text of the first attribute in `names`, or of the lone positional argument."""
    for name in names:
        m = re.search(r"\b" + name + r"\s*=\s*", args)
        if m:
            rest = args[m.end():]
            end = re.search(r',\s*\w+\s*=', rest)
            return rest[:end.start()] if end else rest
    if "=" not in re.sub(STRING_RE, '""', args):
        return args
    return None


def mapping_paths(args):
    segment = attribute_segment(args, ["value", "path"])
    if segment is None:
        return [""]
    segment = segment.strip()
    if segment.startswith("{"):
        return [join_strings(part) for part in segment.strip("{} ").split(",") if '"' in part]
    return [join_strings(segment)]


def mapping_methods(text):
    return re.findall(r"RequestMethod\.(\w+)", text)


def header_names(signature):
    names = []
    for m in re.finditer(r"@RequestHeader\s*\(([^)]*)\)", signature):
        found = re.search(r'(?:value|name)\s*=\s*"([^"]*)"|^\s*"([^"]*)"', m.group(1))
        if found:
            names.append(found.group(1) or found.group(2))
    return names


def join_path(base, sub):
    path = (base.rstrip("/") + "/" + sub.lstrip("/")) if sub else base
    return path if path.startswith("/") else "/" + path


def parse_controller(file):
    lines = file.read_text(encoding="utf-8").splitlines()
    base = ""
    has_class_path = False
    endpoints = []
    pending = []
    i = 0
    while i < len(lines):
        line = lines[i].strip()
        if line.startswith("@"):
            start_line = i + 1
            text, i = read_annotation(lines, i)
            pending.append((annotation_name(text), text, start_line))
            continue
        if not line or line.startswith(("//", "/*", "*", "*/")):
            i += 1
            continue
        if re.search(r"\b(class|interface|record|enum)\b", line) and "(" not in line.split("{")[0].split("class")[0]:
            for name, text, _ in pending:
                if name == "RequestMapping":
                    paths = mapping_paths(annotation_args(text))
                    base = paths[0] if paths else ""
                    has_class_path = bool(base)
            pending = []
            i += 1
            continue
        if not any(name in MAPPINGS or name == "RequestMapping" for name, _, _ in pending):
            # Not an endpoint method (field, statement inside a method body, closing brace...): skip this line only.
            # Collecting a "signature" here would swallow the annotations of the next endpoint.
            pending = []
            i += 1
            continue
        # method declaration (possibly multi-line): collect until the opening brace or semicolon
        signature = line
        j = i
        while "{" not in signature and ";" not in signature and j + 1 < len(lines):
            j += 1
            signature += " " + lines[j].strip()
        headers = header_names(signature)
        summary = ""
        for name, text, _ in pending:
            if name == "Operation":
                m = re.search(r"\bsummary\s*=\s*((?:\s*" + STRING_RE + r"\s*\+?)+)", text)
                if m:
                    summary = join_strings(m.group(1))
        for name, text, line_no in pending:
            if name in MAPPINGS:
                methods = [MAPPINGS[name]]
            elif name == "RequestMapping":
                methods = mapping_methods(text) or ["GET"]
            else:
                continue
            for sub in mapping_paths(annotation_args(text)):
                for method in methods:
                    endpoints.append({
                        "method": method, "path": join_path(base, sub), "line": line_no,
                        "headers": headers, "summary": summary or "",
                    })
        pending = []
        i = j + 1
    return base, has_class_path, endpoints


def find_controllers(service):
    root = REPO / service / "src" / "main" / "java"
    return sorted(root.rglob("*Controller.java"), key=lambda p: p.name) if root.is_dir() else []


def build_tables():
    out = []
    total = 0
    service_count = 0
    for service, port in SERVICES:
        controllers = find_controllers(service)
        parsed = [(f, *parse_controller(f)) for f in controllers]
        parsed = [p for p in parsed if p[3]]
        if not parsed:
            continue
        service_count += 1
        out.append(f"## {service} ({port})")
        out.append("")
        for file, base, has_class_path, endpoints in parsed:
            label = f"`{base}`" if has_class_path else "`(method-level paths)`"
            out.append(f"**{file.stem}** {label}")
            out.append("")
            out.append("| Method | Path | Line | Access | Headers | Summary |")
            out.append("|---|---|---|---|---|---|")
            for e in endpoints:
                headers = ", ".join(f"`{h}`" for h in sorted(e["headers"]))
                summary = e["summary"].replace("|", "\\|")
                out.append(
                    f"| {e['method']} | `{e['path']}` | {file.name}:{e['line']} | "
                    f"{resolve_access(e['method'], e['path'])} | {headers} | {summary} |")
                total += 1
            out.append("")
    return "\n".join(out).rstrip() + "\n", total, service_count


def main():
    check = "--check" in sys.argv
    tables, total, service_count = build_tables()
    text = DOC.read_text(encoding="utf-8")
    if START not in text or END not in text:
        sys.exit(f"Markers {START} / {END} not found in {DOC}")
    head, rest = text.split(START, 1)
    _, tail = rest.split(END, 1)
    new_text = head + START + "\n\n" + tables + "\n" + END + tail
    new_text = re.sub(r"Total: \d+ endpoints in \d+ services",
                      f"Total: {total} endpoints in {service_count} services", new_text, count=1)
    if new_text == text:
        print(f"02-endpoints.md is up to date ({total} endpoints in {service_count} services).")
        return
    if check:
        print("02-endpoints.md is out of date; run this script without --check.")
        sys.exit(1)
    DOC.write_text(new_text, encoding="utf-8", newline="\n")
    print(f"Updated {DOC} ({total} endpoints in {service_count} services).")


if __name__ == "__main__":
    main()
