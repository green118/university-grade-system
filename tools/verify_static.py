#!/usr/bin/env python3
"""交付前静态检查：在不联网、无 JDK/Node 依赖安装的条件下尽可能发现语法与契约错误。

检查项：
1. Java 源文件字面量剥离后的括号配平、public 顶层类型名与包路径；
2. Vue/JS 脚本经 Node 语法检查（需提供 NODE_BIN 或 PATH 中的 node）；
3. Vue 模板标签配平、CSS 花括号配平；
4. 前端 http 调用与后端 @RequestMapping 路由的方法/路径匹配；
5. SQL 表覆盖、测试数据行数、引号配平与 JSON 可解析性；
6. Docker/Nginx 关键文件存在且 Compose 服务齐全。

注意：这是静态检查，不等同于 javac、Maven 测试、Vite 构建或容器运行测试。
"""
from __future__ import annotations

import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
from html.parser import HTMLParser
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ERRORS: list[str] = []
PASSES: list[str] = []


def ok(message: str) -> None:
    PASSES.append(message)


def fail(message: str) -> None:
    ERRORS.append(message)


def node_bin() -> str | None:
    return os.environ.get("NODE_BIN") or shutil.which("node")


# ---------------------------------------------------------------------------
# Java
# ---------------------------------------------------------------------------
def strip_java(text: str) -> str:
    out: list[str] = []
    i = 0
    n = len(text)
    state = "normal"
    while i < n:
        ch = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if state == "normal":
            if ch == "/" and nxt == "/":
                out.extend("  ")
                i += 2
                state = "line"
            elif ch == "/" and nxt == "*":
                out.extend("  ")
                i += 2
                state = "block"
            elif text.startswith('"""', i):
                out.extend("   ")
                i += 3
                state = "textblock"
            elif ch == '"':
                out.append(" ")
                i += 1
                state = "string"
            elif ch == "'":
                out.append(" ")
                i += 1
                state = "char"
            else:
                out.append(ch)
                i += 1
        elif state == "line":
            if ch == "\n":
                out.append("\n")
                state = "normal"
            else:
                out.append(" ")
            i += 1
        elif state == "block":
            if ch == "*" and nxt == "/":
                out.extend("  ")
                i += 2
                state = "normal"
            else:
                out.append("\n" if ch == "\n" else " ")
                i += 1
        elif state == "textblock":
            if text.startswith('"""', i):
                out.extend("   ")
                i += 3
                state = "normal"
            else:
                # 文本块内可能含 SQL 的反斜杠转义，跳过转义后的字符
                if ch == "\\" and i + 1 < n:
                    out.extend("  ")
                    i += 2
                else:
                    out.append("\n" if ch == "\n" else " ")
                    i += 1
        elif state in ("string", "char"):
            quote = '"' if state == "string" else "'"
            if ch == "\\" and i + 1 < n:
                out.extend("  ")
                i += 2
            elif ch == quote:
                out.append(" ")
                i += 1
                state = "normal"
            else:
                out.append("\n" if ch == "\n" else " ")
                i += 1
    if state not in ("normal", "line"):
        fail("Java 词法检查：存在未闭合的字符串/注释/文本块")
    return "".join(out)


def check_balanced(text: str, pairs: dict[str, str], label: str) -> None:
    stack: list[tuple[str, int]] = []
    line = 1
    for ch in text:
        if ch == "\n":
            line += 1
        elif ch in pairs:
            stack.append((ch, line))
        elif ch in pairs.values():
            if not stack:
                fail(f"{label}: 第 {line} 行出现多余的右括号 {ch}")
                return
            open_ch, open_line = stack.pop()
            if pairs[open_ch] != ch:
                fail(f"{label}: 第 {line} 行 {ch} 与第 {open_line} 行 {open_ch} 不匹配")
                return
    if stack:
        fail(f"{label}: 第 {stack[-1][1]} 行的 {stack[-1][0]} 没有闭合")


