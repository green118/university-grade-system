package com.campus.grade.repository;

import com.campus.grade.domain.CourseCategory;
import com.campus.grade.domain.ExamStatus;
import com.campus.grade.domain.GradeStatus;
import com.campus.grade.dto.StudentDtos;
import org.springframework.jdbc.core.JdbcClient;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class StatisticsRepository {

    public record TermInfo(Long id, String name, LocalDate startDate, LocalDate endDate) {
    }

    public record GradeFact(
            Long termId, Long offeringId, String courseCode, String courseName, String teacherName,
            String className, Long majorId, String majorName, BigDecimal totalScore
    ) {
    }

    private static final RowMapper<StudentDtos.StudentProfile> PROFILE_MAPPER =
            (rs, rowNum) -> new StudentDtos.StudentProfile(
                    rs.getLong("id"), rs.getString("student_no"), rs.getString("name"), rs.getString("gender"),
                    rs.getString("class_name"), rs.getString("major_name"), rs.getString("college_name"),
                    rs.getInt("enrollment_year"), rs.getString("phone"), rs.getString("email"));

    private static final RowMapper<StudentDtos.StudentGradeRow> STUDENT_GRADE_MAPPER =
            (rs, rowNum) -> new StudentDtos.StudentGradeRow(
                    rs.getLong("grade_id"), rs.getLong("offering_id"), rs.getLong("term_id"),
                    rs.getString("term_name"), rs.getString("course_code"), rs.getString("course_name"),
                    CourseCategory.valueOf(rs.getString("category")), rs.getBigDecimal("credits"),
                    rs.getString("teacher_name"), rs.getInt("usual_weight"), rs.getInt("midterm_weight"),
                    rs.getInt("final_weight"), JdbcRows.nullableDecimal(rs, "usual_score"),
                    JdbcRows.nullableDecimal(rs, "midterm_score"), JdbcRows.nullableDecimal(rs, "final_score"),
                    JdbcRows.nullableDecimal(rs, "total_score"), JdbcRows.nullableDecimal(rs, "grade_point"),
                    rs.getString("letter_grade"), ExamStatus.valueOf(rs.getString("exam_status")),
                    GradeStatus.valueOf(rs.getString("status")), JdbcRows.nullableDateTime(rs, "published_at"));

    private static final RowMapper<TermInfo> TERM_INFO_MAPPER = (rs, rowNum) -> new TermInfo(
            rs.getLong("id"), rs.getString("name"),
            JdbcRows.nullableDate(rs, "start_date"), JdbcRows.nullableDate(rs, "end_date"));

    private static final RowMapper<GradeFact> FACT_MAPPER = (rs, rowNum) -> new GradeFact(
            rs.getLong("term_id"), rs.getLong("offering_id"), rs.getString("course_code"),
            rs.getString("course_name"), rs.getString("teacher_name"), rs.getString("class_name"),
            rs.getLong("major_id"), rs.getString("major_name"), JdbcRows.nullableDecimal(rs, "total_score"));

    private static final String STUDENT_GRADE_SELECT = """
            SELECT gr.id AS grade_id, gr.offering_id, t.id AS term_id, t.name AS term_name,
                   c.code AS course_code, c.name AS course_name, c.category, c.credits,
                   te.name AS teacher_name, o.usual_weight, o.midterm_weight, o.final_weight,
                   gr.usual_score, gr.midterm_score, gr.final_score, gr.total_score, gr.grade_point,
                   gr.letter_grade, gr.exam_status, gr.status, gr.published_at
            FROM grade_record gr
            JOIN course_offering o ON o.id = gr.offering_id
            JOIN academic_term t ON t.id = o.term_id
            JOIN course c ON c.id = o.course_id
            JOIN teacher te ON te.id = o.teacher_id
            WHERE gr.student_id = :studentId AND gr.status = 'PUBLISHED'
            """;

    private final JdbcClient jdbc;

    public StatisticsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<StudentDtos.StudentProfile> findStudentProfile(Long studentId) {
        return jdbc.sql("""
                        SELECT s.id, s.student_no, s.name, s.gender, cg.name AS class_name,
                               m.name AS major_name, col.name AS college_name, s.enrollment_year, s.phone, s.email
                        FROM student s
                        JOIN class_group cg ON cg.id = s.class_id
                        JOIN major m ON m.id = cg.major_id
                        JOIN college col ON col.id = m.college_id
                        WHERE s.id = :studentId
                        """)
                .param("studentId", studentId).query(PROFILE_MAPPER).optional();
    }

    public List<StudentDtos.StudentGradeRow> findPublishedGradesByStudent(Long studentId, Long termId) {
        StringBuilder sql = new StringBuilder(STUDENT_GRADE_SELECT);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("studentId", studentId);
        if (termId != null) {
            sql.append(" AND o.term_id = :termId");
            params.put("termId", termId);
        }
        sql.append(" ORDER BY t.start_date DESC, c.code");
        return jdbc.sql(sql.toString()).params(params).query(STUDENT_GRADE_MAPPER).list();
    }

    public List<TermInfo> listTermInfos() {
        return jdbc.sql("SELECT id, name, start_date, end_date FROM academic_term ORDER BY start_date")
                .query(TERM_INFO_MAPPER).list();
    }

    public Optional<TermInfo> findTermInfo(Long termId) {
        return jdbc.sql("SELECT id, name, start_date, end_date FROM academic_term WHERE id = :id")
                .param("id", termId).query(TERM_INFO_MAPPER).optional();
    }

    public List<GradeFact> findPublishedGradeFacts(Long termId) {
        StringBuilder sql = new StringBuilder("""
                SELECT o.term_id, o.id AS offering_id, c.code AS course_code, c.name AS course_name,
                       te.name AS teacher_name, cg.name AS class_name, m.id AS major_id, m.name AS major_name,
                       gr.total_score
                FROM grade_record gr
                JOIN course_offering o ON o.id = gr.offering_id
                JOIN course c ON c.id = o.course_id
                JOIN teacher te ON te.id = o.teacher_id
                JOIN class_group cg ON cg.id = o.class_group_id
                JOIN major m ON m.id = cg.major_id
                WHERE gr.status = 'PUBLISHED'
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        if (termId != null) {
            sql.append(" AND o.term_id = :termId");
            params.put("termId", termId);
        }
        return jdbc.sql(sql.toString()).params(params).query(FACT_MAPPER).list();
    }

    public long countStudents() {
        return jdbc.sql("SELECT COUNT(*) FROM student").query(Long.class).single();
    }

    public long countTeachers() {
        return jdbc.sql("SELECT COUNT(*) FROM teacher").query(Long.class).single();
    }

    public long countCourses() {
        return jdbc.sql("SELECT COUNT(*) FROM course").query(Long.class).single();
    }

    public long countClasses() {
        return jdbc.sql("SELECT COUNT(*) FROM class_group").query(Long.class).single();
    }

    public long countOfferings() {
        return jdbc.sql("SELECT COUNT(*) FROM course_offering").query(Long.class).single();
    }

    public long countSubmittedOfferings() {
        return jdbc.sql("""
                        SELECT COUNT(*) FROM course_offering o
                        WHERE EXISTS (SELECT 1 FROM grade_record gr
                                      WHERE gr.offering_id = o.id AND gr.status = 'SUBMITTED')
                        """)
                .query(Long.class).single();
    }

    public long countPublishedGrades() {
        return jdbc.sql("SELECT COUNT(*) FROM grade_record WHERE status = 'PUBLISHED'")
                .query(Long.class).single();
    }
}
