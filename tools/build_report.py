#!/usr/bin/env python3
"""生成朴素版《大学成绩管理系统设计报告》Word 文档（仅使用 python-docx）。

版式说明：黑白为主、无彩色装饰、无英文摘要、无插图的普通课程设计报告；
保留必要的文字、表格、中文摘要、目录、参考文献和附录。

运行：python tools/build_report.py
输出：docs/大学成绩管理系统设计报告.docx
"""
from __future__ import annotations

import json
from pathlib import Path

from docx import Document
from docx.enum.table import WD_ALIGN_VERTICAL, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_TAB_ALIGNMENT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs"
OUTPUT = DOCS / "大学成绩管理系统设计报告.docx"

BLACK = RGBColor(0, 0, 0)
GRAY = RGBColor(0x59, 0x59, 0x59)
HEADINGS: list[tuple[int, str]] = []


def set_font(run, size: float | None = None, bold: bool = False, color: RGBColor = BLACK,
             east: str = "宋体", latin: str = "Times New Roman", italic: bool = False) -> None:
    run.font.name = latin
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.rFonts
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.insert(0, rfonts)
    rfonts.set(qn("w:ascii"), latin)
    rfonts.set(qn("w:hAnsi"), latin)
    rfonts.set(qn("w:eastAsia"), east)
    if size is not None:
        run.font.size = Pt(size)
    run.font.bold = bold
    run.font.italic = italic
    run.font.color.rgb = color


def shade(cell, fill: str) -> None:
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), fill)
    tc_pr.append(shd)


def set_cell_margins(table, top: int = 55, bottom: int = 55, left: int = 85, right: int = 85) -> None:
    tbl_pr = table._tbl.tblPr
    margins = OxmlElement("w:tblCellMar")
    for edge, value in (("top", top), ("left", left), ("bottom", bottom), ("right", right)):
        element = OxmlElement(f"w:{edge}")
        element.set(qn("w:w"), str(value))
        element.set(qn("w:type"), "dxa")
        margins.append(element)
    tbl_pr.append(margins)


def set_table_borders(table, color: str = "595959", size: int = 4) -> None:
    tbl_pr = table._tbl.tblPr
    borders = OxmlElement("w:tblBorders")
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        element = OxmlElement(f"w:{edge}")
        element.set(qn("w:val"), "single")
        element.set(qn("w:sz"), str(size))
        element.set(qn("w:space"), "0")
        element.set(qn("w:color"), color)
        borders.append(element)
    tbl_pr.append(borders)


def add_field(paragraph, instruction: str) -> None:
    run = paragraph.add_run()
    begin = OxmlElement("w:fldChar")
    begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = f" {instruction} "
    separate = OxmlElement("w:fldChar")
    separate.set(qn("w:fldCharType"), "separate")
    text = OxmlElement("w:t")
    text.text = "1"
    end = OxmlElement("w:fldChar")
    end.set(qn("w:fldCharType"), "end")
    for element in (begin, instr, separate, text, end):
        run._r.append(element)
    set_font(run, size=9, color=GRAY)


def setup_document() -> Document:
    doc = Document()
    section = doc.sections[0]
    section.page_width = Cm(21.0)
    section.page_height = Cm(29.7)
    section.top_margin = Cm(2.54)
    section.bottom_margin = Cm(2.54)
    section.left_margin = Cm(2.8)
    section.right_margin = Cm(2.6)
    section.header_distance = Cm(1.4)
    section.footer_distance = Cm(1.4)
    section.different_first_page_header_footer = True

    normal = doc.styles["Normal"]
    normal.font.name = "Times New Roman"
    normal.font.size = Pt(12)
    normal.element.get_or_add_rPr().rFonts.set(qn("w:eastAsia"), "宋体")
    normal.paragraph_format.line_spacing = 1.5
    normal.paragraph_format.space_after = Pt(0)

    def heading_style(name: str, size: float, before: float, after: float):
        style = doc.styles[name]
        style.font.name = "Times New Roman"
        style.font.size = Pt(size)
        style.font.bold = True
        style.font.color.rgb = BLACK
        rpr = style.element.get_or_add_rPr()
        rfonts = rpr.rFonts
        if rfonts is None:
            rfonts = OxmlElement("w:rFonts")
            rpr.insert(0, rfonts)
        rfonts.set(qn("w:ascii"), "Times New Roman")
        rfonts.set(qn("w:hAnsi"), "Times New Roman")
        rfonts.set(qn("w:eastAsia"), "黑体")
        pf = style.paragraph_format
        pf.space_before = Pt(before)
        pf.space_after = Pt(after)
        pf.keep_with_next = True
        pf.line_spacing = 1.4
        pf.alignment = WD_ALIGN_PARAGRAPH.LEFT

    heading_style("Heading 1", 16, 12, 8)
    heading_style("Heading 2", 14, 9, 4)
    heading_style("Heading 3", 12, 6, 3)

    from docx.enum.style import WD_STYLE_TYPE

    body = doc.styles.add_style("BodyCN", WD_STYLE_TYPE.PARAGRAPH)
    body.base_style = doc.styles["Normal"]
    body.font.name = "Times New Roman"
    body.font.size = Pt(12)
    body.font.color.rgb = BLACK
    body.element.get_or_add_rPr().rFonts.set(qn("w:eastAsia"), "宋体")
    pf = body.paragraph_format
    pf.first_line_indent = Cm(0.85)
    pf.line_spacing = 1.5
    pf.space_after = Pt(0)
    pf.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY

    bullet_style = doc.styles.add_style("BulletCN", WD_STYLE_TYPE.PARAGRAPH)
    bullet_style.base_style = doc.styles["Normal"]
    bullet_style.font.name = "Times New Roman"
    bullet_style.font.size = Pt(11.5)
    bullet_style.element.get_or_add_rPr().rFonts.set(qn("w:eastAsia"), "宋体")
    pf = bullet_style.paragraph_format
    pf.left_indent = Cm(1.0)
    pf.first_line_indent = Cm(-0.5)
    pf.line_spacing = 1.4
    pf.space_after = Pt(1)

    ref_style = doc.styles.add_style("RefItem", WD_STYLE_TYPE.PARAGRAPH)
    ref_style.base_style = doc.styles["Normal"]
    ref_style.font.name = "Times New Roman"
    ref_style.font.size = Pt(10.5)
    ref_style.element.get_or_add_rPr().rFonts.set(qn("w:eastAsia"), "宋体")
    pf = ref_style.paragraph_format
    pf.left_indent = Cm(0.8)
    pf.first_line_indent = Cm(-0.8)
    pf.line_spacing = 1.35
    pf.space_after = Pt(2)

    header = section.header.paragraphs[0]
    header.paragraph_format.tab_stops.add_tab_stop(Cm(15.6), WD_TAB_ALIGNMENT.RIGHT)
    header.paragraph_format.tab_stops.add_tab_stop(Cm(8.0), WD_TAB_ALIGNMENT.CENTER)
    run = header.add_run("大学成绩管理系统设计报告\t\t课程设计报告")
    set_font(run, size=9, color=GRAY)
    p_pr = header._p.get_or_add_pPr()
    p_bdr = OxmlElement("w:pBdr")
    bottom = OxmlElement("w:bottom")
    bottom.set(qn("w:val"), "single")
    bottom.set(qn("w:sz"), "4")
    bottom.set(qn("w:space"), "4")
    bottom.set(qn("w:color"), "808080")
    p_bdr.append(bottom)
    p_pr.append(p_bdr)

    footer = section.footer.paragraphs[0]
    footer.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = footer.add_run("第 ")
    set_font(run, size=9, color=GRAY)
    add_field(footer, "PAGE")
    run = footer.add_run(" 页  共 ")
    set_font(run, size=9, color=GRAY)
    add_field(footer, "NUMPAGES")
    run = footer.add_run(" 页")
    set_font(run, size=9, color=GRAY)

    settings = doc.settings.element
    update_fields = OxmlElement("w:updateFields")
    update_fields.set(qn("w:val"), "true")
    settings.append(update_fields)
    return doc


