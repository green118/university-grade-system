#!/usr/bin/env python3
"""生成《知行教务》确定性演示数据（SQL + 汇总 JSON）。

仅使用 Python 标准库。重新运行会覆盖 sql/02_seed_data.sql、
backend/src/main/resources/db/migration/V2__seed_data.sql 与 docs/seed-summary.json。
"""
from __future__ import annotations

import base64
import hashlib
import json
import random
from collections import Counter, defaultdict
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RNG = random.Random(20261231)
PBKDF2_ITERATIONS = 210_000
ONE_DECIMAL = Decimal("0.1")


def q(value) -> str:
    if value is None:
        return "NULL"
    if isinstance(value, Decimal):
        return str(value)
    if isinstance(value, bool):
        return "1" if value else "0"
    if isinstance(value, (int, float)):
        return str(value)
    text = str(value).replace("\\", "\\\\").replace("'", "''")
    return f"'{text}'"


def insert(table: str, columns: list[str], rows: list[tuple]) -> str:
    if not rows:
        return ""
    values = ",\n".join("    (" + ", ".join(q(v) for v in row) + ")" for row in rows)
    return f"INSERT IGNORE INTO {table} ({', '.join(columns)}) VALUES\n{values};\n"


def round1(value: Decimal) -> Decimal:
    return value.quantize(ONE_DECIMAL, rounding=ROUND_HALF_UP)


def password_hash(password: str, username: str) -> str:
    salt_rng = random.Random("salt::" + username)
    salt = salt_rng.randbytes(16)
    digest = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, PBKDF2_ITERATIONS, dklen=32)
    return "pbkdf2${}${}${}".format(
        PBKDF2_ITERATIONS,
        base64.b64encode(salt).decode("ascii"),
        base64.b64encode(digest).decode("ascii"),
    )


# ---------------------------------------------------------------------------
# 基础数据
# ---------------------------------------------------------------------------
COLLEGES = [
    (1, "CS", "计算机与信息工程学院"),
    (2, "SEM", "经济管理学院"),
    (3, "SFL", "外国语学院"),
    (4, "GEN", "通识教育学院"),
]

MAJORS = [
    (1, 1, "CS", "计算机科学与技术", 4),
    (2, 1, "SE", "软件工程", 4),
    (3, 1, "DS", "数据科学与大数据技术", 4),
    (4, 2, "ACC", "会计学", 4),
    (5, 2, "BA", "工商管理", 4),
    (6, 3, "ENG", "英语", 4),
]

CLASS_DEFS = [
    (1, 1, 2023, "计科2301班", "刘敏"),
    (2, 1, 2024, "计科2401班", "刘敏"),
    (3, 2, 2023, "软工2301班", "陈晨"),
    (4, 2, 2024, "软工2401班", "陈晨"),
    (5, 3, 2023, "数据2301班", "周宁"),
    (6, 3, 2024, "数据2401班", "周宁"),
    (7, 4, 2023, "会计2301班", "赵蕾"),
    (8, 4, 2024, "会计2401班", "赵蕾"),
    (9, 5, 2023, "工商2301班", "孙悦"),
    (10, 5, 2024, "工商2401班", "孙悦"),
    (11, 6, 2023, "英语2301班", "林静"),
    (12, 6, 2024, "英语2401班", "林静"),
]

TEACHERS = [
    (1, "T1001", "陈志远", "男", "教授", 1),
    (2, "T1002", "林晓梅", "女", "副教授", 1),
    (3, "T1003", "周建国", "男", "教授", 1),
    (4, "T1004", "赵文静", "女", "副教授", 1),
    (5, "T1005", "孙浩然", "男", "讲师", 1),
    (6, "T1006", "何明哲", "男", "教授", 2),
    (7, "T1007", "吴雅琴", "女", "副教授", 2),
    (8, "T1008", "郑博文", "男", "讲师", 2),
    (9, "T1009", "王丽娜", "女", "讲师", 2),
    (10, "T1010", "张海峰", "男", "副教授", 3),
    (11, "T1011", "李晓彤", "女", "讲师", 3),
    (12, "T1012", "刘思雨", "女", "讲师", 4),
    (13, "T1013", "马国庆", "男", "讲师", 4),
]