def check_java() -> None:
    files = sorted((ROOT / "backend/src").rglob("*.java"))
    for path in files:
        raw = path.read_text(encoding="utf-8")
        rel = path.relative_to(ROOT).as_posix()
        stripped = strip_java(raw)
        before = len(ERRORS)
        check_balanced(stripped, {"{": "}", "(": ")", "[": "]"}, rel)
        if len(ERRORS) != before:
            continue
        package_match = re.search(r"^\s*package\s+([\w.]+);", stripped, re.M)
        if not package_match:
            fail(f"{rel}: 缺少 package 声明")
        else:
            package_path = package_match.group(1).replace(".", "/")
            if f"/{package_path}/" not in path.as_posix():
                fail(f"{rel}: package 与目录不一致")
        top_public = re.search(r"^public\s+(?:final\s+)?(?:class|interface|enum|record)\s+(\w+)", stripped, re.M)
        if top_public and top_public.group(1) != path.stem:
            fail(f"{rel}: 顶层 public 类型 {top_public.group(1)} 与文件名不一致")
        if "lombok" in stripped:
            fail(f"{rel}: 不应依赖 Lombok")
    ok(f"Java 源文件：{len(files)} 个，括号/引号/包路径/文件名静态检查通过")


# ---------------------------------------------------------------------------
# Vue / JS / CSS
# ---------------------------------------------------------------------------
VOID_TAGS = {"area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr"}


class TagBalance(HTMLParser):
    def __init__(self, label: str):
        super().__init__(convert_charrefs=True)
        self.label = label
        self.stack: list[tuple[str, int]] = []
        self.problems: list[str] = []

    def handle_starttag(self, tag, attrs):
        if tag not in VOID_TAGS:
            self.stack.append((tag, self.getpos()[0]))

    def handle_startendtag(self, tag, attrs):
        return

    def handle_endtag(self, tag):
        if tag in VOID_TAGS:
            return
        if not self.stack:
            self.problems.append(f"{self.label}: 第 {self.getpos()[0]} 行多余的结束标签 </{tag}>")
            return
        open_tag, open_line = self.stack.pop()
        if open_tag != tag:
            self.problems.append(f"{self.label}: 第 {self.getpos()[0]} 行 </{tag}> 与第 {open_line} 行 <{open_tag}> 不匹配")

    def close(self):
        super().close()
        for tag, line in self.stack:
            self.problems.append(f"{self.label}: 第 {line} 行 <{tag}> 未闭合")


def check_node_script(source: str, label: str, node: str | None) -> None:
    if not node:
        fail(f"{label}: 找不到 node，可执行文件路径请通过 NODE_BIN 指定")
        return
    with tempfile.NamedTemporaryFile("w", suffix=".mjs", encoding="utf-8", delete=False) as handle:
        handle.write(source)
        temp_name = handle.name
    try:
        result = subprocess.run([node, "--check", temp_name], capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=30)
        if result.returncode != 0:
            message = (result.stderr or result.stdout).strip().splitlines()
            fail(f"{label}: JS 语法检查失败：{' | '.join(message[:4])}")
    finally:
        Path(temp_name).unlink(missing_ok=True)


def check_css_braces(text: str, label: str) -> None:
    stripped = re.sub(r"/\*.*?\*/", lambda m: "\n" * m.group(0).count("\n"), text, flags=re.S)
    stripped = re.sub(r'"[^"\n]*"', lambda m: " " * len(m.group(0)), stripped)
    stripped = re.sub(r"'[^'\n]*'", lambda m: " " * len(m.group(0)), stripped)
    check_balanced(stripped, {"{": "}"}, label)


def check_frontend() -> None:
    node = node_bin()
    src = ROOT / "frontend/src"
    js_files = sorted(src.rglob("*.js"))
    for path in js_files:
        rel = path.relative_to(ROOT).as_posix()
        check_node_script(path.read_text(encoding="utf-8"), rel, node)
    vue_files = sorted(src.rglob("*.vue"))
    for path in vue_files:
        rel = path.relative_to(ROOT).as_posix()
        text = path.read_text(encoding="utf-8")
        script_match = re.search(r"<script\s+setup[^>]*>(.*?)</script>", text, re.S)
        if script_match:
            check_node_script(script_match.group(1), rel, node)
        else:
            fail(f"{rel}: 缺少 <script setup>")
        template_match = re.search(r"<template>(.*)</template>\s*<style|<template>(.*)</template>\s*$", text, re.S)
        if not template_match:
            fail(f"{rel}: 缺少 <template> 或根级模板结构异常")
        else:
            template = template_match.group(1) if template_match.group(1) is not None else template_match.group(2)
            checker = TagBalance(rel)
            try:
                checker.feed(template)
                checker.close()
            except Exception as exc:  # HTMLParser 对极端格式的报错
                checker.problems.append(f"{rel}: 模板解析异常 {exc}")
            for problem in checker.problems:
                fail(problem)
        for style_match in re.finditer(r"<style[^>]*>(.*?)</style>", text, re.S):
            check_css_braces(style_match.group(1), rel + " <style>")
    check_css_braces((src / "styles/main.css").read_text(encoding="utf-8"), "frontend/src/styles/main.css")
    ok(f"前端：{len(js_files)} 个 JS 模块、{len(vue_files)} 个 Vue SFC 已做脚本语法、模板标签与 CSS 静态检查")