def h1(doc: Document, text: str, page_break: bool = False) -> None:
    HEADINGS.append((1, text))
    paragraph = doc.add_paragraph(text, style="Heading 1")
    # 用“段前分页”代替独立的分页符段落，避免目录恰好排满时多出一张空白页。
    paragraph.paragraph_format.page_break_before = page_break


def h2(doc: Document, text: str) -> None:
    HEADINGS.append((2, text))
    doc.add_paragraph(text, style="Heading 2")


def h3(doc: Document, text: str) -> None:
    doc.add_paragraph(text, style="Heading 3")


def para(doc: Document, text: str) -> None:
    paragraph = doc.add_paragraph(style="BodyCN")
    run = paragraph.add_run(text)
    set_font(run, size=12)


def bullet(doc: Document, text: str) -> None:
    paragraph = doc.add_paragraph(style="BulletCN")
    run = paragraph.add_run("• " + text)
    set_font(run, size=11.5)


def numbered(doc: Document, items: list[str]) -> None:
    for index, text in enumerate(items, start=1):
        paragraph = doc.add_paragraph(style="BulletCN")
        run = paragraph.add_run(f"{index}. {text}")
        set_font(run, size=11.5)


def table_caption(doc: Document, text: str) -> None:
    paragraph = doc.add_paragraph()
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    paragraph.paragraph_format.space_before = Pt(6)
    paragraph.paragraph_format.space_after = Pt(3)
    paragraph.paragraph_format.keep_with_next = True
    run = paragraph.add_run(text)
    set_font(run, size=10.5)


def add_table(doc: Document, headers: list[str], rows: list[list[str]], widths: list[float],
              size: float = 10, center_cols: tuple[int, ...] = ()) -> None:
    table = doc.add_table(rows=1 + len(rows), cols=len(headers))
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = False
    set_table_borders(table)
    set_cell_margins(table)
    for row in table.rows:
        for idx, cell in enumerate(row.cells):
            cell.width = Cm(widths[idx])
            cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
    for column, width in zip(table.columns, widths):
        column.width = Cm(width)
    header_row = table.rows[0]
    tr_pr = header_row._tr.get_or_add_trPr()
    tbl_header = OxmlElement("w:tblHeader")
    tbl_header.set(qn("w:val"), "true")
    tr_pr.append(tbl_header)
    for idx, text in enumerate(headers):
        cell = header_row.cells[idx]
        shade(cell, "D9D9D9")
        paragraph = cell.paragraphs[0]
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        paragraph.paragraph_format.space_after = Pt(0)
        paragraph.paragraph_format.line_spacing = 1.15
        run = paragraph.add_run(text)
        set_font(run, size=size, bold=True, east="黑体")
    for r_idx, row in enumerate(rows):
        for c_idx, text in enumerate(row):
            cell = table.rows[r_idx + 1].cells[c_idx]
            paragraph = cell.paragraphs[0]
            paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER if c_idx in center_cols else WD_ALIGN_PARAGRAPH.LEFT
            paragraph.paragraph_format.space_after = Pt(0)
            paragraph.paragraph_format.line_spacing = 1.2
            lines = str(text).split("\n")
            for line_idx, line in enumerate(lines):
                if line_idx > 0:
                    paragraph.add_run().add_break()
                run = paragraph.add_run(line)
                set_font(run, size=size)
    spacer = doc.add_paragraph()
    spacer.paragraph_format.space_after = Pt(2)


def plain_line(doc: Document, text: str, size: float = 10.5, indent: float = 0.0, bold: bool = False) -> None:
    paragraph = doc.add_paragraph()
    paragraph.paragraph_format.left_indent = Cm(indent)
    paragraph.paragraph_format.line_spacing = 1.25
    paragraph.paragraph_format.space_after = Pt(0)
    run = paragraph.add_run(text)
    set_font(run, size=size, bold=bold, east="宋体", latin="Consolas" if text.startswith(("cd ", "mvn", "npm", "docker", "cp ", "git", "java", "python")) else "Times New Roman")