# (id, code, name, college_id, category, credits, hours, teacher_index)
COURSES = [
    (1, "CS101", "程序设计基础", 1, "MAJOR_REQUIRED", "4.0", 64, 0),
    (2, "CS201", "数据结构", 1, "MAJOR_REQUIRED", "4.0", 64, 0),
    (3, "CS202", "计算机组成原理", 1, "MAJOR_REQUIRED", "4.0", 64, 2),
    (4, "CS203", "操作系统", 1, "MAJOR_REQUIRED", "4.0", 64, 2),
    (5, "CS204", "计算机网络", 1, "MAJOR_REQUIRED", "3.5", 56, 3),
    (6, "CS205", "数据库原理", 1, "MAJOR_REQUIRED", "3.5", 56, 1),
    (7, "CS301", "软件工程导论", 1, "MAJOR_REQUIRED", "3.0", 48, 3),
    (8, "CS302", "大数据技术原理", 1, "MAJOR_ELECTIVE", "3.0", 48, 4),
    (9, "CS303", "人工智能导论", 1, "MAJOR_ELECTIVE", "2.5", 40, 4),
    (10, "CS304", "Web应用开发", 1, "MAJOR_ELECTIVE", "3.0", 48, 1),
    (11, "ACC101", "基础会计学", 2, "MAJOR_REQUIRED", "3.0", 48, 6),
    (12, "ACC201", "中级财务会计", 2, "MAJOR_REQUIRED", "3.5", 56, 6),
    (13, "BA101", "管理学原理", 2, "MAJOR_REQUIRED", "3.0", 48, 5),
    (14, "BA201", "市场营销学", 2, "MAJOR_REQUIRED", "3.0", 48, 7),
    (15, "SEM101", "微观经济学", 2, "MAJOR_REQUIRED", "2.5", 40, 5),
    (16, "SEM102", "创业管理", 2, "MAJOR_ELECTIVE", "2.0", 32, 7),
    (17, "SEM103", "统计学", 2, "MAJOR_REQUIRED", "3.0", 48, 8),
    (18, "ENG101", "综合英语", 3, "MAJOR_REQUIRED", "4.0", 64, 9),
    (19, "ENG102", "英语视听说", 3, "MAJOR_REQUIRED", "2.0", 32, 9),
    (20, "ENG201", "翻译理论与实践", 3, "MAJOR_REQUIRED", "2.5", 40, 10),
    (21, "ENG202", "商务英语", 3, "MAJOR_ELECTIVE", "2.0", 32, 10),
    (22, "ENG203", "跨文化交际", 3, "MAJOR_ELECTIVE", "2.0", 32, 10),
    (23, "GEN101", "大学英语", 3, "GENERAL_REQUIRED", "2.0", 32, 10),
    (24, "GEN102", "高等数学", 4, "GENERAL_REQUIRED", "4.0", 64, 11),
    (25, "GEN103", "大学体育", 4, "GENERAL_REQUIRED", "1.0", 32, 11),
    (26, "GEN104", "思想道德与法治", 4, "GENERAL_REQUIRED", "2.0", 32, 12),
    (27, "GEN105", "大学生心理健康教育", 4, "GENERAL_ELECTIVE", "1.5", 24, 12),
]
COURSE_BY_CODE = {c[1]: c for c in COURSES}

TERMS = [
    (1, "2025-2026学年第一学期", "2025-09-01", "2026-01-16", 0),
    (2, "2025-2026学年第二学期", "2026-02-23", "2026-07-03", 0),
    (3, "2026-2027学年第一学期", "2026-09-07", "2027-01-15", 1),
]