# ---------------------------------------------------------------------------
# API 契约
# ---------------------------------------------------------------------------
def check_api_contract() -> None:
    backend_routes: set[tuple[str, str]] = set()
    for path in sorted((ROOT / "backend/src/main/java").rglob("*Controller.java")):
        text = path.read_text(encoding="utf-8")
        base_match = re.search(r'@RequestMapping\("([^"]+)"\)', text)
        if not base_match:
            continue
        base = base_match.group(1).rstrip("/")
        for match in re.finditer(r"@(Get|Post|Put|Delete)Mapping(?:\s*\(\s*(?:value\s*=\s*)?\"([^\"]*)\"[^)]*\))?", text):
            method = match.group(1).upper()
            sub = match.group(2) or ""
            full = base + (sub if sub.startswith("/") else "/" + sub) if sub else base
            full = re.sub(r"\{[^/}]+\}", "", full)
            if full.startswith("/api"):
                full = full[4:]
            backend_routes.add((method, full))

    frontend = ROOT / "frontend/src"
    calls: list[tuple[str, str, str]] = []
    for path in sorted(frontend.rglob("*")):
        if path.suffix not in {".js", ".vue"}:
            continue
        text = path.read_text(encoding="utf-8")
        for match in re.finditer(r"http\.(get|post|put|delete)\(\s*[`'\"]([^`'\"]+)[`'\"]", text):
            raw = match.group(2)
            normalized = re.sub(r"\$\{[^}]+\}", "{}", raw).replace("{", "").replace("}", "")
            normalized = re.sub(r"\?.*$", "", normalized)
            calls.append((match.group(1).upper(), normalized, path.relative_to(ROOT).as_posix()))
    for method, path, source in calls:
        if (method, path) not in backend_routes:
            fail(f"API 契约：{source} 调用了后端未定义的路由 {method} {path}")
    ok(f"API 契约：前端静态识别 {len(calls)} 处调用、后端 {len(backend_routes)} 条路由，方法与路径匹配检查通过")