def centered_title(doc: Document, text: str, size: float = 16, before: float = 0, after: float = 12) -> None:
    paragraph = doc.add_paragraph()
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    paragraph.paragraph_format.space_before = Pt(before)
    paragraph.paragraph_format.space_after = Pt(after)
    run = paragraph.add_run(text)
    set_font(run, size=size, bold=True, east="黑体")


def build_cover(doc: Document) -> None:
    for _ in range(4):
        doc.add_paragraph()
    centered_title(doc, "大学成绩管理系统", 28, 0, 14)
    centered_title(doc, "课程设计报告", 22, 0, 80)
    info = [
        ("题    目", "大学成绩管理系统"),
        ("学生姓名", "________________"),
        ("学    号", "________________"),
        ("班    级", "________________"),
        ("指导教师", "________________"),
        ("提交日期", "2026 年 12 月"),
    ]
    for label, value in info:
        paragraph = doc.add_paragraph()
        paragraph.paragraph_format.left_indent = Cm(4.0)
        paragraph.paragraph_format.line_spacing = 2.0
        run = paragraph.add_run(label + "：")
        set_font(run, size=14, bold=True, east="宋体")
        run = paragraph.add_run(value)
        set_font(run, size=14)
    doc.add_page_break()


def build_abstract(doc: Document) -> None:
    centered_title(doc, "摘  要", 16, 0, 14)
    for text in [
        "成绩管理是高校教学管理中的基础工作，涉及教务管理员、任课教师和学生三类用户。针对成绩录入口径不统一、审核过程缺少记录、成绩复查流程不清晰等问题，本项目设计并实现了一个基于 Spring Boot 4 与 Vue 3 的大学成绩管理系统。",
        "系统后端使用 Spring Boot 4.2.1 与 Java 21，提供基于角色的登录认证、基础数据管理、教学班管理、成绩录入与审核、成绩复查和统计接口；数据持久化使用 MySQL 8.4，并通过 Flyway 管理建表脚本与测试数据。前端使用 Vue 3 与 Vite 构建，提供管理员、教师和学生三套操作界面，支持响应式布局。",
        "系统按照平时、期中、期末三项权重计算总评，采用 5.0 制绩点；成绩经教师提交、教务审核后发布，学生可以对已发布成绩申请复查，教务受理后仅退回对应成绩更正。测试数据覆盖 4 个学院、6 个专业、12 个班级、72 名学生、13 名教师、27 门课程和 72 个教学班，共 432 条成绩记录。",
        "本文主要介绍系统的需求分析、总体设计、数据库设计、功能实现与测试情况。由于开发环境网络和运行条件限制，部分编译、构建与 Docker 运行验证尚未完成，文中已作说明。",
    ]:
        para(doc, text)

    keywords = doc.add_paragraph()
    keywords.paragraph_format.space_before = Pt(8)
    keywords.paragraph_format.line_spacing = 1.5
    run = keywords.add_run("关键词：")
    set_font(run, size=12, bold=True)
    run = keywords.add_run("成绩管理；Spring Boot 4；Vue 3；成绩审核；成绩复查")
    set_font(run, size=12)
    doc.add_page_break()


def build_toc_shell(doc: Document):
    centered_title(doc, "目  录", 16, 0, 12)
    placeholder = doc.add_paragraph("TOC_PLACEHOLDER")
    return placeholder


def fill_toc(doc: Document, headings: list[tuple[int, str]], placeholder) -> None:
    for level, text in headings:
        paragraph = doc.add_paragraph()
        pf = paragraph.paragraph_format
        pf.left_indent = Cm(0.0 if level == 1 else 0.75)
        pf.space_before = Pt(3 if level == 1 else 0)
        pf.space_after = Pt(0)
        pf.line_spacing = 1.15
        run = paragraph.add_run(text)
        set_font(run, size=11.5 if level == 1 else 10.5, bold=(level == 1), east="宋体")
        placeholder._p.addprevious(paragraph._p)
    placeholder._p.getparent().remove(placeholder._p)


def chapter_1(doc: Document) -> None:
    h1(doc, "1 绪论", page_break=True)
    h2(doc, "1.1 项目背景")
    para(doc, "高校成绩管理通常由教务处、院系教学秘书和任课教师共同完成，涉及学期、课程、教学班、行政班、学生和教师等多类数据。成绩数据既要经过教师录入和教务审核，又要允许学生查询，并在学生提出疑问时提供复查渠道。如果完全依靠表格和人工汇总，容易出现计算规则不一致、审核过程没有记录、已发布成绩被随意修改等问题。")
    para(doc, "因此，开发一个面向高校教学场景的成绩管理系统，把成绩录入、提交审核、发布、复查和统计等环节放到同一个系统中，有助于统一成绩计算规则、明确各角色权限并保留操作记录。")

    h2(doc, "1.2 项目目标")
    numbered(doc, [
        "建立学院、专业、班级、学生、教师、课程、学期和教学班等基础数据的管理功能。",
        "按照平时、期中、期末权重自动计算总评、绩点和等级，支持正常、缺考、缓考和违纪等考务状态。",
        "实现教师录入并提交、教务审核发布或退回的成绩流转流程，并对已发布成绩的修改进行限制。",
        "提供成绩复查功能，教务受理后只退回被申请的一条成绩，由教师更正后重新提交审核。",
        "为学生提供成绩查询、学业概览和成绩单，为教务提供成绩分布、专业和课程统计。",
        "提供测试数据、Docker 部署配置和课程设计文档，方便系统演示和后续维护。",
    ])

    h2(doc, "1.3 报告结构")
    para(doc, "本报告共分七章。第 1 章介绍项目背景与目标；第 2 章说明系统需求与业务规则；第 3 章介绍技术选型、系统结构和部署方式；第 4 章说明数据库表、约束与测试数据；第 5 章介绍主要功能的实现；第 6 章说明已完成的测试与检查以及尚未完成的验证；第 7 章总结项目并说明不足。")
    para(doc, "在开发过程中，本项目使用了 DeepSeek 编码助手（DeepSeek Harness，模型标识 deepseek-flash）辅助完成需求梳理、代码编写、测试数据生成、文档整理和校验脚本编写。具体使用情况与对话记录见随附的《AI对话记录.md》，报告中对 AI 辅助情况作如实说明。")


