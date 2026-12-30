package com.campus.grade.repository;

import com.campus.grade.domain.Role;
import com.campus.grade.dto.AdminDtos;
import com.campus.grade.dto.CommonDtos;
import org.springframework.jdbc.core.JdbcClient;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class BaseDataRepository {

    private static final RowMapper<AdminDtos.TermRow> TERM_MAPPER = (rs, rowNum) -> new AdminDtos.TermRow(
            rs.getLong("id"), rs.getString("name"),
            JdbcRows.nullableDate(rs, "start_date"), JdbcRows.nullableDate(rs, "end_date"),
            rs.getBoolean("is_current"), rs.getLong("offering_count"));

    private static final RowMapper<CommonDtos.TermOption> TERM_OPTION_MAPPER = (rs, rowNum) ->
            new CommonDtos.TermOption(rs.getLong("id"), rs.getString("name"), rs.getBoolean("is_current"));

    private static final RowMapper<AdminDtos.CollegeRow> COLLEGE_MAPPER = (rs, rowNum) -> new AdminDtos.CollegeRow(
            rs.getLong("id"), rs.getString("code"), rs.getString("name"),
            rs.getLong("major_count"), rs.getLong("teacher_count"));

    private static final RowMapper<AdminDtos.MajorRow> MAJOR_MAPPER = (rs, rowNum) -> new AdminDtos.MajorRow(
            rs.getLong("id"), rs.getString("code"), rs.getString("name"),
            rs.getLong("college_id"), rs.getString("college_name"), rs.getInt("duration"), rs.getLong("class_count"));

    private static final RowMapper<AdminDtos.ClassRow> CLASS_MAPPER = (rs, rowNum) -> new AdminDtos.ClassRow(
            rs.getLong("id"), rs.getString("name"), rs.getLong("major_id"), rs.getString("major_name"),
            rs.getLong("college_id"), rs.getString("college_name"), rs.getInt("grade_year"),
            rs.getString("counselor"), rs.getLong("student_count"));

    private static final RowMapper<AdminDtos.StudentRow> STUDENT_MAPPER = (rs, rowNum) -> new AdminDtos.StudentRow(
            rs.getLong("id"), rs.getString("student_no"), rs.getString("name"), rs.getString("gender"),
            rs.getLong("class_id"), rs.getString("class_name"), rs.getString("major_name"),
            rs.getString("college_name"), rs.getInt("enrollment_year"), rs.getString("phone"),
            rs.getString("email"), rs.getString("status"));

    private static final RowMapper<AdminDtos.TeacherRow> TEACHER_MAPPER = (rs, rowNum) -> new AdminDtos.TeacherRow(
            rs.getLong("id"), rs.getString("teacher_no"), rs.getString("name"), rs.getString("gender"),
            rs.getString("title"), rs.getLong("college_id"), rs.getString("college_name"),
            rs.getString("phone"), rs.getString("email"));

    private static final RowMapper<AdminDtos.CourseRow> COURSE_MAPPER = (rs, rowNum) -> new AdminDtos.CourseRow(
            rs.getLong("id"), rs.getString("code"), rs.getString("name"), rs.getLong("college_id"),
            rs.getString("college_name"), com.campus.grade.domain.CourseCategory.valueOf(rs.getString("category")),
            rs.getBigDecimal("credits"), rs.getInt("total_hours"), rs.getLong("offering_count"));

    private static final String TERM_SELECT = """
            SELECT t.id, t.name, t.start_date, t.end_date, t.is_current,
                   (SELECT COUNT(*) FROM course_offering o WHERE o.term_id = t.id) AS offering_count
            FROM academic_term t
            """;

    private static final String COLLEGE_SELECT = """
            SELECT c.id, c.code, c.name,
                   (SELECT COUNT(*) FROM major m WHERE m.college_id = c.id) AS major_count,
                   (SELECT COUNT(*) FROM teacher t WHERE t.college_id = c.id) AS teacher_count
            FROM college c
            """;

    private static final String MAJOR_SELECT = """
            SELECT m.id, m.code, m.name, m.college_id, c.name AS college_name, m.duration,
                   (SELECT COUNT(*) FROM class_group cg WHERE cg.major_id = m.id) AS class_count
            FROM major m JOIN college c ON c.id = m.college_id
            """;

    private static final String CLASS_SELECT = """
            SELECT cg.id, cg.name, cg.major_id, m.name AS major_name, m.college_id, c.name AS college_name,
                   cg.grade_year, cg.counselor,
                   (SELECT COUNT(*) FROM student s WHERE s.class_id = cg.id) AS student_count
            FROM class_group cg
            JOIN major m ON m.id = cg.major_id
            JOIN college c ON c.id = m.college_id
            """;

    private static final String STUDENT_SELECT = """
            SELECT s.id, s.student_no, s.name, s.gender, s.class_id, cg.name AS class_name,
                   m.name AS major_name, col.name AS college_name, s.enrollment_year, s.phone, s.email, s.status
            FROM student s
            JOIN class_group cg ON cg.id = s.class_id
            JOIN major m ON m.id = cg.major_id
            JOIN college col ON col.id = m.college_id
            """;

    private static final String TEACHER_SELECT = """
            SELECT t.id, t.teacher_no, t.name, t.gender, t.title, t.college_id, c.name AS college_name,
                   t.phone, t.email
            FROM teacher t JOIN college c ON c.id = t.college_id
            """;

    private static final String COURSE_SELECT = """
            SELECT c.id, c.code, c.name, c.college_id, col.name AS college_name, c.category, c.credits,
                   c.total_hours,
                   (SELECT COUNT(*) FROM course_offering o WHERE o.course_id = c.id) AS offering_count
            FROM course c JOIN college col ON col.id = c.college_id
            """;

    private final JdbcClient jdbc;

    public BaseDataRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private long insertAndReturnId(String sql, Map<String, Object> params) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.sql(sql).params(params).update(keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("未能获取新增记录的主键");
        }
        return key.longValue();
    }

    // ------------------------------------------------------------------ 学期
    public List<AdminDtos.TermRow> listTerms() {
        return jdbc.sql(TERM_SELECT + " ORDER BY t.start_date DESC").query(TERM_MAPPER).list();
    }

    public List<CommonDtos.TermOption> listTermOptions() {
        return jdbc.sql("SELECT id, name, is_current FROM academic_term ORDER BY start_date DESC")
                .query(TERM_OPTION_MAPPER).list();
    }

    public Optional<AdminDtos.TermRow> findTerm(Long id) {
        return jdbc.sql(TERM_SELECT + " WHERE t.id = :id").param("id", id).query(TERM_MAPPER).optional();
    }

    public Optional<Long> findCurrentTermId() {
        return jdbc.sql("SELECT id FROM academic_term WHERE is_current = 1 ORDER BY start_date DESC LIMIT 1")
                .query(Long.class).optional();
    }

    public long insertTerm(String name, LocalDate startDate, LocalDate endDate, boolean current) {
        if (current) {
            jdbc.sql("UPDATE academic_term SET is_current = 0").update();
        }
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("name", name);
        params.put("startDate", startDate);
        params.put("endDate", endDate);
        params.put("current", current);
        return insertAndReturnId("""
                INSERT INTO academic_term (name, start_date, end_date, is_current)
                VALUES (:name, :startDate, :endDate, :current)
                """, params);
    }

    public void updateTerm(Long id, String name, LocalDate startDate, LocalDate endDate, boolean current) {
        if (current) {
            jdbc.sql("UPDATE academic_term SET is_current = 0 WHERE id <> :id").param("id", id).update();
        }
        jdbc.sql("""
                        UPDATE academic_term
                        SET name = :name, start_date = :startDate, end_date = :endDate, is_current = :current
                        WHERE id = :id
                        """)
                .param("name", name).param("startDate", startDate).param("endDate", endDate)
                .param("current", current).param("id", id).update();
    }

    public void deleteTerm(Long id) {
        jdbc.sql("DELETE FROM academic_term WHERE id = :id").param("id", id).update();
    }

    // ------------------------------------------------------------------ 学院
    public List<AdminDtos.CollegeRow> listColleges() {
        return jdbc.sql(COLLEGE_SELECT + " ORDER BY c.id").query(COLLEGE_MAPPER).list();
    }

    public Optional<AdminDtos.CollegeRow> findCollege(Long id) {
        return jdbc.sql(COLLEGE_SELECT + " WHERE c.id = :id").param("id", id).query(COLLEGE_MAPPER).optional();
    }

    public long insertCollege(String code, String name) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("code", code);
        params.put("name", name);
        return insertAndReturnId("INSERT INTO college (code, name) VALUES (:code, :name)", params);
    }

    public void updateCollege(Long id, String code, String name) {
        jdbc.sql("UPDATE college SET code = :code, name = :name WHERE id = :id")
                .param("code", code).param("name", name).param("id", id).update();
    }

    public void deleteCollege(Long id) {
        jdbc.sql("DELETE FROM college WHERE id = :id").param("id", id).update();
    }

    // ------------------------------------------------------------------ 专业
    public List<AdminDtos.MajorRow> listMajors() {
        return jdbc.sql(MAJOR_SELECT + " ORDER BY m.college_id, m.id").query(MAJOR_MAPPER).list();
    }

    public Optional<AdminDtos.MajorRow> findMajor(Long id) {
        return jdbc.sql(MAJOR_SELECT + " WHERE m.id = :id").param("id", id).query(MAJOR_MAPPER).optional();
    }

    public long insertMajor(Long collegeId, String code, String name, int duration) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("collegeId", collegeId);
        params.put("code", code);
        params.put("name", name);
        params.put("duration", duration);
        return insertAndReturnId("""
                INSERT INTO major (college_id, code, name, duration)
                VALUES (:collegeId, :code, :name, :duration)
                """, params);
    }

    public void updateMajor(Long id, Long collegeId, String code, String name, int duration) {
        jdbc.sql("""
                        UPDATE major SET college_id = :collegeId, code = :code, name = :name, duration = :duration
                        WHERE id = :id
                        """)
                .param("collegeId", collegeId).param("code", code).param("name", name)
                .param("duration", duration).param("id", id).update();
    }

    public void deleteMajor(Long id) {
        jdbc.sql("DELETE FROM major WHERE id = :id").param("id", id).update();
    }

    // ------------------------------------------------------------------ 班级
    public List<AdminDtos.ClassRow> listClasses() {
        return jdbc.sql(CLASS_SELECT + " ORDER BY cg.id").query(CLASS_MAPPER).list();
    }

    public Optional<AdminDtos.ClassRow> findClass(Long id) {
        return jdbc.sql(CLASS_SELECT + " WHERE cg.id = :id").param("id", id).query(CLASS_MAPPER).optional();
    }

    public long insertClass(Long majorId, String name, int gradeYear, String counselor) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("majorId", majorId);
        params.put("name", name);
        params.put("gradeYear", gradeYear);
        params.put("counselor", counselor);
        return insertAndReturnId("""
                INSERT INTO class_group (major_id, name, grade_year, counselor)
                VALUES (:majorId, :name, :gradeYear, :counselor)
                """, params);
    }

    public void updateClass(Long id, Long majorId, String name, int gradeYear, String counselor) {
        jdbc.sql("""
                        UPDATE class_group SET major_id = :majorId, name = :name, grade_year = :gradeYear,
                                              counselor = :counselor
                        WHERE id = :id
                        """)
                .param("majorId", majorId).param("name", name).param("gradeYear", gradeYear)
                .param("counselor", counselor).param("id", id).update();
    }

    public void deleteClass(Long id) {
        jdbc.sql("DELETE FROM class_group WHERE id = :id").param("id", id).update();
    }

    public long countOfferingsByClass(Long classId) {
        return jdbc.sql("SELECT COUNT(*) FROM course_offering WHERE class_group_id = :id")
                .param("id", classId).query(Long.class).single();
    }

    // ------------------------------------------------------------------ 学生
    public List<AdminDtos.StudentRow> listStudents(String keyword, Long classId, int limit, int offset) {
        StringBuilder sql = new StringBuilder(STUDENT_SELECT).append(" WHERE 1 = 1");
        Map<String, Object> params = new LinkedHashMap<>();
        appendStudentFilters(sql, params, keyword, classId);
        sql.append(" ORDER BY s.student_no LIMIT :limit OFFSET :offset");
        params.put("limit", limit);
        params.put("offset", offset);
        return jdbc.sql(sql.toString()).params(params).query(STUDENT_MAPPER).list();
    }

    public long countStudents(String keyword, Long classId) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM student s WHERE 1 = 1");
        Map<String, Object> params = new LinkedHashMap<>();
        appendStudentFilters(sql, params, keyword, classId);
        return jdbc.sql(sql.toString()).params(params).query(Long.class).single();
    }

    private void appendStudentFilters(StringBuilder sql, Map<String, Object> params, String keyword, Long classId) {
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (s.student_no LIKE :keyword OR s.name LIKE :keyword)");
            params.put("keyword", "%" + keyword.trim() + "%");
        }
        if (classId != null) {
            sql.append(" AND s.class_id = :classId");
            params.put("classId", classId);
        }
    }

    public Optional<AdminDtos.StudentRow> findStudent(Long id) {
        return jdbc.sql(STUDENT_SELECT + " WHERE s.id = :id").param("id", id).query(STUDENT_MAPPER).optional();
    }

    public long insertStudent(String studentNo, String name, String gender, Long classId, int enrollmentYear,
                              String phone, String email) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("studentNo", studentNo);
        params.put("name", name);
        params.put("gender", gender);
        params.put("classId", classId);
        params.put("enrollmentYear", enrollmentYear);
        params.put("phone", phone);
        params.put("email", email);
        return insertAndReturnId("""
                INSERT INTO student (student_no, name, gender, class_id, enrollment_year, phone, email, status)
                VALUES (:studentNo, :name, :gender, :classId, :enrollmentYear, :phone, :email, 'ACTIVE')
                """, params);
    }

    public void updateStudent(Long id, String studentNo, String name, String gender, Long classId,
                              int enrollmentYear, String phone, String email) {
        jdbc.sql("""
                        UPDATE student
                        SET student_no = :studentNo, name = :name, gender = :gender, class_id = :classId,
                            enrollment_year = :enrollmentYear, phone = :phone, email = :email
                        WHERE id = :id
                        """)
                .param("studentNo", studentNo).param("name", name).param("gender", gender)
                .param("classId", classId).param("enrollmentYear", enrollmentYear).param("phone", phone)
                .param("email", email).param("id", id).update();
    }

    public void deleteStudent(Long id) {
        jdbc.sql("DELETE FROM student WHERE id = :id").param("id", id).update();
    }

    public long countGradesByStudent(Long studentId) {
        return jdbc.sql("SELECT COUNT(*) FROM grade_record WHERE student_id = :id")
                .param("id", studentId).query(Long.class).single();
    }

    // ------------------------------------------------------------------ 教师
    public List<AdminDtos.TeacherRow> listTeachers(String keyword, Long collegeId) {
        StringBuilder sql = new StringBuilder(TEACHER_SELECT).append(" WHERE 1 = 1");
        Map<String, Object> params = new LinkedHashMap<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (t.teacher_no LIKE :keyword OR t.name LIKE :keyword)");
            params.put("keyword", "%" + keyword.trim() + "%");
        }
        if (collegeId != null) {
            sql.append(" AND t.college_id = :collegeId");
            params.put("collegeId", collegeId);
        }
        sql.append(" ORDER BY t.teacher_no");
        return jdbc.sql(sql.toString()).params(params).query(TEACHER_MAPPER).list();
    }

    public Optional<AdminDtos.TeacherRow> findTeacher(Long id) {
        return jdbc.sql(TEACHER_SELECT + " WHERE t.id = :id").param("id", id).query(TEACHER_MAPPER).optional();
    }

    public long insertTeacher(String teacherNo, String name, String gender, String title, Long collegeId,
                              String phone, String email) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("teacherNo", teacherNo);
        params.put("name", name);
        params.put("gender", gender);
        params.put("title", title);
        params.put("collegeId", collegeId);
        params.put("phone", phone);
        params.put("email", email);
        return insertAndReturnId("""
                INSERT INTO teacher (teacher_no, name, gender, title, college_id, phone, email)
                VALUES (:teacherNo, :name, :gender, :title, :collegeId, :phone, :email)
                """, params);
    }

    public void updateTeacher(Long id, String teacherNo, String name, String gender, String title, Long collegeId,
                              String phone, String email) {
        jdbc.sql("""
                        UPDATE teacher
                        SET teacher_no = :teacherNo, name = :name, gender = :gender, title = :title,
                            college_id = :collegeId, phone = :phone, email = :email
                        WHERE id = :id
                        """)
                .param("teacherNo", teacherNo).param("name", name).param("gender", gender)
                .param("title", title).param("collegeId", collegeId).param("phone", phone)
                .param("email", email).param("id", id).update();
    }

    public void deleteTeacher(Long id) {
        jdbc.sql("DELETE FROM teacher WHERE id = :id").param("id", id).update();
    }

    public long countOfferingsByTeacher(Long teacherId) {
        return jdbc.sql("SELECT COUNT(*) FROM course_offering WHERE teacher_id = :id")
                .param("id", teacherId).query(Long.class).single();
    }

    // ------------------------------------------------------------------ 课程
    public List<AdminDtos.CourseRow> listCourses(String keyword, Long collegeId) {
        StringBuilder sql = new StringBuilder(COURSE_SELECT).append(" WHERE 1 = 1");
        Map<String, Object> params = new LinkedHashMap<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (c.code LIKE :keyword OR c.name LIKE :keyword)");
            params.put("keyword", "%" + keyword.trim() + "%");
        }
        if (collegeId != null) {
            sql.append(" AND c.college_id = :collegeId");
            params.put("collegeId", collegeId);
        }
        sql.append(" ORDER BY c.code");
        return jdbc.sql(sql.toString()).params(params).query(COURSE_MAPPER).list();
    }

    public Optional<AdminDtos.CourseRow> findCourse(Long id) {
        return jdbc.sql(COURSE_SELECT + " WHERE c.id = :id").param("id", id).query(COURSE_MAPPER).optional();
    }

    public long insertCourse(String code, String name, Long collegeId, String category, BigDecimal credits,
                             int totalHours) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("code", code);
        params.put("name", name);
        params.put("collegeId", collegeId);
        params.put("category", category);
        params.put("credits", credits);
        params.put("totalHours", totalHours);
        return insertAndReturnId("""
                INSERT INTO course (code, name, college_id, category, credits, total_hours)
                VALUES (:code, :name, :collegeId, :category, :credits, :totalHours)
                """, params);
    }

    public void updateCourse(Long id, String code, String name, Long collegeId, String category,
                             BigDecimal credits, int totalHours) {
        jdbc.sql("""
                        UPDATE course
                        SET code = :code, name = :name, college_id = :collegeId, category = :category,
                            credits = :credits, total_hours = :totalHours
                        WHERE id = :id
                        """)
                .param("code", code).param("name", name).param("collegeId", collegeId)
                .param("category", category).param("credits", credits).param("totalHours", totalHours)
                .param("id", id).update();
    }

    public void deleteCourse(Long id) {
        jdbc.sql("DELETE FROM course WHERE id = :id").param("id", id).update();
    }

    // ------------------------------------------------------------------ 通用存在性校验
    public boolean collegeExists(Long id) {
        return jdbc.sql("SELECT COUNT(*) FROM college WHERE id = :id").param("id", id).query(Long.class).single() > 0;
    }

    public boolean majorExists(Long id) {
        return jdbc.sql("SELECT COUNT(*) FROM major WHERE id = :id").param("id", id).query(Long.class).single() > 0;
    }

    public boolean classExists(Long id) {
        return jdbc.sql("SELECT COUNT(*) FROM class_group WHERE id = :id").param("id", id).query(Long.class).single() > 0;
    }

    public boolean studentExists(Long id) {
        return jdbc.sql("SELECT COUNT(*) FROM student WHERE id = :id").param("id", id).query(Long.class).single() > 0;
    }

    public boolean teacherExists(Long id) {
        return jdbc.sql("SELECT COUNT(*) FROM teacher WHERE id = :id").param("id", id).query(Long.class).single() > 0;
    }

    public boolean courseExists(Long id) {
        return jdbc.sql("SELECT COUNT(*) FROM course WHERE id = :id").param("id", id).query(Long.class).single() > 0;
    }

    public boolean termExists(Long id) {
        return jdbc.sql("SELECT COUNT(*) FROM academic_term WHERE id = :id").param("id", id).query(Long.class).single() > 0;
    }
}
