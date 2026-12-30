#!/usr/bin/env python3
"""生成课程提交物：源码压缩包、独立文档副本与交付说明。"""
from __future__ import annotations

import hashlib
import shutil
import zipfile
from collections import Counter
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DELIVERABLES = ROOT / "deliverables"
ARCHIVE = DELIVERABLES / "大学成绩管理系统_项目源码.zip"
REPORT = ROOT / "docs/大学成绩管理系统设计报告.docx"
AI_LOG = ROOT / "docs/AI对话记录.md"
VERIFICATION = ROOT / "docs/VERIFICATION.md"
PDF_PREVIEW = DELIVERABLES / "大学成绩管理系统_设计报告预览.pdf"
DELIVERY_NOTE = DELIVERABLES / "大学成绩管理系统_交付说明.md"

EXCLUDED_DIRS = {".git", "target", "node_modules", "dist", ".idea", ".vscode", ".vite", "deliverables", "__pycache__", ".pytest_cache"}
EXCLUDED_FILES = {"verify-output.txt", "validate-seed-output.txt", ".DS_Store", "Thumbs.db"}
MAX_BYTES = 2_000_000


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def included_files() -> list[Path]:
    files: list[Path] = []
    for path in sorted(ROOT.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(ROOT)
        parts = rel.parts
        if any(part in EXCLUDED_DIRS for part in parts):
            continue
        if rel.as_posix().startswith("docs/images/"):
            continue
        if path.name in EXCLUDED_FILES or path.name.endswith((".log", ".tmp", ".pyc")):
            continue
        if path.name == ".env" or (path.name.startswith(".env.") and path.name != ".env.example"):
            continue
        files.append(path)
    return files


def build_archive(files: list[Path]) -> None:
    DELIVERABLES.mkdir(parents=True, exist_ok=True)
    ARCHIVE.unlink(missing_ok=True)
    with zipfile.ZipFile(ARCHIVE, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for path in files:
            rel = path.relative_to(ROOT).as_posix()
            archive.write(path, f"university-grade-system/{rel}")
    with zipfile.ZipFile(ARCHIVE, "r") as archive:
        bad = archive.testzip()
        if bad:
            raise RuntimeError(f"压缩包 CRC 校验失败：{bad}")
        names = archive.namelist()
    if len(names) != len(files):
        raise RuntimeError("压缩包条目数量与源文件数量不一致")
    forbidden = [name for name in names if any(f"/{part}/" in f"/{name}" for part in ("target", "node_modules", "dist", "deliverables"))]
    if forbidden:
        raise RuntimeError(f"压缩包包含禁止目录：{forbidden[:3]}")
    if ARCHIVE.stat().st_size >= MAX_BYTES:
        raise RuntimeError(f"压缩包大小 {ARCHIVE.stat().st_size} 字节，超过 2,000,000 字节限制")


def build_delivery_note(files: list[Path], zip_entries: list[str]) -> None:
    copies = []
    shutil.copy2(REPORT, DELIVERABLES / "大学成绩管理系统_设计报告.docx")
    shutil.copy2(AI_LOG, DELIVERABLES / "AI对话记录.md")
    shutil.copy2(VERIFICATION, DELIVERABLES / "验证记录.md")
    copies = [
        (ARCHIVE, "项目源代码、SQL、部署配置、报告与 AI 记录（不含构建产物/依赖）"),
        (DELIVERABLES / "大学成绩管理系统_设计报告.docx", "课程设计报告 Word 文档（朴素版，PDF 预览 22 页）"),
        (DELIVERABLES / "AI对话记录.md", "AI 使用说明与对话整理（Markdown）"),
        (DELIVERABLES / "验证记录.md", "验证结果、未执行项与手工验收清单"),
    ]
    if PDF_PREVIEW.is_file():
        copies.append((PDF_PREVIEW, "设计报告 PDF 预览（便于直接查看）"))

    top_counts = Counter(name.split("/")[1] for name in zip_entries)
    lines = [
        "# 大学成绩管理系统 · 交付说明",
        "",
        f"生成时间：{datetime.now().strftime('%Y-%m-%d %H:%M:%S')}（Asia/Shanghai）",
        "",
        "## 一、交付文件清单",
        "",
        "| 文件 | 大小（字节） | SHA-256 | 说明 |",
        "| --- | ---: | --- | --- |",
    ]
    for path, description in copies:
        if path.is_file():
            lines.append(f"| `{path.name}` | {path.stat().st_size} | `{sha256(path)}` | {description} |")
    lines += [
        "",
        "## 二、源码压缩包校验",
        "",
        f"- 文件：`{ARCHIVE.name}`",
        f"- 大小：**{ARCHIVE.stat().st_size} 字节**（约 {ARCHIVE.stat().st_size / 1024:.1f} KB），低于 2,000,000 字节限制",
        f"- 条目数：{len(zip_entries)} 个文件；根目录为 `university-grade-system/`",
        f"- SHA-256：`{sha256(ARCHIVE)}`",
        f"- 内容按顶层目录统计：{dict(sorted(top_counts.items()))}",
        f"- 已排除：`backend/target`、`frontend/node_modules`、`frontend/dist`、`.git`、`deliverables`、`docs/images`（旧版插图目录已删除）、本地 `.env`、临时检查输出与 `__pycache__`",
        "- 已通过 `ZipFile.testzip()` CRC 校验，且逐项确认未包含构建产物、依赖目录与交付目录自身。",
        "",
        "## 三、演示账号",
        "",
        "| 角色 | 用户名 | 密码 | 说明 |",
        "| --- | --- | --- | --- |",
        "| 教务管理员 | `admin` | `Admin@123` | 另有 `dean` / `Admin@123` |",
        "| 任课教师 | `t1002` | `Teacher@123` | 林晓梅老师；当前学期 5 个教学班，含待审核、待录入与退回修改，另有 1 条待处理复查涉及本人课程 |",
        "| 学生 | `2024010101` | `Student@123` | 刘子涵；4 门已发布成绩与 1 条已驳回的复查历史 |",
        "",
        "## 四、验证状态（如实说明）",
        "",
        "已执行且通过：",
        "- `tools/validate_seed.py`：种子数据跨表一致性校验（教学班唯一性、名单、权重、逐条成绩公式、状态一致、复查归属、账号密码散列、当前学期唯一）。",
        "- `tools/verify_static.py`：Java 词法级括号/包路径检查、Vue 脚本 Node 语法检查、模板标签与 CSS 花括号检查、前后端 API 路由契约匹配、SQL 表与行数检查、JSON 与部署配置检查。",
        "- 设计报告已用 LibreOffice 渲染检查并生成 PDF 预览；朴素版报告包含封面、中文摘要、目录、7 章正文、参考文献与 1 个附录（22 页，黑白版式、无插图、无英文摘要），测试章节压缩为 6.1 与 6.2 两节。",
        "- GitHub：已创建公开仓库并推送 `main` 分支：https://github.com/green118/university-grade-system 。",
        "",
        "**未执行（截至交付时，JDK、Maven、Node.js、Docker Desktop 已下载并配置；但当前命令行访问 Maven 仓库被拒绝，WSL 2 功能需重启 Windows 后生效）：**",
        "- `mvn test` 与 `mvn clean package`；",
        "- `npm install`、`npm run build` 与浏览器端到端验证；",
        "- `docker compose up -d --build`、Docker 运行演示截图/录屏；",
        "",
        "## 五、提交前请完成",
        "",
        "1. 打开 `大学成绩管理系统_设计报告.docx`，填写封面中的姓名、学号、班级、指导教师。",
        "2. 在具备网络与工具链的机器上执行：",
        "   - `cd backend && mvn test && mvn clean package`",
        "   - `cd frontend && npm install && npm run build`",
        "   - `docker compose up -d --build` 后访问 `http://localhost:8080`，按 README 的推荐演示路径走通三角色流程并截图/录屏。",
        "3. 后续修改可推送到已创建的 GitHub 仓库（见 README 第八节）；不要提交 `.env` 或真实密钥。",
        "4. 核对所有验证结果；若首次构建出现版本 API 差异，按实际编译输出修正并更新报告与验证记录。",
        "",
        "详细运行方式见压缩包内 `README.md`，验证边界见 `docs/VERIFICATION.md` 与 `deliverables/验证记录.md`。",
        "",
    ]
    DELIVERY_NOTE.write_text("\n".join(lines), encoding="utf-8", newline="\n")


def main() -> None:
    for required in (REPORT, AI_LOG, VERIFICATION):
        if not required.is_file():
            raise FileNotFoundError(required)
    files = included_files()
    build_archive(files)
    with zipfile.ZipFile(ARCHIVE, "r") as archive:
        entries = archive.namelist()
    build_delivery_note(files, entries)
    print(f"archive: {ARCHIVE}")
    print(f"files: {len(files)}, size: {ARCHIVE.stat().st_size} bytes ({ARCHIVE.stat().st_size / 1024:.1f} KB)")
    print(f"sha256: {sha256(ARCHIVE)}")


if __name__ == "__main__":
    main()