def chapter_2(doc: Document) -> None:
    h1(doc, "2 需求分析", page_break=True)
    h2(doc, "2.1 用户角色")
    para(doc, "系统面向三类用户，分别使用不同的功能菜单和操作权限。各角色主要职责如表 2-1 所示。")
    table_caption(doc, "表 2-1  用户角色与主要职责")
    add_table(doc, ["角色", "主要职责", "权限范围"], [
        ["教务管理员", "维护基础数据、编排教学班、审核成绩、处理复查、管理账号、查看统计", "可管理全局业务；不能停用或降级当前登录账号"],
        ["任课教师", "查看本人教学班、录入并保存成绩、提交审核、查看退回原因并更正", "只能访问本人教学班；审核期间不能修改成绩"],
        ["学生", "查看本人成绩与成绩单、对已发布成绩申请复查、查看复查结果", "只能查看本人数据；同一成绩有待处理复查时不能重复申请"],
    ], widths=[2.6, 7.2, 6.3], size=10, center_cols=(0,))

    h2(doc, "2.2 功能需求")
    h3(doc, "2.2.1 教务管理员端")
    bullet(doc, "教务工作台：查看学生、教师、课程、教学班数量，当前学期成绩分布、待审核教学班和待处理复查。")
    bullet(doc, "基础数据管理：对学期、学院、专业、班级、学生、教师、课程和账号进行查询、分页、新建、编辑和删除。")
    bullet(doc, "教学班管理：按学期、课程、教师、班级、教室、上课安排和成绩权重创建教学班，系统自动为班级在籍学生建立成绩记录。")
    bullet(doc, "成绩审核：查看待审核教学班的成绩和流转记录，发布成绩或填写原因退回教师。")
    bullet(doc, "成绩复查：查看学生复查申请，选择受理并退回更正或驳回并维持原成绩，填写处理意见。")
    bullet(doc, "学业分析：按学期查看平均分、及格率、优秀率、分数段分布、专业表现和课程统计。")

    h3(doc, "2.2.2 任课教师端")
    bullet(doc, "查看当前学期教学班及待录入、待审核、已发布数量。")
    bullet(doc, "按学生录入或修改平时、期中、期末成绩，选择考务状态，保存单条或全部修改。")
    bullet(doc, "查看系统自动计算的总评、绩点、等级及当前班级的成绩分布。")
    bullet(doc, "提交成绩进入教务审核；审核退回或复查退回后按意见修改并重新提交。")

    h3(doc, "2.2.3 学生端")
    bullet(doc, "查看加权绩点、平均分、已获学分、已发布课程和最近成绩。")
    bullet(doc, "按学期查询已发布课程的成绩构成、总评、绩点和等级，并打印成绩单。")
    bullet(doc, "在成绩详情中填写复查理由并提交申请，在复查申请页查看处理进度与教务意见。")

    h2(doc, "2.3 核心业务流程")
    para(doc, "系统的主要流程为：教务管理员创建教学班并生成成绩草稿；任课教师录入、核对并提交成绩；教务管理员审核后发布或退回；发布后学生可以查询成绩并申请复查；教务受理复查后，对应成绩退回教师更正，教师重新提交后再次审核发布。")
    para(doc, "成绩保存、提交、发布、退回和复查处理均在事务中完成。对同一教学班的写操作先锁定教学班记录，避免多个操作同时修改造成状态不一致。审核期间成绩处于锁定状态，教师端不能修改。")

    h2(doc, "2.4 业务规则")
    para(doc, "教学班设置平时、期中、期末三项整数权重，三项之和必须为 100%。正常考务学生的三项成绩需在提交前录入完整；草稿阶段允许部分录入。总评按权重求和后四舍五入保留一位小数，绩点采用 5.0 制，具体对应关系见表 2-2。")
    table_caption(doc, "表 2-2  总评、绩点与等级对应关系")
    add_table(doc, ["总评区间", "等级", "绩点", "说明"], [
        ["90.0～100.0", "A", "4.0～5.0", "绩点 = 总评 ÷ 10 − 5"],
        ["80.0～89.9", "B", "3.0～3.9", "良好"],
        ["70.0～79.9", "C", "2.0～2.9", "中等"],
        ["60.0～69.9", "D", "1.0～1.9", "及格，获得课程学分"],
        ["低于 60.0", "F", "0.0", "不及格，绩点记 0"],
    ], widths=[3.8, 2.0, 3.2, 7.1], size=10, center_cols=(0, 1, 2))
    para(doc, "缺考、缓考和违纪等特殊情况的处理方式见表 2-3。缓考记录不计入平均分、及格率和绩点的分母；缺考和违纪按 0 分计入统计。")
    table_caption(doc, "表 2-3  考务状态处理方式")
    add_table(doc, ["考务状态", "是否录入分数", "总评 / 绩点 / 等级", "统计处理"], [
        ["正常", "三项齐全方可提交", "按权重计算", "计入各项统计"],
        ["缺考", "无需录入", "0.0 / 0.0 / F", "按不及格计入"],
        ["缓考", "无需录入，可提交", "均为空，待补考后录入", "不计入均分、及格率和绩点"],
        ["违纪", "无需录入", "0.0 / 0.0 / F", "按不及格计入"],
    ], widths=[2.6, 4.2, 4.7, 4.6], size=10, center_cols=(0,))

    h2(doc, "2.5 非功能需求")
    bullet(doc, "安全性：接口按角色限制访问，业务层校验资源归属；用户密码加密存储，避免在数据库中保存明文密码。")
    bullet(doc, "数据一致性：教学班、成绩、复查申请之间的状态变化使用事务和行锁控制，数据库层使用唯一键、外键和检查约束。")
    bullet(doc, "易用性：页面布局清晰，提供加载状态、错误提示、删除和提交确认；支持手机和电脑宽度。")
    bullet(doc, "可部署性：提供 Docker Compose 配置，使用 MySQL 数据卷保存数据，Nginx 同时提供前端页面和接口代理。")


