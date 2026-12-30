#!/usr/bin/env python3
"""对 tools/generate_seed.py 生成的内存数据做跨表一致性校验（不依赖数据库）。"""
from __future__ import annotations

import base64
import hashlib
import importlib.util
import sys
from collections import Counter, defaultdict
from decimal import Decimal
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("seed", ROOT / "tools/generate_seed.py")
seed = importlib.util.module_from_spec(spec)
spec.loader.exec_module(seed)

errors: list[str] = []


def check(condition: bool, message: str) -> None:
    if not condition:
        errors.append(message)


course_by_id = {c[0]: c for c in seed.COURSES}
class_ids = {c[0] for c in seed.CLASS_DEFS}
student_by_id = {s[0]: s for s in seed.STUDENTS}
offering_by_id = {o[0]: o for o in seed.OFFERING_ROWS}

# 1. 教学班唯一键 (term, course, class)
triples = [(o[1], o[2], o[4]) for o in seed.OFFERING_ROWS]
check(len(triples) == len(set(triples)), "教学班存在重复的 (学期, 课程, 班级) 组合")
for offering_id, term_id, course_id, teacher_id, class_id, *_ in seed.OFFERING_ROWS:
    check(term_id in {1, 2, 3}, f"教学班 {offering_id} 学期无效")
    check(course_id in course_by_id, f"教学班 {offering_id} 课程无效")
    check(class_id in class_ids, f"教学班 {offering_id} 班级无效")
    expected_teacher = course_by_id[course_id][7] + 1
    check(teacher_id == expected_teacher, f"教学班 {offering_id} 任课教师与课程归属不一致")
    weights = offering_by_id[offering_id][7:10]
    check(sum(weights) == 100, f"教学班 {offering_id} 权重之和不是 100")
    check(all(0 <= w <= 100 for w in weights), f"教学班 {offering_id} 权重越界")

# 2. 每门教学班名单与班级在籍学生数一致
offering_grades = defaultdict(list)
for row in seed.GRADE_ROWS:
    offering_grades[row[1]].append(row)
for offering_id, term_id, course_id, teacher_id, class_id, *_ in seed.OFFERING_ROWS:
    rows = offering_grades[offering_id]
    class_students = {s[0] for s in seed.STUDENTS if s[4] == class_id and s[8] == "ACTIVE"}
    grade_students = {r[2] for r in rows}
    check(len(rows) == 6, f"教学班 {offering_id} 成绩记录数不是 6")
    check(grade_students == class_students, f"教学班 {offering_id} 名单与班级在籍学生不一致")
    check(len(grade_students) == len(rows), f"教学班 {offering_id} 存在重复学生成绩")

# 3. 成绩计算与状态一致性
for row in seed.GRADE_ROWS:
    grade_id, offering_id, student_id, usual, midterm, final, total, gp, letter, exam_status, status, submitted_at, published_at, updated_at = row
    offering = offering_by_id[offering_id]
    w1, w2, w3 = offering[7:10]
    check(student_id in student_by_id, f"成绩 {grade_id} 学生不存在")
    check(exam_status in {"NORMAL", "ABSENT", "DEFERRED", "CHEAT"}, f"成绩 {grade_id} 考务状态非法")
    check(status in {"DRAFT", "SUBMITTED", "PUBLISHED"}, f"成绩 {grade_id} 状态非法")
    if exam_status in {"ABSENT", "CHEAT"}:
        check((usual, midterm, final) == (None, None, None), f"成绩 {grade_id} 缺考/违纪仍录入分数")
        check(total == Decimal("0.0") and gp == Decimal("0.0") and letter == "F", f"成绩 {grade_id} 缺考/违纪结果应为 0/F")
    elif exam_status == "DEFERRED":
        check((usual, midterm, final, total, gp, letter) == (None, None, None, None, None, None), f"成绩 {grade_id} 缓考结果应全为空")
    elif usual is not None and midterm is not None and final is not None:
        expected_total = (usual * w1 / Decimal(100) + midterm * w2 / Decimal(100) + final * w3 / Decimal(100)).quantize(Decimal("0.1"), rounding=seed.ROUND_HALF_UP)
        check(total == expected_total, f"成绩 {grade_id} 总评计算不一致: {total} != {expected_total}")
        expected_gp = (total / Decimal(10) - Decimal(5)).quantize(Decimal("0.1"), rounding=seed.ROUND_HALF_UP) if total >= 60 else Decimal("0.0")
        check(gp == expected_gp, f"成绩 {grade_id} 绩点不一致: {gp} != {expected_gp}")
        check(letter == seed.letter_and_gp(total)[1], f"成绩 {grade_id} 等级不一致")
    else:
        check(total is None and gp is None and letter is None, f"成绩 {grade_id} 分数不完整却有总评结果")
        check(status == "DRAFT", f"成绩 {grade_id} 非草稿状态却缺少成绩")
    if status in {"SUBMITTED", "PUBLISHED"}:
        check(exam_status != "NORMAL" or all(v is not None for v in (usual, midterm, final)), f"成绩 {grade_id} 已提交但正常考务成绩不完整")
        check(submitted_at is not None, f"成绩 {grade_id} 已提交但缺少提交时间")
    if status == "PUBLISHED":
        check(published_at is not None, f"成绩 {grade_id} 已发布但缺少发布时间")
    if status == "DRAFT":
        check(submitted_at is None and published_at is None, f"成绩 {grade_id} 草稿不应有提交/发布时间")

