package com.campus.grade.repository;

import com.campus.grade.domain.CourseCategory;
import com.campus.grade.domain.OfferingState;
import com.campus.grade.dto.AdminDtos;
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
public class OfferingRepository {

    private static final String OFFERING_SELECT = """
            SELECT o.id, o.term_id, t.name AS term_name, o.course_id, c.code AS course_code, c.name AS course_name,
                   c.category, c.credits, o.teacher_id, te.name AS teacher_name, o.class_group_id,
                   cg.name AS class_name, m.name AS major_name, o.classroom, o.schedule_info,
                   o.usual_weight, o.midterm_weight, o.final_weight,
                   (SELECT COUNT(*) FROM grade_record gr WHERE gr.offering_id = o.id) AS total_students,
                   (SELECT COUNT(*) FROM grade_record gr WHERE gr.offering_id = o.id AND gr.status = 'DRAFT') AS draft_count,
                   (SELECT COUNT(*) FROM grade_record gr WHERE gr.offering_id = o.id AND gr.status = 'SUBMITTED') AS submitted_count,
                   (SELECT COUNT(*) FROM grade_record gr WHERE gr.offering_id = o.id AND gr.status = 'PUBLISHED') AS published_count,
                   o.review_remark, o.reviewed_at, o.updated_at
            FROM course_offering o
            JOIN academic_term t ON t.id = o.term_id
            JOIN course c ON c.id = o.course_id
            JOIN teacher te ON te.id = o.teacher_id
            JOIN class_group cg ON cg.id = o.class_group_id
            JOIN major m ON m.id = cg.major_id
            """;

    private static final RowMapper<AdminDtos.OfferingRow> OFFERING_MAPPER = (rs, rowNum) -> {
        int total = rs.getInt("total_students");
        int draft = rs.getInt("draft_count");
        int submitted = rs.getInt("submitted_count");
        int published = rs.getInt("published_count");
        OfferingState state;
        if (submitted > 0) {
            state = OfferingState.SUBMITTED;
        } else if (draft > 0 && published > 0) {
            state = OfferingState.REOPENED;
        } else if (draft > 0) {
            state = OfferingState.DRAFT;
        } else if (published > 0) {
            state = OfferingState.PUBLISHED;
        } else {
            state = OfferingState.EMPTY;
        }
        return new AdminDtos.OfferingRow(
                rs.getLong("id"), rs.getLong("term_id"), rs.getString("term_name"),
                rs.getLong("course_id"), rs.getString("course_code"), rs.getString("course_name"),
                CourseCategory.valueOf(rs.getString("category")), rs.getBigDecimal("credits"),
                rs.getLong("teacher_id"), rs.getString("teacher_name"), rs.getLong("class_group_id"),
                rs.getString("class_name"), rs.getString("major_name"), rs.getString("classroom"),
                rs.getString("schedule_info"), rs.getInt("usual_weight"), rs.getInt("midterm_weight"),
                rs.getInt("final_weight"), total, draft, submitted, published, state,
                rs.getString("review_remark"), JdbcRows.nullableDateTime(rs, "reviewed_at"),
                JdbcRows.nullableDateTime(rs, "updated_at"));
    };

    private final JdbcClient jdbc;