def chapter_3(doc: Document) -> None:
    h1(doc, "3 系统设计", page_break=True)
    h2(doc, "3.1 技术选型")
    table_caption(doc, "表 3-1  主要技术选型")
    add_table(doc, ["层次", "技术", "说明"], [
        ["后端", "Spring Boot 4.2.1、Spring MVC、Java 21", "提供 REST 接口；使用 Boot 4 的 spring-boot-starter-webmvc"],
        ["认证与权限", "Spring Security 7、HMAC-SHA256 令牌、PBKDF2 密码散列", "无状态登录；按角色限制访问并校验数据归属"],
        ["数据访问", "Spring JDBC JdbcClient、HikariCP", "直接编写参数化 SQL，便于控制成绩状态更新和统计查询"],
        ["数据库", "MySQL 8.4、Flyway", "保存业务数据；启动时自动执行建表和测试数据脚本"],
        ["前端", "Vue 3.5、Vue Router 4、Vite 6", "单页应用；使用组合式 API、路由守卫和组件化页面"],
        ["部署", "Docker、Docker Compose、Nginx", "一键启动 MySQL、后端和前端三个服务"],
    ], widths=[2.4, 5.6, 8.1], size=10, center_cols=(0,))

    h2(doc, "3.2 系统总体结构")
    para(doc, "系统采用前后端分离结构。前端是 Vue 3 单页应用，构建后由 Nginx 提供静态文件；浏览器访问页面时，Nginx 同时把 /api 开头的请求转发给后端。后端是单体 Spring Boot 应用，负责认证、业务规则、数据读写和统计。MySQL 保存业务数据，Flyway 在后端启动时执行数据库脚本。")
    table_caption(doc, "表 3-2  部署服务划分")
    add_table(doc, ["服务", "作用", "说明"], [
        ["mysql", "数据库服务", "首次启动创建 grade_management 数据库和应用账号，数据保存在命名卷中"],
        ["backend", "Spring Boot 后端", "连接 MySQL，启动时执行 Flyway 迁移，提供 /api 接口，不直接暴露到宿主机"],
        ["frontend", "Nginx 与前端页面", "提供 Vue 构建产物，反向代理 /api 到后端，默认映射到宿主机的 8080 端口"],
    ], widths=[2.4, 3.6, 10.1], size=10, center_cols=(0,))

    h2(doc, "3.3 后端结构")
    para(doc, "后端代码位于 com.campus.grade 包下，按职责分为以下几层：")
    bullet(doc, "Controller 层：按角色和资源划分接口，包括登录、管理员基础数据、教学班与审核、教师成绩、学生成绩单与复查、公共学期等控制器。")
    bullet(doc, "Service 层：实现业务规则和事务控制，如成绩保存与提交、审核发布与退回、复查受理、成绩单计算、学业统计和账号管理。")
    bullet(doc, "Repository 层：使用 JdbcClient 执行参数化 SQL，并把查询结果映射为记录对象。")
    bullet(doc, "Security 包：实现令牌签发与解析、密码散列、请求过滤、角色访问控制和跨域白名单。")
    bullet(doc, "DTO 与异常处理：请求对象使用 Jakarta Bean Validation 校验，统一异常处理器返回包含状态码和中文提示的 JSON。")

    h2(doc, "3.4 前端结构")
    para(doc, "前端使用 Vue Router 管理页面，登录后根据用户角色进入不同布局和菜单。主要页面分为三组：管理员端包括工作台、教学班与成绩审核、成绩复查、学业质量分析以及学期、院系班级、学生、教师、课程和账号管理；教师端包括教学工作台、我的教学班和成绩录入；学生端包括学业概览、成绩查询、成绩单和复查申请。")
    para(doc, "公共组件包括页面布局、图标、弹窗、确认框、状态标签、成绩分布条、分页和提示消息。页面样式采用普通表格、表单和卡片布局，通过媒体查询适配较窄的屏幕；成绩单页面提供打印样式。前端接口请求统一使用 fetch 封装，在请求头中携带访问令牌，登录失效时清理本地登录状态。")

    h2(doc, "3.5 部署方式")
    para(doc, "根目录的 docker-compose.yml 定义了 mysql、backend 和 frontend 三个服务。MySQL 通过 mysqladmin 健康检查后，后端才开始启动。后端和前端镜像分别使用多阶段构建：后端用 Maven 构建 Jar 包后放入 JRE 镜像，前端用 Node 构建静态文件后放入 Nginx 镜像。环境变量示例见 .env.example，部署前应修改数据库口令和令牌密钥。")


