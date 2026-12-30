package com.campus.grade.repository;

import com.campus.grade.dto.CommonDtos;
import org.springframework.jdbc.core.JdbcClient;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public class AuditRepository {

    private static final RowMapper<CommonDtos.AuditLogRow> LOG_MAPPER = (rs, rowNum) -> new CommonDtos.AuditLogRow(
            rs.getLong("id"), rs.getString("action"), rs.getString("detail"),
            rs.getString("operator_name"), JdbcRows.nullableDateTime(rs, "created_at"));

    private final JdbcClient jdbc;

    public AuditRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void add(Long offeringId, Long operatorId, String action, String detail, LocalDateTime createdAt) {
        jdbc.sql("""
                        INSERT INTO grade_audit_log (offering_id, operator_id, action, detail, created_at)
                        VALUES (:offeringId, :operatorId, :action, :detail, :createdAt)
                        """)
                .param("offeringId", offeringId).param("operatorId", operatorId)
                .param("action", action).param("detail", detail).param("createdAt", createdAt).update();
    }

    public List<CommonDtos.AuditLogRow> listByOffering(Long offeringId) {
        return jdbc.sql("""
                        SELECT l.id, l.action, l.detail, COALESCE(u.display_name, '系统') AS operator_name, l.created_at
                        FROM grade_audit_log l
                        LEFT JOIN sys_user u ON u.id = l.operator_id
                        WHERE l.offering_id = :offeringId
                        ORDER BY l.created_at DESC, l.id DESC
                        """)
                .param("offeringId", offeringId).query(LOG_MAPPER).list();
    }
}