# 每个班级在三个学期各修读两门课程，共 72 个教学班、432 条成绩记录
PLAN = {
    1: [
        ["CS101", "GEN102"], ["CS201", "GEN102"], ["CS101", "GEN102"],
        ["CS201", "GEN104"], ["CS101", "GEN102"], ["CS201", "GEN104"],
        ["ACC101", "GEN101"], ["SEM101", "GEN101"], ["BA101", "GEN101"],
        ["SEM101", "GEN105"], ["ENG101", "GEN101"], ["ENG101", "GEN101"],
    ],
    2: [
        ["CS201", "CS205"], ["CS203", "CS205"], ["CS301", "CS205"],
        ["CS304", "CS203"], ["CS302", "CS201"], ["CS303", "CS301"],
        ["ACC201", "SEM103"], ["ACC101", "BA101"], ["BA201", "SEM103"],
        ["SEM102", "SEM103"], ["ENG102", "ENG201"], ["ENG102", "ENG201"],
    ],
    3: [
        ["CS203", "CS303"], ["CS204", "CS304"], ["CS204", "CS304"],
        ["CS205", "CS302"], ["CS304", "CS302"], ["CS205", "CS303"],
        ["SEM102", "SEM101"], ["ACC201", "SEM103"], ["SEM101", "SEM102"],
        ["BA101", "BA201"], ["ENG202", "ENG203"], ["ENG202", "ENG203"],
    ],
}

SURNAMES = [
    "王", "李", "张", "刘", "陈", "杨", "赵", "黄", "周", "吴", "徐", "孙",
    "胡", "朱", "高", "林", "何", "郭", "马", "罗", "梁", "宋", "郑", "谢",
]
MALE_GIVEN = [
    "子涵", "浩然", "思远", "嘉豪", "宇航", "明轩", "俊杰", "博文", "一诺",
    "天佑", "致远", "泽宇", "文博", "子墨", "睿哲", "景行", "承泽", "启航",
    "思齐", "修远", "云帆", "晨阳", "书恒", "嘉树",
]
FEMALE_GIVEN = [
    "雨桐", "欣怡", "诗琪", "若曦", "语嫣", "佳宁", "梓萱", "晨曦", "慧敏",
    "可馨", "梦瑶", "静怡", "雅琪", "心悦", "清妍", "知夏", "书瑶", "安然",
    "亦菲", "若琳", "思彤", "婉清", "沐晴", "映雪",
]

WEIGHT_PATTERNS = [(20, 20, 60), (30, 20, 50), (30, 10, 60), (20, 30, 50)]
BUILDINGS = ["博学楼", "明德楼", "致远楼", "敏行楼", "格物楼"]
WEEKDAYS = ["周一", "周二", "周三", "周四", "周五"]