def chapter_4(doc: Document) -> None:
    h1(doc, "4 数据库设计", page_break=True)
    h2(doc, "4.1 数据表设计")
    para(doc, "系统共设计 12 张数据表。学院、专业、班级和学生构成组织与人员数据；课程、学期和教学班构成教学数据；成绩记录保存学生每门课程的分数和状态；账号、复查申请和流转日志用于登录、复查处理和操作记录。各表作用如表 4-1 所示。")
    table_caption(doc, "表 4-1  数据表说明")
    add_table(doc, ["表名", "说明"], [
        ["college", "学院信息，包括学院编码和名称"],
        ["major", "专业信息，属于某个学院，记录学制和编码"],
        ["class_group", "行政班级，属于某个专业，记录年级、名称和辅导员"],
        ["student", "学生档案，包括学号、姓名、班级和学籍状态"],
        ["teacher", "教师档案，包括工号、姓名、职称和所属学院"],
        ["course", "课程库，包括课程代码、名称、类别、学分和学时"],
        ["academic_term", "学期信息，包括名称、起止日期和当前学期标记"],
        ["course_offering", "教学班，关联学期、课程、教师和班级，保存上课安排与成绩权重"],
        ["grade_record", "成绩记录，保存平时、期中、期末、总评、绩点、等级和状态"],
        ["sys_user", "登录账号，保存用户名、密码散列、角色和绑定的档案编号"],
        ["grade_appeal", "成绩复查申请，保存申请理由、状态、回复和处理人"],
        ["grade_audit_log", "成绩流转日志，记录创建、提交、发布、退回和复查处理等操作"],
    ], widths=[3.4, 12.7], size=10, center_cols=())

    h2(doc, "4.2 主要字段与约束")
    para(doc, "成绩表 grade_record 是系统中最核心的业务表，其主要字段如下：id 为主键；offering_id 和 student_id 分别关联教学班和学生；usual_score、midterm_score、final_score 保存三项成绩；total_score、grade_point 和 letter_grade 保存计算后的总评、绩点和等级；exam_status 表示正常、缺考、缓考或违纪；status 表示草稿、待审核或已发布；submitted_at、published_at 和 updated_at 保存相关时间。")
    para(doc, "为保证数据一致，数据库设置了以下约束：")
    bullet(doc, "学号、工号、课程代码、学期名称和用户名等字段唯一，教学班的学期、课程和班级组合唯一，同一教学班中同一学生只能有一条成绩记录。")
    bullet(doc, "账号的角色与档案编号组合唯一，避免同一教师或学生绑定多个账号。")
    bullet(doc, "成绩表的分数在 0 到 100 之间，三项权重之和必须为 100，考务状态和成绩状态只能取规定的枚举值。")
    bullet(doc, "基础数据被引用时不允许直接删除；删除教学班时，相关成绩、复查申请和日志会一并清理。")

    h2(doc, "4.3 演示数据")
    summary = json.loads((DOCS / "seed-summary.json").read_text(encoding="utf-8"))
    counts = summary["counts"]
    table_caption(doc, "表 4-2  测试数据规模")
    add_table(doc, ["数据项", "数量", "说明"], [
        ["学院 / 专业", f"{counts['colleges']} / {counts['majors']}", "覆盖计算机、经济管理和外语等学院"],
        ["班级 / 学生", f"{counts['classes']} / {counts['students']}", "每班 6 名学生，学号、联系方式等信息完整"],
        ["教师 / 课程", f"{counts['teachers']} / {counts['courses']}", "教师覆盖四个学院，课程包含必修和选修类别"],
        ["学期 / 教学班", f"{counts['terms']} / {counts['offerings']}", "包含两个历史学期和一个当前学期"],
        ["成绩记录", str(counts["gradeRecords"]), "每个教学班 6 条记录，共 432 条"],
        ["账号 / 复查 / 日志", f"{counts['userAccounts']} / {counts['appeals']} / {counts['auditLogs']}", "覆盖管理员、教师和学生账号"],
    ], widths=[3.7, 3.4, 9.0], size=10, center_cols=(0, 1))
    para(doc, "测试数据由 tools/generate_seed.py 使用固定随机种子生成，重复运行可得到相同的数据文件。数据覆盖了已发布、待审核、草稿和复查更正中等教学班状态，也包含部分成绩未录入、缺考和缓考等情况。sql 目录下的脚本与后端 Flyway 迁移目录中的脚本保持一致。")


