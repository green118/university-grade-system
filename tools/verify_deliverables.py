#!/usr/bin/env python3
"""核验最终交付物：压缩包约束、Word/PDF 可读性、哈希与本地文档链接。"""
from __future__ import annotations

import hashlib
import re
import sys
import zipfile
from pathlib import Path

from docx import Document
from pypdf import PdfReader

ROOT = Path(__file__).resolve().parents[1]
DELIVERABLES = ROOT / "deliverables"
ZIP_PATH = DELIVERABLES / "大学成绩管理系统_项目源码.zip"
DOCX = ROOT / "docs/大学成绩管理系统设计报告.docx"
PDF = DELIVERABLES / "大学成绩管理系统_设计报告预览.pdf"
AI_LOG = ROOT / "docs/AI对话记录.md"
NOTE = DELIVERABLES / "大学成绩管理系统_交付说明.md"

errors: list[str] = []


def check(condition: bool, message: str) -> None:
    if not condition:
        errors.append(message)


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def main() -> int:
    check(ZIP_PATH.is_file(), "缺少项目源码压缩包")
    check(DOCX.is_file(), "缺少 Word 设计报告")
    check(PDF.is_file(), "缺少 PDF 预览")
    check(AI_LOG.is_file(), "缺少 AI 对话记录")
    if errors:
        print("\n".join("[FAIL] " + item for item in errors))
        return 1

    size = ZIP_PATH.stat().st_size
    check(size < 2_000_000, f"压缩包 {size} 字节，超过 2,000,000 字节限制")
    with zipfile.ZipFile(ZIP_PATH, "r") as archive:
        check(archive.testzip() is None, "压缩包 CRC 校验失败")
        names = archive.namelist()
        required = {
            "university-grade-system/README.md",
            "university-grade-system/docker-compose.yml",
            "university-grade-system/.env.example",
            "university-grade-system/.github/workflows/ci.yml",
            "university-grade-system/backend/pom.xml",
            "university-grade-system/backend/Dockerfile",
            "university-grade-system/backend/src/main/resources/db/migration/V1__schema.sql",
            "university-grade-system/backend/src/main/resources/db/migration/V2__seed_data.sql",
            "university-grade-system/frontend/package.json",
            "university-grade-system/frontend/Dockerfile",
            "university-grade-system/frontend/nginx.conf",
            "university-grade-system/sql/01_schema.sql",
            "university-grade-system/sql/02_seed_data.sql",
            "university-grade-system/docs/大学成绩管理系统设计报告.docx",
            "university-grade-system/docs/AI对话记录.md",
            "university-grade-system/docs/VERIFICATION.md",
        }
        for item in sorted(required):
            check(item in names, f"压缩包缺少必需文件：{item}")
        forbidden_fragments = ("/target/", "/node_modules/", "/dist/", "/deliverables/", "/docs/images/", "/.git/")
        for name in names:
            check(not any(fragment in "/" + name for fragment in forbidden_fragments), f"压缩包包含禁止内容：{name}")
            check(not name.endswith(".env") and "/.env.local" not in name, f"压缩包疑似包含本地密钥文件：{name}")
            check(not name.endswith(("verify-output.txt", "validate-seed-output.txt", ".pyc")), f"压缩包包含临时文件：{name}")
        check("university-grade-system/backend/src/main/java/com/campus/grade/GradeManagementApplication.java" in names, "压缩包缺少后端启动类")
        check("university-grade-system/frontend/src/views/LoginView.vue" in names, "压缩包缺少前端入口页面")

    # Word 可读性与朴素版式约束
    document = Document(str(DOCX))
    paragraph_count = len(document.paragraphs)
    table_count = len(document.tables)
    image_count = len(document.inline_shapes)
    check(paragraph_count > 150, f"Word 段落数异常：{paragraph_count}")
    check(table_count >= 8, f"Word 表格数异常：{table_count}")
    check(image_count == 0, f"朴素版 Word 不应包含插图，实际内嵌图片 {image_count} 张")
    text = "\n".join(p.text for p in document.paragraphs)
    for token in ("大学成绩管理系统", "摘  要", "目  录", "1 绪论", "6 测试与验证", "参考文献", "附录  演示账号与运行方式"):
        check(token in text, f"Word 中未找到章节标识：{token}")
    check("TOC_PLACEHOLDER" not in text, "Word 目录占位符未清理")
    check("ABSTRACT" not in text and "Abstract" not in text, "朴素版 Word 应仅保留中文摘要")
    check("Keywords" not in text and "Key words" not in text, "朴素版 Word 不应包含英文关键词")
    check("附录 B" not in text and "附录B" not in text, "朴素版 Word 应只保留一个附录")
    with zipfile.ZipFile(DOCX, "r") as docx_zip:
        media = [n for n in docx_zip.namelist() if n.startswith("word/media/")]
        check(not media, f"Word 内嵌媒体应为空，实际 {len(media)} 个")

    pdf_reader = PdfReader(str(PDF))
    check(len(pdf_reader.pages) == 22, f"PDF 预览页数应为 22，实际 {len(pdf_reader.pages)}")
    for number, page in enumerate(pdf_reader.pages, start=1):
        page_text = (page.extract_text() or "").strip()
        body_only = re.sub(r"大学成绩管理系统设计报告\s*课程设计报告", "", page_text)
        body_only = re.sub(r"第\s*\d+\s*页\s*共\s*\d+\s*页", "", body_only)
        check(len(body_only.strip()) > 20, f"PDF 第 {number} 页疑似空白页")

    # 交付副本一致性与交付说明中的哈希
    pairs = [
        (DOCX, DELIVERABLES / "大学成绩管理系统_设计报告.docx"),
        (AI_LOG, DELIVERABLES / "AI对话记录.md"),
        (ROOT / "docs/VERIFICATION.md", DELIVERABLES / "验证记录.md"),
    ]
    for original, copy in pairs:
        check(copy.is_file(), f"缺少交付副本：{copy.name}")
        if copy.is_file():
            check(sha256(original) == sha256(copy), f"交付副本与源文档不一致：{copy.name}")
    check(NOTE.is_file(), "缺少交付说明")
    if NOTE.is_file():
        note = NOTE.read_text(encoding="utf-8")
        check(str(size) in note, "交付说明中的压缩包大小与实际不一致")
        check(sha256(ZIP_PATH) in note, "交付说明中的压缩包 SHA-256 与实际不一致")
        check("未执行" in note, "交付说明缺少未执行验证项说明")

    # 本地文档链接（README 与 docs 中指向项目文件的 Markdown 链接）
    checked_links = 0
    for md in [ROOT / "README.md", *sorted((ROOT / "docs").glob("*.md")), DELIVERABLES / "AI对话记录.md"]:
        if not md.is_file():
            continue
        body = md.read_text(encoding="utf-8")
        for match in re.finditer(r"\[[^\]]+\]\(([^)]+)\)", body):
            target = match.group(1).split("#")[0].strip()
            if not target or "://" in target or target.startswith("mailto:"):
                continue
            if target.startswith("`"):
                continue
            resolved = (md.parent / target).resolve()
            checked_links += 1
            check(resolved.exists(), f"{md.relative_to(ROOT)} 中的本地链接不存在：{target}")

    print("=" * 68)
    print(f"压缩包：{ZIP_PATH.name}，{len(names)} 个文件，{size} 字节（{size / 1024:.1f} KB），SHA-256 {sha256(ZIP_PATH)}")
    print(f"压缩包 CRC 校验通过，全部必需文件齐备，未包含 target/node_modules/dist/docs/images/.env/deliverables。")
    print(f"Word：{paragraph_count} 个段落、{table_count} 张表格、{image_count} 张内嵌图片；无英文摘要，目录占位符已清理。")
    print(f"PDF 预览：{len(pdf_reader.pages)} 页。")
    print(f"交付副本：Word、AI 对话记录、验证记录与源文档哈希一致；交付说明哈希核对通过。")
    print(f"本地 Markdown 链接检查：{checked_links} 个相对链接存在。")
    if errors:
        print("-" * 68)
        for err in errors:
            print("[FAIL]", err)
        return 1
    print("全部交付物校验通过。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
