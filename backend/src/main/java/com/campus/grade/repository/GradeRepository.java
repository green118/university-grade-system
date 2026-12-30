package com.campus.grade.repository;

import com.campus.grade.domain.ExamStatus;
import com.campus.grade.domain.GradeStatus;
import com.campus.grade.dto.TeacherDtos;
import org.springframework.jdbc.core.JdbcClient;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class GradeRepository {

    public record GradeLock(Long id, Long offeringId, Long studentId, GradeStatus status) {
    }

    private static final String GRADE_SELECT = """
            SELECT gr.id, gr.offering_id, gr.student_id, s.student_no, s.name AS student_name,
                   cg.name AS class_name, gr.usual_score, gr.midterm_score, gr.final_score, gr.total_score,
                   gr.grade_point, gr.letter_grade, gr.exam_status, gr.status, gr.submitted_at,
                   gr.published_at, gr.updated_at
            FROM grade_record gr
            JOIN student s ON s.id = gr.student_id
            JOIN class_group cg ON cg.id = s.class_id
            """;

    private static final RowMapper<TeacherDtos.GradeRow> GRADE_MAPPER = (rs, rowNum) -> new TeacherDtos.GradeRow(
            rs.getLong("id"), rs.getLong("offering_id"), rs.getLong("student_id"),
            rs.getString("student_no"), rs.getString("student_name"), rs.getString("class_name"),
            JdbcRows.nullableDecimal(rs, "usual_score"), JdbcRows.nullableDecimal(rs, "midterm_score"),
            JdbcRows.nullableDecimal(rs, "final_score"), JdbcRows.nullableDecimal(rs, "total_score"),
            JdbcRows.nullableDecimal(rs, "grade_point"), rs.getString("letter_grade"),
            ExamStatus.valueOf(rs.getString("exam_status")), GradeStatus.valueOf(rs.getString("status")),
            JdbcRows.nullableDateTime(rs, "submitted_at"), JdbcRows.nullableDateTime(rs, "published_at"),
            JdbcRows.nullableDateTime(rs, "updated_at"));

    private static final RowMapper<GradeLock> LOCK_MAPPER = (rs, rowNum) -> new GradeLock(
            rs.getLong("id"), rs.getLong("offering_id"), rs.getLong("student_id"),
            GradeStatus.valueOf(rs.getString("status")));

    private final JdbcClient jdbc;

    public GradeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<TeacherDtos.GradeRow> findByOffering(Long offeringId) {
        return jdbc.sql(GRADE_SELECT + " WHERE gr.offering_id = :offeringId ORDER BY s.student_no")
                .param("offeringId", offeringId).query(GRADE_MAPPER).list();
    }

    public Optional<TeacherDtos.GradeRow> findById(Long id) {
        return jdbc.sql(GRADE_SELECT + " WHERE gr.id = :id").param("id", id).query(GRADE_MAPPER).optional();
    }

    public Optional<GradeLock> lockById(Long gradeId) {
        return jdbc.sql("""
                        SELECT id, offering_id, student_id, status
                        FROM grade_record WHERE id = :id FOR UPDATE
                        """)
                .param("id", gradeId).query(LOCK_MAPPER).optional();
    }

    public int updateDraftGrade(Long gradeId, BigDecimal usual, BigDecimal midterm, BigDecimal finalScore,
                                BigDecimal total, BigDecimal gradePoint, String letterGrade, ExamStatus examStatus,
                                LocalDateTime updatedAt) {
        return jdbc.sql("""
                        UPDATE grade_record
                        SET usual_score = :usual, midterm_score = :midterm, final_score = :finalScore,
                            total_score = :total, grade_point = :gradePoint, letter_grade = :letterGrade,
                            exam_status = :examStatus, updated_at = :updatedAt
                        WHERE id = :gradeId AND status = 'DRAFT'
                        """)
                .param("usual", usual).param("midterm", midterm).param("finalScore", finalScore)
                .param("total", total).param("gradePoint", gradePoint).param("letterGrade", letterGrade)
                .param("examStatus", examStatus.name()).param("updatedAt", updatedAt).param("gradeId", gradeId)
                .update();
    }

    public long countByStatus(Long offeringId, GradeStatus status) {
        return jdbc.sql("""
                        SELECT COUNT(*) FROM grade_record
                        WHERE offering_id = :offeringId AND status = :status
                        """)
                .param("offeringId", offeringId).param("status", status.name()).query(Long.class).single();
    }

    public long countWithEnteredScores(Long offeringId) {
        return jdbc.sql("""
                        SELECT COUNT(*) FROM grade_record
                        WHERE offering_id = :offeringId
                          AND (usual_score IS NOT NULL OR midterm_score IS NOT NULL OR final_score IS NOT NULL
                               OR total_score IS NOT NULL OR exam_status <> 'NORMAL')
                        """)
                .param("offeringId", offeringId).query(Long.class).single();
    }

    public int submitDraftGrades(Long offeringId, LocalDateTime submittedAt) {
        return jdbc.sql("""
                        UPDATE grade_record
                        SET status = 'SUBMITTED', submitted_at = :submittedAt, published_at = NULL, updated_at = :submittedAt
                        WHERE offering_id = :offeringId AND status = 'DRAFT'
                        """)
                .param("submittedAt", submittedAt).param("offeringId", offeringId).update();
    }

    public int publishSubmittedGrades(Long offeringId, LocalDateTime publishedAt) {
        return jdbc.sql("""
                        UPDATE grade_record
                        SET status = 'PUBLISHED', published_at = :publishedAt, updated_at = :publishedAt
                        WHERE offering_id = :offeringId AND status = 'SUBMITTED'
                        """)
                .param("publishedAt", publishedAt).param("offeringId", offeringId).update();
    }

    public int rejectSubmittedGrades(Long offeringId, LocalDateTime updatedAt) {
        return jdbc.sql("""
                        UPDATE grade_record
                        SET status = 'DRAFT', submitted_at = NULL, published_at = NULL, updated_at = :updatedAt
                        WHERE offering_id = :offeringId AND status = 'SUBMITTED'
                        """)
                .param("updatedAt", updatedAt).param("offeringId", offeringId).update();
    }

    public int revertPublishedToDraft(Long gradeId, LocalDateTime updatedAt) {
        return jdbc.sql("""
                        UPDATE grade_record
                        SET status = 'DRAFT', submitted_at = NULL, published_at = NULL, updated_at = :updatedAt
                        WHERE id = :gradeId AND status = 'PUBLISHED'
                        """)
                .param("updatedAt", updatedAt).param("gradeId", gradeId).update();
    }
}