def chapter_5(doc: Document) -> None:
    h1(doc, "5 功能实现", page_break=True)
    h2(doc, "5.1 登录与权限控制")
    para(doc, "用户登录时，后端根据用户名查询账号，使用 PBKDF2-HMAC-SHA256 校验密码。密码在数据库中保存为带随机盐的散列值，系统不保存明文密码。校验通过后，后端生成包含用户编号、角色、签发时间和过期时间的访问令牌，并使用密钥计算 HMAC-SHA256 签名。")
    para(doc, "后续请求在请求头中携带令牌。过滤器验证签名和有效期后，会重新查询账号，确认账号仍然启用且角色未改变。接口按管理员、教师和学生三类角色限制访问：管理员接口以 /api/admin 开头，教师接口以 /api/teacher 开头，学生接口以 /api/student 开头。教师只能操作自己的教学班，学生只能查看自己的成绩和提交本人成绩的复查申请，这些归属校验在业务层中完成。")

    h2(doc, "5.2 成绩计算")
    para(doc, "成绩计算逻辑集中在 GradeCalculator 类中。正常考务时，总评计算公式为：总评 = 平时成绩 × 平时权重 + 期中成绩 × 期中权重 + 期末成绩 × 期末权重，结果四舍五入保留一位小数。总评不低于 60 分时，绩点为总评除以 10 再减 5；低于 60 分时绩点为 0。等级按 90、80、70、60 分划分。")
    para(doc, "对于缺考和违纪，系统不需要录入分数，直接将总评和绩点记为 0、等级记为 F；缓考则保持成绩、总评、绩点和等级为空。草稿阶段允许只录入部分成绩，此时不生成总评。编辑成绩时，系统先检查分数是否在 0 到 100 之间，再调用计算逻辑更新成绩记录。保存成功后，前端使用返回的结果刷新总评、绩点和等级。")

    h2(doc, "5.3 教学班与成绩流转")
    para(doc, "新建教学班时，系统校验学期、课程、教师和班级是否存在，检查三项权重之和是否为 100，并避免同一学期同一班级重复开设同一门课程。教学班创建后，系统为该班级状态为在籍的学生批量建立空的成绩记录。")
    para(doc, "成绩状态分为草稿、待审核和已发布三种。教师保存成绩时只能修改草稿记录；提交时，系统检查所有草稿，若正常考务学生缺少任意一项成绩，则提示具体学生姓名和学号并拒绝提交。提交后成绩变为待审核，教师端只读。教务管理员可以发布成绩，也可以填写退回原因将待审核成绩退回草稿。发布和退回操作都会更新教学班审核时间，并写入流转日志。")
    para(doc, "成绩保存、提交、发布、退回和复查处理都会先锁定教学班记录，再读取最新状态进行判断。更新语句同时附带原状态条件，例如只更新草稿状态的记录，从而减少并发操作导致的状态错误。")

    h2(doc, "5.4 成绩复查")
    para(doc, "学生只能对本人的已发布成绩提交复查申请，理由长度为 5 到 500 字。同一成绩存在待处理的复查申请时不能重复提交。教务管理员处理申请时，先确认申请仍为待处理状态，再选择处理结果。")
    para(doc, "若教务驳回申请，成绩保持已发布，系统记录处理意见、处理人和处理时间。若教务受理申请，系统只把被申请的那条成绩退回草稿，其他已发布成绩不变，教学班进入“更正中”状态。教师只能修改退回的草稿成绩并重新提交，教务审核发布后学生可以看到更正后的成绩。复查记录中还会返回当前成绩状态，供学生端显示处理进度。")

    h2(doc, "5.5 成绩单与统计")
    para(doc, "学生成绩单只统计已发布成绩。加权绩点按“每门课程绩点乘以学分后求和，再除以计分课程总学分”计算，保留两位小数。总评不低于 60 分的课程学分计入已获学分；缓考没有绩点，不参与绩点和平均分计算。成绩单按学期分组显示课程明细和学期汇总。")
    para(doc, "教务统计以学期为单位，统计已发布成绩的平均分、及格率、优秀率和五个分数段的人数分布，并按教学班和专业分别汇总。缓考记录不计入有效成绩，缺考和违纪按 0 分计入。")

    h2(doc, "5.6 前端主要页面")
    para(doc, "前端登录页提供三个演示账号的快速填入按钮。管理员端以表格和弹窗为主，教学班审核弹窗中同时显示成绩明细、当前状态和流转记录。教师成绩录入页对每条成绩提供独立编辑和保存按钮，支持批量保存，并显示当前教学班的平均分、最高分、最低分、及格率和分数段分布。学生成绩详情页显示三项成绩的分数、权重和加权结果，并根据复查申请状态显示相应说明。")
    para(doc, "系统使用自写 CSS 完成布局和样式，主要颜色为深绿、米白和浅橙，界面提供加载状态、空状态、错误提示和二次确认。页面在窗口变窄时会把侧栏收起为抽屉，表格可以横向滚动，表单和卡片改为单列显示。成绩单页面提供打印按钮，打印时隐藏菜单和按钮。")


def chapter_6(doc: Document) -> None:
    h1(doc, "6 测试与验证", page_break=True)
    h2(doc, "6.1 已完成的测试与检查")
    para(doc, "后端编写了 12 个 JUnit 单元测试，其中 GradeCalculatorTest 包含 9 个用例，覆盖权重计算、四舍五入、及格边界、缺考、缓考、违纪、部分录入和非法输入；SecurityComponentsTest 包含 3 个用例，覆盖密码散列校验、令牌签发与篡改检测以及弱密钥检查。")
    para(doc, "除单元测试外，项目还使用 Python 脚本完成了静态检查和测试数据一致性检查。静态检查覆盖 Java 文件的括号与包路径、Vue 脚本语法、模板标签、CSS 花括号、前后端接口路径、SQL 表与行数以及部署配置；数据检查覆盖教学班与成绩的对应关系、权重、逐条成绩计算、状态一致性、复查归属和账号密码散列。主要结果见表 6-1。")
    table_caption(doc, "表 6-1  已完成的检查结果")
    add_table(doc, ["检查项目", "结果", "主要内容"], [
        ["代码静态检查", "通过", "47 个 Java 文件、7 个 JS 模块、28 个 Vue 单文件组件，前后端 69 处调用与 59 条接口匹配"],
        ["测试数据一致性检查", "通过", "72 个教学班、432 条成绩、4 条复查申请、87 个账号的跨表检查"],
        ["部署配置检查", "通过", "Docker Compose、Dockerfile、Nginx、Maven 配置和 package.json 关键项齐全"],
    ], widths=[3.6, 1.8, 10.7], size=10, center_cols=(1,))
    para(doc, "测试数据的状态分布为：教学班中已发布 47 个、待审核 5 个、草稿 19 个、复查更正中 1 个；成绩记录中已发布 287 条、待审核 30 条、草稿 115 条。")

    h2(doc, "6.2 尚未完成的验证")
    para(doc, "截至本报告整理时，JDK 21、Maven 3.9.9、Node.js 和 Docker Desktop 已下载并完成基本配置，但后端 mvn test、前端 npm install 与 npm run build、Docker Compose 启动以及浏览器端到端测试尚未完成。当前环境的命令行进程访问 Maven 仓库时被拒绝，Docker 所需的 WSL 2 功能需要重启 Windows 后才会生效。")
    para(doc, "首次在有网络且已重启的环境中运行时，应重点检查：Maven 能否下载 Spring Boot 4.2.1 依赖、Flyway 能否在 MySQL 8.4 上执行迁移脚本、前端依赖能否安装并构建成功，以及 Docker 启动后能否访问系统页面。这些内容需要在后续运行中补充结果。")
    para(doc, "单元测试文件已经编写，但本次没有实际运行，因此不能认为单元测试已经通过。静态检查和数据检查也只能发现语法、接口和测试数据方面的问题，不能代替真实编译、运行测试和页面操作。")