# 4. 教学班状态与成绩状态统计一致
for meta in seed.OFFERING_META.values():
    rows = offering_grades[meta["id"]]
    statuses = Counter(r[10] for r in rows)
    state = meta["state"]
    if state == "PUBLISHED":
        check(statuses == Counter({"PUBLISHED": 6}), f"教学班 {meta['id']} 已发布状态与明细不一致")
    elif state == "SUBMITTED":
        check(statuses == Counter({"SUBMITTED": 6}), f"教学班 {meta['id']} 待审核状态与明细不一致")
    elif state == "DRAFT":
        check(set(statuses) == {"DRAFT"}, f"教学班 {meta['id']} 草稿状态与明细不一致")
    elif state == "REOPENED":
        check(statuses == Counter({"PUBLISHED": 5, "DRAFT": 1}), f"教学班 {meta['id']} 更正中状态与明细不一致")
    else:
        errors.append(f"教学班 {meta['id']} 状态非法: {state}")

# 5. 复查申请与成绩、账号关联
grade_by_id = {r[0]: r for r in seed.GRADE_ROWS}
for appeal_id, grade_id, student_id, reason, status, reply, handled_by, created_at, handled_at in seed.APPEALS:
    check(grade_id in grade_by_id, f"复查 {appeal_id} 关联成绩不存在")
    if grade_id in grade_by_id:
        grade = grade_by_id[grade_id]
        check(grade[2] == student_id, f"复查 {appeal_id} 学生与成绩归属不一致")
        if status == "ACCEPTED":
            check(grade[10] == "DRAFT", f"复查 {appeal_id} 已受理但成绩未退回草稿")
        else:
            check(grade[10] == "PUBLISHED", f"复查 {appeal_id} 未受理但成绩不是已发布")
    check(status in {"PENDING", "ACCEPTED", "REJECTED"}, f"复查 {appeal_id} 状态非法")
    if status == "PENDING":
        check(reply is None and handled_by is None and handled_at is None, f"复查 {appeal_id} 待处理却有处理信息")
    else:
        check(bool(reply) and handled_by == 1 and handled_at is not None, f"复查 {appeal_id} 已处理但缺少处理信息")
    check(handled_by in (None, 1), f"复查 {appeal_id} 处理人不是管理员")

# 6. 账号密码散列与角色绑定
USER_ROWS = []
for t in seed.TEACHERS:
    username = t[1].lower()
    USER_ROWS.append((username, "Teacher@123", "TEACHER", t[0]))
for s in seed.STUDENTS:
    USER_ROWS.append((s[1], "Student@123", "STUDENT", s[0]))
for username, password, role, ref_id in USER_ROWS:
    encoded = seed.password_hash(password, username)
    prefix, iterations, salt_b64, digest_b64 = encoded.split("$")
    digest = hashlib.pbkdf2_hmac("sha256", password.encode(), base64.b64decode(salt_b64), int(iterations), dklen=32)
    check(prefix == "pbkdf2" and int(iterations) == 210_000, f"账号 {username} 散列参数不正确")
    check(base64.b64encode(digest).decode() == digest_b64, f"账号 {username} 密码散列校验失败")
    check(role in {"TEACHER", "STUDENT"} and ref_id > 0, f"账号 {username} 角色绑定无效")

# 7. 学期表
check(sum(t[4] for t in seed.TERMS) == 1, "当前学期必须有且仅有一个")
for term in seed.TERMS:
    check(term[2] < term[3], f"学期 {term[0]} 起止日期不正确")

if errors:
    print("\n".join("[FAIL] " + e for e in errors))
    print(f"种子数据一致性校验失败：{len(errors)} 项")
    sys.exit(1)
print("种子数据跨表一致性校验通过：")
print(f"  - 教学班 {len(seed.OFFERING_ROWS)} 个，成绩 {len(seed.GRADE_ROWS)} 条，复查 {len(seed.APPEALS)} 条，账号 {87} 个")
print(f"  - 教学班状态：{dict(Counter(m['state'] for m in seed.OFFERING_META.values()))}")
print(f"  - 成绩状态：{dict(Counter(r[10] for r in seed.GRADE_ROWS))}")