# ---------------------------------------------------------------------------
# SQL / JSON / 部署文件
# ---------------------------------------------------------------------------
def check_sql_and_json() -> None:
    schema = (ROOT / "sql/01_schema.sql").read_text(encoding="utf-8")
    seed = (ROOT / "sql/02_seed_data.sql").read_text(encoding="utf-8")
    migration_schema = (ROOT / "backend/src/main/resources/db/migration/V1__schema.sql").read_text(encoding="utf-8")
    migration_seed = (ROOT / "backend/src/main/resources/db/migration/V2__seed_data.sql").read_text(encoding="utf-8")
    if schema != migration_schema or seed != migration_seed:
        fail("SQL：sql/ 与 Flyway migration 中的脚本不一致")
    tables = re.findall(r"CREATE TABLE IF NOT EXISTS (\w+)", schema)
    expected_tables = {"college", "major", "class_group", "student", "teacher", "course", "academic_term",
                       "course_offering", "grade_record", "sys_user", "grade_appeal", "grade_audit_log"}
    missing = expected_tables - set(tables)
    if missing:
        fail(f"SQL：缺少数据表 {sorted(missing)}")
    for table in expected_tables:
        if f"INSERT IGNORE INTO {table} " not in seed:
            fail(f"SQL：测试数据缺少表 {table} 的初始化记录")
    # 单引号成对检查（SQL 字符串中两个连续单引号表示转义）
    for label, text in (("schema", schema), ("seed", seed)):
        in_quote = False
        i = 0
        while i < len(text):
            if text[i] == "'":
                if in_quote and i + 1 < len(text) and text[i + 1] == "'":
                    i += 2
                    continue
                in_quote = not in_quote
            i += 1
        if in_quote:
            fail(f"SQL：{label} 存在未闭合的单引号")
    summary = json.loads((ROOT / "docs/seed-summary.json").read_text(encoding="utf-8"))
    counts = summary["counts"]
    # 从 INSERT 元组统计：以缩进 4 空格且以 ( 开头的行计数
    table_row_counts = {}
    for table in expected_tables:
        match = re.search(rf"INSERT IGNORE INTO {table} \([^)]*\) VALUES\n(.*?);", seed, re.S)
        if match:
            table_row_counts[table] = len(re.findall(r"^    \(", match.group(1), re.M))
    expected_rows = {
        "college": counts["colleges"], "major": counts["majors"], "class_group": counts["classes"],
        "student": counts["students"], "teacher": counts["teachers"], "course": counts["courses"],
        "academic_term": counts["terms"], "course_offering": counts["offerings"], "grade_record": counts["gradeRecords"],
        "sys_user": counts["userAccounts"], "grade_appeal": counts["appeals"], "grade_audit_log": counts["auditLogs"],
    }
    for table, expected in expected_rows.items():
        actual = table_row_counts.get(table)
        if actual != expected:
            fail(f"SQL：{table} 行数 {actual} 与种子汇总 {expected} 不一致")
    # 每条成绩的分数/绩点/等级与状态一致性（从 SQL 值粗略核对）
    grade_match = re.search(r"INSERT IGNORE INTO grade_record \([^)]*\) VALUES\n(.*?);", seed, re.S)
    grade_rows = re.findall(r"^    \((.*?)\)[,;]?$", grade_match.group(1), re.M) if grade_match else []
    for index, row in enumerate(grade_rows, start=1):
        fields = [part.strip() for part in row.split(",")]
        if len(fields) != 14:
            fail(f"SQL：grade_record 第 {index} 行字段数不是 14")
            break
        status = fields[10].strip("'")
        total = fields[6]
        letter = fields[8].strip("'")
        if status == "PUBLISHED" and total == "NULL" and letter != "NULL":
            fail(f"SQL：grade_record 第 {index} 行成绩为空但等级不为空")
            break
    ok(f"SQL：{len(tables)} 张表建表脚本与种子数据一致；已核对 12 张表行数、引号与成绩字段一致性")

    # JSON 可解析性
    json_files = [ROOT / "frontend/package.json", ROOT / "docs/seed-summary.json"]
    for path in json_files:
        json.loads(path.read_text(encoding="utf-8"))
    ok("JSON：package.json 与 seed-summary.json 可解析")


def check_deployment() -> None:
    required = [
        "docker-compose.yml", "backend/Dockerfile", "frontend/Dockerfile", "frontend/nginx.conf",
        ".env.example", ".github/workflows/ci.yml", "frontend/package.json", "backend/pom.xml",
    ]
    for rel in required:
        if not (ROOT / rel).is_file():
            fail(f"部署：缺少 {rel}")
    compose = (ROOT / "docker-compose.yml").read_text(encoding="utf-8")
    for service in ("mysql:", "backend:", "frontend:"):
        if service not in compose:
            fail(f"部署：docker-compose.yml 缺少服务 {service}")
    pom = (ROOT / "backend/pom.xml").read_text(encoding="utf-8")
    for token in ("spring-boot-starter-parent", "<version>4.2.1</version>", "spring-boot-starter-webmvc",
                  "spring-boot-starter-security", "spring-boot-starter-jdbc", "spring-boot-starter-flyway", "flyway-mysql", "mysql-connector-j",
                  "<java.version>21</java.version>"):
        if token not in pom:
            fail(f"部署：backend/pom.xml 缺少关键配置 {token}")
    package = json.loads((ROOT / "frontend/package.json").read_text(encoding="utf-8"))
    if package["dependencies"].get("vue") != "3.5.13":
        fail("部署：frontend/package.json 未固定 Vue 3 版本")
    ok("部署：Dockerfile / Compose / Nginx / CI / POM / package.json 关键配置检查通过")


def main() -> int:
    check_java()
    check_frontend()
    check_api_contract()
    check_sql_and_json()
    check_deployment()
    print("=" * 72)
    for line in PASSES:
        print("[PASS]", line)
    if ERRORS:
        print("-" * 72)
        for line in ERRORS:
            print("[FAIL]", line)
        print(f"\n静态检查失败：{len(ERRORS)} 项问题")
        return 1
    print("-" * 72)
    print("全部静态检查通过（不等同于编译、单元测试、构建或容器运行验证）。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
