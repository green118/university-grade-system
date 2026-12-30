package com.campus.grade.repository;

import com.campus.grade.domain.AppealStatus;
import com.campus.grade.dto.StudentDtos;
import org.springframework.jdbc.core.JdbcClient;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class AppealRepository {

    public record AppealLock(Long id, Long gradeId, Long studentId, AppealStatus status) {
    }

    private static final String APPEAL_SELECT = """
            SELECT a.id, a.grade_id, gr.offering_id, t.name AS term_name, c.code AS course_code,
                   c.name AS course_name, s.student_no, s.name AS student_name, cg.name AS class_name,
                   gr.total_score, a.reason, a.status, a.reply, u.display_name AS handled_by_name,
                   gr.status AS grade_status, a.created_at, a.handled_at
            FROM grade_appeal a
            JOIN grade_record gr ON gr.id = a.grade_id
            JOIN course_offering o ON o.id = gr.offering_id
            JOIN academic_term t ON t.id = o.term_id
            JOIN course c ON c.id = o.course_id
            JOIN student s ON s.id = a.student_id
            JOIN class_group cg ON cg.id = s.class_id
            LEFT JOIN sys_user u ON u.id = a.handled_by
            """;

    private static final RowMapper<StudentDtos.AppealRow> APPEAL_MAPPER = (rs, rowNum) -> new StudentDtos.AppealRow(
            rs.getLong("id"), rs.getLong("grade_id"), rs.getLong("offering_id"),
            rs.getString("term_name"), rs.getString("course_code"), rs.getString("course_name"),
            rs.getString("student_no"), rs.getString("student_name"), rs.getString("class_name"),
            JdbcRows.nullableDecimal(rs, "total_score"), rs.getString("reason"),
            AppealStatus.valueOf(rs.getString("status")), rs.getString("reply"),
            rs.getString("handled_by_name"), GradeStatus.valueOf(rs.getString("grade_status")),
            JdbcRows.nullableDateTime(rs, "created_at"),
            JdbcRows.nullableDateTime(rs, "handled_at"));

    private static final RowMapper<AppealLock> LOCK_MAPPER = (rs, rowNum) -> new AppealLock(
            rs.getLong("id"), rs.getLong("grade_id"), rs.getLong("student_id"),
            AppealStatus.valueOf(rs.getString("status")));

    private final JdbcClient jdbc;

    public AppealRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<StudentDtos.AppealRow> list(String status, Long studentId, Long teacherId) {
        StringBuilder sql = new StringBuilder(APPEAL_SELECT).append(" WHERE 1 = 1");
        Map<String, Object> params = new LinkedHashMap<>();
        if (status != null && !status.isBlank()) {
            sql.append(" AND a.status = :status");
            params.put("status", status);
        }
        if (studentId != null) {
            sql.append(" AND a.student_id = :studentId");
            params.put("studentId", studentId);
        }
        if (teacherId != null) {
            sql.append(" AND o.teacher_id = :teacherId");
            params.put("teacherId", teacherId);
        }
        sql.append(" ORDER BY CASE a.status WHEN 'PENDING' THEN 0 ELSE 1 END, a.created_at DESC, a.id DESC");
        return jdbc.sql(sql.toString()).params(params).query(APPEAL_MAPPER).list();
    }

    public Optional<StudentDtos.AppealRow> findRowById(Long id) {
        return jdbc.sql(APPEAL_SELECT + " WHERE a.id = :id").param("id", id).query(APPEAL_MAPPER).optional();
    }

    public Optional<AppealLock> lockById(Long id) {
        return jdbc.sql("""
                        SELECT id, grade_id, student_id, status
                        FROM grade_appeal WHERE id = :id FOR UPDATE
                        """)
                .param("id", id).query(LOCK_MAPPER).optional();
    }

    public boolean existsActiveForGrade(Long gradeId) {
        long count = jdbc.sql("""
                        SELECT COUNT(*) FROM grade_appeal
                        WHERE grade_id = :gradeId AND status = 'PENDING'
                        """)
                .param("gradeId", gradeId).query(Long.class).single();
        return count > 0;
    }

    public long insert(Long gradeId, Long studentId, String reason, LocalDateTime createdAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO grade_appeal (grade_id, student_id, reason, status, created_at)
                        VALUES (:gradeId, :studentId, :reason, 'PENDING', :createdAt)
                        """)
                .param("gradeId", gradeId).param("studentId", studentId).param("reason", reason)
                .param("createdAt", createdAt).update(keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("未能获取复查申请的主键");
        }
        return key.longValue();
    }

    public int updateHandled(Long id, AppealStatus status, String reply, Long handledBy, LocalDateTime handledAt) {
        return jdbc.sql("""
                        UPDATE grade_appeal
                        SET status = :status, reply = :reply, handled_by = :handledBy, handled_at = :handledAt
                        WHERE id = :id AND status = 'PENDING'
                        """)
                .param("status", status.name()).param("reply", reply).param("handledBy", handledBy)
                .param("handledAt", handledAt).param("id", id).update();
    }

    public long countPendingByStudent(Long studentId) {
        return jdbc.sql("""
                        SELECT COUNT(*) FROM grade_appeal
                        WHERE student_id = :studentId AND status = 'PENDING'
                        """)
                .param("studentId", studentId).query(Long.class).single();
    }

    public long countPending() {
        return jdbc.sql("SELECT COUNT(*) FROM grade_appeal WHERE status = 'PENDING'").query(Long.class).single();
    }
}