    public OfferingRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<AdminDtos.OfferingRow> list(Long termId, Long teacherId, Long classId, String keyword) {
        StringBuilder sql = new StringBuilder(OFFERING_SELECT).append(" WHERE 1 = 1");
        Map<String, Object> params = new LinkedHashMap<>();
        if (termId != null) {
            sql.append(" AND o.term_id = :termId");
            params.put("termId", termId);
        }
        if (teacherId != null) {
            sql.append(" AND o.teacher_id = :teacherId");
            params.put("teacherId", teacherId);
        }
        if (classId != null) {
            sql.append(" AND o.class_group_id = :classId");
            params.put("classId", classId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (c.code LIKE :keyword OR c.name LIKE :keyword OR te.name LIKE :keyword OR cg.name LIKE :keyword)");
            params.put("keyword", "%" + keyword.trim() + "%");
        }
        sql.append(" ORDER BY t.start_date DESC, c.code, cg.name");
        return jdbc.sql(sql.toString()).params(params).query(OFFERING_MAPPER).list();
    }

    public Optional<AdminDtos.OfferingRow> findById(Long id) {
        return jdbc.sql(OFFERING_SELECT + " WHERE o.id = :id")
                .param("id", id).query(OFFERING_MAPPER).optional();
    }

    public long insert(Long termId, Long courseId, Long teacherId, Long classGroupId, String classroom,
                       String scheduleInfo, int usualWeight, int midtermWeight, int finalWeight) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO course_offering
                            (term_id, course_id, teacher_id, class_group_id, classroom, schedule_info,
                             usual_weight, midterm_weight, final_weight)
                        VALUES (:termId, :courseId, :teacherId, :classGroupId, :classroom, :scheduleInfo,
                                :usualWeight, :midtermWeight, :finalWeight)
                        """)
                .param("termId", termId).param("courseId", courseId).param("teacherId", teacherId)
                .param("classGroupId", classGroupId).param("classroom", classroom).param("scheduleInfo", scheduleInfo)
                .param("usualWeight", usualWeight).param("midtermWeight", midtermWeight).param("finalWeight", finalWeight)
                .update(keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("未能获取新教学班的主键");
        }
        return key.longValue();
    }

    public int initializeGrades(Long offeringId, Long classGroupId) {
        return jdbc.sql("""
                        INSERT INTO grade_record (offering_id, student_id)
                        SELECT :offeringId, s.id
                        FROM student s
                        WHERE s.class_id = :classGroupId AND s.status = 'ACTIVE'
                        """)
                .param("offeringId", offeringId)
                .param("classGroupId", classGroupId)
                .update();
    }

    public void update(Long id, Long termId, Long courseId, Long teacherId, Long classGroupId, String classroom,
                       String scheduleInfo, int usualWeight, int midtermWeight, int finalWeight) {
        jdbc.sql("""
                        UPDATE course_offering
                        SET term_id = :termId, course_id = :courseId, teacher_id = :teacherId,
                            class_group_id = :classGroupId, classroom = :classroom, schedule_info = :scheduleInfo,
                            usual_weight = :usualWeight, midterm_weight = :midtermWeight, final_weight = :finalWeight,
                            review_remark = NULL, reviewed_at = NULL
                        WHERE id = :id
                        """)
                .param("termId", termId).param("courseId", courseId).param("teacherId", teacherId)
                .param("classGroupId", classGroupId).param("classroom", classroom).param("scheduleInfo", scheduleInfo)
                .param("usualWeight", usualWeight).param("midtermWeight", midtermWeight).param("finalWeight", finalWeight)
                .param("id", id).update();
    }

    public void delete(Long id) {
        jdbc.sql("DELETE FROM course_offering WHERE id = :id").param("id", id).update();
    }

    public void deleteAllGrades(Long offeringId) {
        jdbc.sql("DELETE FROM grade_record WHERE offering_id = :id").param("id", offeringId).update();
    }

    public boolean lockById(Long id) {
        Optional<Long> value = jdbc.sql("SELECT id FROM course_offering WHERE id = :id FOR UPDATE")
                .param("id", id).query(Long.class).optional();
        return value.isPresent();
    }

    public boolean existsDuplicate(Long termId, Long courseId, Long classGroupId, Long excludeId) {
        long count = jdbc.sql("""
                        SELECT COUNT(*) FROM course_offering
                        WHERE term_id = :termId AND course_id = :courseId AND class_group_id = :classGroupId
                          AND id <> :excludeId
                        """)
                .param("termId", termId).param("courseId", courseId).param("classGroupId", classGroupId)
                .param("excludeId", excludeId == null ? 0L : excludeId).query(Long.class).single();
        return count > 0;
    }

    public void markPublished(Long id, String remark, LocalDateTime reviewedAt) {
        jdbc.sql("""
                        UPDATE course_offering
                        SET review_remark = :remark, reviewed_at = :reviewedAt, updated_at = :reviewedAt
                        WHERE id = :id
                        """)
                .param("remark", remark).param("reviewedAt", reviewedAt).param("id", id).update();
    }

    public void markRejected(Long id, String remark, LocalDateTime reviewedAt) {
        jdbc.sql("""
                        UPDATE course_offering
                        SET review_remark = :remark, reviewed_at = :reviewedAt, updated_at = :reviewedAt
                        WHERE id = :id
                        """)
                .param("remark", remark).param("reviewedAt", reviewedAt).param("id", id).update();
    }

    public void touch(Long id, LocalDateTime updatedAt) {
        jdbc.sql("UPDATE course_offering SET updated_at = :updatedAt WHERE id = :id")
                .param("updatedAt", updatedAt).param("id", id).update();
    }

    public void clearReview(Long id, LocalDateTime updatedAt) {
        jdbc.sql("""
                        UPDATE course_offering
                        SET review_remark = NULL, reviewed_at = NULL, updated_at = :updatedAt
                        WHERE id = :id
                        """)
                .param("updatedAt", updatedAt).param("id", id).update();
    }

    public long countPendingAppealsByTeacher(Long teacherId) {
        return jdbc.sql("""
                        SELECT COUNT(*)
                        FROM grade_appeal a
                        JOIN grade_record gr ON gr.id = a.grade_id
                        JOIN course_offering o ON o.id = gr.offering_id
                        WHERE a.status = 'PENDING' AND o.teacher_id = :teacherId
                        """)
                .param("teacherId", teacherId).query(Long.class).single();
    }
}