def build_students():
    rows = []
    male_i = female_i = 0
    for class_id, major_id, grade_year, _, _ in CLASS_DEFS:
        major_pos = (major_id - 1) // 1 + 1  # 1..6
        class_seq = 1 if class_id % 2 == 1 else 2
        for seq in range(1, 7):
            is_male = seq % 2 == 1
            if is_male:
                name = SURNAMES[male_i % 24] + MALE_GIVEN[male_i // 24]
                male_i += 1
            else:
                name = SURNAMES[female_i % 24] + FEMALE_GIVEN[female_i // 24]
                female_i += 1
            student_no = f"{grade_year}{major_pos:02d}{class_seq:02d}{seq:02d}"
            rows.append((
                (class_id - 1) * 6 + seq,
                student_no, name, "男" if is_male else "女", class_id, grade_year,
                "139" + student_no[-8:], student_no + "@stu.campus.edu.cn", "ACTIVE",
                "2025-08-28 09:00:00",
            ))
    assert len({r[1] for r in rows}) == 72
    assert len({r[2] for r in rows}) == 72
    return rows


STUDENTS = build_students()


def letter_and_gp(total: Decimal) -> tuple[Decimal, str]:
    if total >= Decimal("90"):
        letter = "A"
    elif total >= Decimal("80"):
        letter = "B"
    elif total >= Decimal("70"):
        letter = "C"
    elif total >= Decimal("60"):
        letter = "D"
    else:
        letter = "F"
    gp = round1(total / Decimal("10") - Decimal("5")) if total >= Decimal("60") else Decimal("0.0")
    return gp, letter


def raw_scores(ability: float) -> tuple[Decimal, Decimal, Decimal]:
    def clamp(value: float) -> Decimal:
        return round1(Decimal(str(max(32.0, min(100.0, value)))))

    usual = clamp(ability + RNG.uniform(3, 10))
    midterm = clamp(ability + RNG.uniform(-5, 5))
    final = clamp(ability + RNG.uniform(-8, 4))
    return usual, midterm, final


def build_data():
    rng = random.Random(20261231)
    abilities = {}
    for student in STUDENTS:
        abilities[student[0]] = max(48.0, min(94.0, rng.gauss(74.5, 9.2)))

    grade_rows = []
    grade_lookup = {}
    offering_rows = []
    offering_meta = {}
    grade_id = 1
    for term_id in (1, 2, 3):
        for local in range(24):
            idx = (term_id - 1) * 24 + local
            offering_id = idx + 1
            class_idx = local // 2
            class_id = class_idx + 1
            course_code = PLAN[term_id][class_idx][local % 2]
            course = COURSE_BY_CODE[course_code]
            course_id, teacher_idx = course[0], course[7]
            teacher_id = teacher_idx + 1
            weights = WEIGHT_PATTERNS[idx % len(WEIGHT_PATTERNS)]
            building = BUILDINGS[idx % len(BUILDINGS)]
            room = f"{building}{'ABC'[idx % 3]}{201 + (idx * 7) % 300}"
            schedule = f"{WEEKDAYS[idx % 5]} 1-2节, {WEEKDAYS[(idx + 2) % 5]} 3-4节"
            created_base = {1: "2025-08-22 09:00:00", 2: "2026-02-13 09:00:00", 3: "2026-08-28 09:00:00"}[term_id]
            created_at = created_base[:-2] + f"{(int(created_base[-2:]) + local) % 60:02d}"

            if term_id == 1:
                state = "PUBLISHED"
            elif term_id == 2:
                state = {0: "REOPENED", 5: "DRAFT", 6: "SUBMITTED"}.get(local, "PUBLISHED")
            else:
                state = "PUBLISHED" if local <= 1 else "SUBMITTED" if local <= 5 else "DRAFT"

            if term_id == 1:
                submitted_base, published_base = "2026-01-19 10:00:00", "2026-01-21 09:30:00"
            elif term_id == 2:
                submitted_base, published_base = "2026-07-06 10:00:00", "2026-07-08 09:30:00"
            else:
                submitted_base, published_base = "2026-12-18 10:00:00", "2026-12-21 09:00:00"

            # 当前学期的待审核记录使用更近的提交时间；补考/补录批次在学期末完成
            if state == "SUBMITTED":
                submitted_base = "2026-12-28 16:00:00" if term_id == 3 else "2026-07-07 11:00:00"
            if state == "REOPENED":
                submitted_base = "2026-07-06 10:00:00"
                published_base = "2026-07-08 09:30:00"

            is_rejected_offering = term_id == 3 and local == 8
            if is_rejected_offering:
                state = "DRAFT"
            review_remark = "成绩分布异常，请核对期末卷面得分后重新提交。" if is_rejected_offering else None
            reviewed_at = None

            if state == "DRAFT":
                if term_id == 2:
                    complete_rows = 3 if local == 5 else 0
                elif term_id == 3:
                    complete_rows = 2 + (((local - 6) // 2) % 4) if (local - 6) % 2 == 0 else 0
                else:
                    complete_rows = 0
            else:
                complete_rows = 6

            row_statuses = []
            for row_idx in range(6):
                student_id = (class_id - 1) * 6 + row_idx + 1
                status = state
                if state == "REOPENED":
                    status = "DRAFT" if row_idx == 0 else "PUBLISHED"
                elif state == "DRAFT":
                    status = "DRAFT"

                usual = midterm = final = total = gp = letter = None
                exam_status = "NORMAL"

                # 特殊考务状态：一条缺考、一条缓考
                if idx == 3 and row_idx == 2 and status == "PUBLISHED":
                    exam_status = "ABSENT"
                    total, gp, letter = Decimal("0.0"), Decimal("0.0"), "F"
                elif idx == 60 and row_idx == 5 and status == "DRAFT":
                    exam_status = "DEFERRED"
                else:
                    ability = abilities[student_id]
                    u, m, f = raw_scores(ability + rng.uniform(-2.0, 2.0))
                    if row_idx < complete_rows:
                        usual, midterm, final = u, m, f
                        total = round1(
                            usual * weights[0] / Decimal("100")
                            + midterm * weights[1] / Decimal("100")
                            + final * weights[2] / Decimal("100")
                        )
                        gp, letter = letter_and_gp(total)

                if status == "DRAFT":
                    submitted_at = published_at = None
                    if state == "REOPENED" and row_idx == 0:
                        updated_at = "2026-12-29 10:15:00"
                    elif term_id == 3:
                        updated_at = f"2026-12-30 09:{10 + (idx + row_idx) % 45:02d}:00"
                    else:
                        updated_at = f"2026-07-10 16:{10 + (idx + row_idx) % 45:02d}:00"
                elif status == "SUBMITTED":
                    minute = (idx * 3 + row_idx) % 50
                    submitted_at = submitted_base[:14] + f"{minute:02d}:00"
                    published_at = None
                    updated_at = submitted_at
                else:
                    minute = (idx * 3 + row_idx) % 50
                    submitted_at = submitted_base[:14] + f"{minute:02d}:00"
                    published_at = published_base[:14] + f"{minute:02d}:00"
                    updated_at = published_at

                row = (
                    grade_id, offering_id, student_id,
                    usual, midterm, final, total, gp, letter,
                    exam_status, status, submitted_at, published_at, updated_at,
                )
                grade_rows.append(row)
                grade_lookup[(offering_id, row_idx)] = grade_id
                row_statuses.append(status)
                grade_id += 1

            max_updated = max(r[13] for r in grade_rows[-6:])
            if state in ("PUBLISHED", "REOPENED"):
                reviewed_at = published_base if state == "PUBLISHED" else published_base
            if is_rejected_offering:
                reviewed_at = "2026-12-30 09:00:00"
                max_updated = "2026-12-30 09:05:00"

            offering_rows.append((
                offering_id, term_id, course_id, teacher_id, class_id, room, schedule,
                weights[0], weights[1], weights[2], review_remark, reviewed_at,
                created_at, max_updated,
            ))
            offering_meta[idx] = {
                "id": offering_id, "term_id": term_id, "local": local, "state": state,
                "class_idx": class_idx, "course": course_code, "row_statuses": row_statuses,
                "submitted_base": submitted_base, "published_base": published_base,
                "created_at": created_at, "updated_at": max_updated,
                "is_rejected": is_rejected_offering, "teacher_id": teacher_id,
                "course_id": course_id,
            }
    return grade_rows, grade_lookup, offering_rows, offering_meta


GRADE_ROWS, GRADE_LOOKUP, OFFERING_ROWS, OFFERING_META = build_data()


def build_appeals():
    appeals = []
    # (id, grade_id, student_id, reason, status, reply, handled_by, created_at, handled_at)
    appeals.append((
        1, GRADE_LOOKUP[(25, 0)], 1,
        "期末计算题第3题得分与预估差距较大，申请复核卷面得分。",
        "ACCEPTED", "经复核，期末卷面漏登6分，现退回任课教师更正并重新提交。",
        1, "2026-12-28 09:10:00", "2026-12-29 10:15:00",
    ))
    appeals.append((
        2, GRADE_LOOKUP[(1, 1)], 2,
        "平时成绩登记为78分，与实验报告提交记录不一致，申请核查。",
        "PENDING", None, None, "2026-12-30 14:20:00", None,
    ))
    appeals.append((
        3, GRADE_LOOKUP[(3, 0)], 7,
        "总评成绩低于预期，希望核对期中与期末两次考试的计分比例。",
        "REJECTED", "经核对评分标准、卷面记录及权重设置，成绩计算无误，维持原成绩。",
        1, "2026-12-20 10:05:00", "2026-12-23 15:30:00",
    ))
    appeals.append((
        4, GRADE_LOOKUP[(26, 2)], 3,
        "期末试卷第三大题小分合计似有遗漏，申请复核。",
        "PENDING", None, None, "2026-12-30 16:45:00", None,
    ))
    return appeals


APPEALS = build_appeals()


def build_logs():
    logs = []
    admin_id = 1
    for idx in range(72):
        meta = OFFERING_META[idx]
        offering_id = meta["id"]
        state = meta["state"]
        created = meta["created_at"]
        umber = sum(1 for r in GRADE_ROWS if r[1] == offering_id)
        logs.append((offering_id, admin_id, "CREATE", f"新建教学班并初始化 {umber} 名学生的成绩记录。", created))
        teacher_uid = 2 + meta["teacher_id"]
        if state in ("PUBLISHED", "REOPENED"):
            logs.append((offering_id, teacher_uid, "SUBMIT", f"提交 {umber} 条成绩进入教务审核。", meta["submitted_base"]))
            logs.append((offering_id, admin_id, "PUBLISH", f"审核通过，发布 {umber} 条成绩。", meta["published_base"]))
        elif state == "SUBMITTED":
            logs.append((offering_id, teacher_uid, "SUBMIT", f"提交 {umber} 条成绩进入教务审核。", meta["submitted_base"]))
        elif meta["is_rejected"]:
            logs.append((offering_id, teacher_uid, "SUBMIT", "提交 6 条成绩进入教务审核。", "2026-12-27 11:00:00"))
            logs.append((offering_id, admin_id, "REJECT", "审核退回：成绩分布异常，请核对期末卷面得分后重新提交。", "2026-12-30 09:00:00"))
    logs.append((25, admin_id, "APPEAL_ACCEPT", "受理成绩复查并退回 1 条成绩，待任课教师更正后重新提交。", "2026-12-29 10:15:00"))
    logs.append((3, admin_id, "APPEAL_REJECT", "成绩复查结论：计分无误，维持原成绩。", "2026-12-23 15:30:00"))
    logs.sort(key=lambda x: (x[4], x[0]))
    return [(i + 1, *row) for i, row in enumerate(logs)]


LOGS = build_logs()


def summary():
    states = Counter(m["state"] for m in OFFERING_META.values())
    grade_status = Counter(r[10] for r in GRADE_ROWS)
    published_grades = [r for r in GRADE_ROWS if r[10] == "PUBLISHED" and r[6] is not None]
    passed = sum(1 for r in GRADE_ROWS if r[10] == "PUBLISHED" and r[6] is not None and r[6] >= 60)
    avg = (sum(r[6] for r in published_grades) / len(published_grades)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    return {
        "generatedBy": "tools/generate_seed.py",
        "randomSeed": 20261231,
        "passwordHash": "PBKDF2-HMAC-SHA256, 210000 iterations, per-account random salt",
        "counts": {
            "colleges": len(COLLEGES), "majors": len(MAJORS), "classes": len(CLASS_DEFS),
            "students": len(STUDENTS), "teachers": len(TEACHERS), "courses": len(COURSES),
            "terms": len(TERMS), "offerings": len(OFFERING_ROWS), "gradeRecords": len(GRADE_ROWS),
            "appeals": len(APPEALS), "auditLogs": len(LOGS), "userAccounts": 2 + len(TEACHERS) + len(STUDENTS),
        },
        "offeringStates": dict(sorted(states.items())),
        "gradeStatuses": dict(sorted(grade_status.items())),
        "examStatuses": dict(sorted(Counter(r[9] for r in GRADE_ROWS).items())),
        "appealStatuses": dict(sorted(Counter(a[4] for a in APPEALS).items())),
        "publishedGrades": len(published_grades),
        "publishedPassed": passed,
        "publishedPassRate": str((Decimal(passed) * 100 / len(published_grades)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)) + "%",
        "publishedAverage": str(avg),
    }


def main():
    sql_parts = [
        "-- 《知行教务》测试数据（V2__seed_data.sql）\n"
        "-- 由 tools/generate_seed.py 确定性生成，随机种子 20261231。\n"
        "-- 覆盖 4 个学院、6 个专业、12 个班级、72 名学生、13 名教师、27 门课程、3 个学期、72 个教学班、432 条成绩。\n"
        "-- 演示账号见 README.md；密码均以 PBKDF2-HMAC-SHA256 加盐存储。\n"
        "SET NAMES utf8mb4;\n",
    ]
    sql_parts.append(insert("college", ["id", "code", "name", "created_at"],
                            [(c[0], c[1], c[2], "2025-08-20 09:00:00") for c in COLLEGES]))
    sql_parts.append(insert("major", ["id", "college_id", "code", "name", "duration", "created_at"],
                            [(m[0], m[1], m[2], m[3], m[4], "2025-08-20 09:00:00") for m in MAJORS]))
    sql_parts.append(insert("class_group", ["id", "major_id", "grade_year", "name", "counselor", "created_at"],
                            [(c[0], c[1], c[2], c[3], c[4], "2025-08-21 09:00:00") for c in CLASS_DEFS]))
    sql_parts.append(insert("student", [
        "id", "student_no", "name", "gender", "class_id", "enrollment_year", "phone", "email", "status", "created_at",
    ], STUDENTS))
    teacher_rows = [
        (t[0], t[1], t[2], t[3], t[4], t[5], f"1380000{t[0]:04d}",
         t[1].lower() + "@campus.edu.cn", "2025-08-20 09:00:00")
        for t in TEACHERS
    ]
    sql_parts.append(insert("teacher", [
        "id", "teacher_no", "name", "gender", "title", "college_id", "phone", "email", "created_at",
    ], teacher_rows))
    sql_parts.append(insert("course", [
        "id", "code", "name", "college_id", "category", "credits", "total_hours", "created_at",
    ], [(c[0], c[1], c[2], c[3], c[4], Decimal(c[5]), c[6], "2025-08-21 09:00:00") for c in COURSES]))
    sql_parts.append(insert("academic_term", [
        "id", "name", "start_date", "end_date", "is_current", "created_at",
    ], [(t[0], t[1], t[2], t[3], t[4], "2025-08-18 09:00:00") for t in TERMS]))
    sql_parts.append(insert("course_offering", [
        "id", "term_id", "course_id", "teacher_id", "class_group_id", "classroom", "schedule_info",
        "usual_weight", "midterm_weight", "final_weight", "review_remark", "reviewed_at",
        "created_at", "updated_at",
    ], OFFERING_ROWS))

    user_rows = [
        (1, "admin", password_hash("Admin@123", "admin"), "教务处管理员", "ADMIN", None, 1, "2025-08-20 09:00:00"),
        (2, "dean", password_hash("Admin@123", "dean"), "教学运行主管", "ADMIN", None, 1, "2025-08-20 09:05:00"),
    ]
    for t in TEACHERS:
        username = t[1].lower()
        user_rows.append((2 + t[0], username, password_hash("Teacher@123", username), t[2], "TEACHER", t[0], 1, "2025-08-20 09:10:00"))
    for s in STUDENTS:
        username = s[1]
        user_rows.append((15 + s[0], username, password_hash("Student@123", username), s[2], "STUDENT", s[0], 1, "2025-08-28 09:05:00"))
    sql_parts.append(insert("sys_user", [
        "id", "username", "password_hash", "display_name", "role", "ref_id", "enabled", "created_at",
    ], user_rows))
    sql_parts.append(insert("grade_record", [
        "id", "offering_id", "student_id", "usual_score", "midterm_score", "final_score",
        "total_score", "grade_point", "letter_grade", "exam_status", "status", "submitted_at",
        "published_at", "updated_at",
    ], GRADE_ROWS))
    sql_parts.append(insert("grade_appeal", [
        "id", "grade_id", "student_id", "reason", "status", "reply", "handled_by", "created_at", "handled_at",
    ], APPEALS))
    sql_parts.append(insert("grade_audit_log", [
        "id", "offering_id", "operator_id", "action", "detail", "created_at",
    ], [(l[0], l[1], l[2], l[3], l[4], l[5]) for l in LOGS]))
    sql = "\n".join(sql_parts)

    seed_targets = [
        ROOT / "backend/src/main/resources/db/migration/V2__seed_data.sql",
        ROOT / "sql/02_seed_data.sql",
    ]
    for target in seed_targets:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(sql, encoding="utf-8", newline="\n")

    schema_text = (ROOT / "backend/src/main/resources/db/migration/V1__schema.sql").read_text(encoding="utf-8")
    (ROOT / "sql/01_schema.sql").write_text(schema_text, encoding="utf-8", newline="\n")

    stats = summary()
    summary_path = ROOT / "docs/seed-summary.json"
    summary_path.parent.mkdir(parents=True, exist_ok=True)
    summary_path.write_text(json.dumps(stats, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(json.dumps(stats, ensure_ascii=False, indent=2))
    print(f"SQL bytes: {len(sql.encode('utf-8'))}")


if __name__ == "__main__":
    main()