def chapter_7(doc: Document) -> None:
    h1(doc, "7 总结", page_break=True)
    h2(doc, "7.1 完成的工作")
    para(doc, "本项目完成了一个面向高校教学场景的成绩管理系统，主要工作包括：")
    bullet(doc, "设计 12 张业务表，编写建表脚本和生成测试数据的 Python 脚本，生成 72 个教学班和 432 条成绩记录。")
    bullet(doc, "实现基于 Spring Boot 4 的后端接口，覆盖登录认证、基础数据管理、教学班管理、成绩计算、成绩提交审核、复查处理、成绩单和学业统计。")
    bullet(doc, "实现基于 Vue 3 的前端页面，包含管理员、教师和学生三套功能界面，支持响应式布局和成绩单打印。")
    bullet(doc, "使用记录锁、事务、状态条件更新和操作日志处理成绩流转中的并发和记录问题。")
    bullet(doc, "提供 Docker Compose 部署配置、Maven 与 npm 构建文件、README、AI 对话记录和验证说明。")
    para(doc, "通过这个项目，我对前后端分离项目的接口设计、数据库约束、事务与行锁、权限校验和 Vue 页面状态管理有了更具体的理解。尤其是在成绩复查功能中，只退回被申请成绩而不是整班退回，需要在数据状态和界面显示上同时考虑，这部分实现花费了较多时间。")

    h2(doc, "7.2 不足与改进方向")
    para(doc, "系统目前还有一些不足：")
    bullet(doc, "成绩录入只支持逐条保存，尚未支持按 Excel 模板批量导入和导出。")
    bullet(doc, "一个教学班目前只对应一名任课教师和一个行政班，不支持合班上课或多教师共同录入。")
    bullet(doc, "缓考后的补考成绩录入、补考批次记录尚未实现。")
    bullet(doc, "复查进度和审核退回目前需要用户进入系统查看，没有接入短信或邮件通知。")
    bullet(doc, "管理员统计会把当前学期的成绩查询到内存后汇总，数据量较大时应改为数据库聚合查询或统计表。")
    bullet(doc, "受环境条件限制，编译、前端构建、Docker 运行和端到端操作还没有完成验证，这是后续首先要补充的工作。")
    para(doc, "后续计划先完成真实环境下的构建和运行测试，再根据测试结果补充批量导入、消息提醒和数据量较大时的统计优化。")


def references_and_appendix(doc: Document) -> None:
    h1(doc, "参考文献", page_break=True)
    refs = [
        "[1] Spring Boot. Spring Boot Reference Documentation[EB/OL]. https://docs.spring.io/spring-boot/.",
        "[2] Spring Framework. JdbcClient Javadoc[EB/OL]. https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jdbc/core/simple/JdbcClient.html.",
        "[3] Spring Security. Spring Security Reference[EB/OL]. https://docs.spring.io/spring-security/reference/.",
        "[4] Vue.js. Vue.js 3 Documentation[EB/OL]. https://vuejs.org/guide/.",
        "[5] Vue Router. Vue Router Documentation[EB/OL]. https://router.vuejs.org/.",
        "[6] Vite. Vite Guide[EB/OL]. https://vite.dev/guide/.",
        "[7] Oracle. MySQL 8.4 Reference Manual[EB/OL]. https://dev.mysql.com/doc/refman/8.4/en/.",
        "[8] Redgate. Flyway Documentation[EB/OL]. https://documentation.red-gate.com/flyway.",
        "[9] Docker. Docker Compose Documentation[EB/OL]. https://docs.docker.com/compose/.",
        "[10] OWASP. Password Storage Cheat Sheet[EB/OL]. https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html.",
    ]
    for ref in refs:
        paragraph = doc.add_paragraph(style="RefItem")
        run = paragraph.add_run(ref)
        set_font(run, size=10.5)

    h1(doc, "附录  演示账号与运行方式", page_break=True)
    table_caption(doc, "表 A-1  演示账号")
    add_table(doc, ["角色", "用户名", "密码", "说明"], [
        ["教务管理员", "admin", "Admin@123", "另有 dean / Admin@123"],
        ["任课教师", "t1002", "Teacher@123", "林晓梅老师，当前学期有 5 个教学班"],
        ["学生", "2024010101", "Student@123", "刘子涵，计算机科学与技术专业"],
    ], widths=[2.6, 3.1, 2.7, 7.7], size=10, center_cols=(0, 1, 2))
    para(doc, "其他教师账号为 t1001 至 t1013，密码均为 Teacher@123；其他学生账号为各学号，密码均为 Student@123。所有数据均为模拟数据，不对应真实学生和成绩。")
    para(doc, "Docker 演示方式如下（需要先启动 Docker Desktop，并确保本机 8080 端口未被占用）：")
    plain_line(doc, "cd university-grade-system", indent=0.6)
    plain_line(doc, "copy .env.example .env", indent=0.6)
    plain_line(doc, "docker compose up -d --build", indent=0.6)
    plain_line(doc, "浏览器访问 http://localhost:8080", indent=0.6)
    para(doc, "本地开发时，需要先启动 MySQL，再分别运行后端和前端：")
    plain_line(doc, "cd backend", indent=0.6)
    plain_line(doc, "mvn spring-boot:run", indent=0.6)
    plain_line(doc, "cd frontend", indent=0.6)
    plain_line(doc, "npm install", indent=0.6)
    plain_line(doc, "npm run dev", indent=0.6)
    para(doc, "数据库脚本位于 sql 目录，其中 01_schema.sql 为建表脚本，02_seed_data.sql 为测试数据脚本，00_init_database.sql 用于创建数据库和数据库账号。设计报告、AI 对话记录和验证说明均在 docs 目录中。")


def build_document() -> Path:
    global HEADINGS
    HEADINGS = []
    doc = setup_document()
    build_cover(doc)
    build_abstract(doc)
    toc_placeholder = build_toc_shell(doc)
    chapter_1(doc)
    chapter_2(doc)
    chapter_3(doc)
    chapter_4(doc)
    chapter_5(doc)
    chapter_6(doc)
    chapter_7(doc)
    references_and_appendix(doc)
    fill_toc(doc, HEADINGS, toc_placeholder)
    doc.save(str(OUTPUT))
    return OUTPUT


if __name__ == "__main__":
    out = build_document()
    print(f"report: {out} ({out.stat().st_size} bytes)")
