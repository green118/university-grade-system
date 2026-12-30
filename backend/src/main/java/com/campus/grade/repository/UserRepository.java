package com.campus.grade.repository;

import com.campus.grade.domain.Role;
import com.campus.grade.dto.AdminDtos;
import com.campus.grade.security.AuthUser;
import org.springframework.jdbc.core.JdbcClient;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class UserRepository {

    public record UserAccount(Long id, String username, String passwordHash, String displayName, Role role, Long refId,
                              boolean enabled, java.time.LocalDateTime createdAt) {
        public AuthUser toAuthUser() {
            return new AuthUser(id, username, displayName, role, refId);
        }
    }

    private static final RowMapper<UserAccount> ACCOUNT_MAPPER = (rs, rowNum) -> new UserAccount(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("password_hash"),
            rs.getString("display_name"),
            Role.valueOf(rs.getString("role")),
            JdbcRows.nullableLong(rs, "ref_id"),
            rs.getBoolean("enabled"),
            JdbcRows.nullableDateTime(rs, "created_at")
    );

    private static final RowMapper<AdminDtos.UserRow> USER_ROW_MAPPER = (rs, rowNum) -> new AdminDtos.UserRow(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("display_name"),
            Role.valueOf(rs.getString("role")),
            JdbcRows.nullableLong(rs, "ref_id"),
            rs.getBoolean("enabled"),
            rs.getString("linked_name"),
            JdbcRows.nullableDateTime(rs, "created_at")
    );

    private final JdbcClient jdbc;

    public UserRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UserAccount> findByUsername(String username) {
        return jdbc.sql("""
                        SELECT id, username, password_hash, display_name, role, ref_id, enabled, created_at
                        FROM sys_user WHERE username = :username
                        """)
                .param("username", username)
                .query(ACCOUNT_MAPPER)
                .optional();
    }

    public Optional<UserAccount> findById(Long id) {
        return jdbc.sql("""
                        SELECT id, username, password_hash, display_name, role, ref_id, enabled, created_at
                        FROM sys_user WHERE id = :id
                        """)
                .param("id", id)
                .query(ACCOUNT_MAPPER)
                .optional();
    }

    public List<AdminDtos.UserRow> list(String role, String keyword) {
        StringBuilder sql = new StringBuilder("""
                SELECT u.id, u.username, u.display_name, u.role, u.ref_id, u.enabled, u.created_at,
                       CASE u.role
                           WHEN 'TEACHER' THEN t.name
                           WHEN 'STUDENT' THEN s.name
                           ELSE NULL
                       END AS linked_name
                FROM sys_user u
                LEFT JOIN teacher t ON u.role = 'TEACHER' AND t.id = u.ref_id
                LEFT JOIN student s ON u.role = 'STUDENT' AND s.id = u.ref_id
                WHERE 1 = 1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        if (role != null && !role.isBlank()) {
            sql.append(" AND u.role = :role");
            params.put("role", role);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.username LIKE :keyword OR u.display_name LIKE :keyword OR t.name LIKE :keyword OR s.name LIKE :keyword)");
            params.put("keyword", "%" + keyword.trim() + "%");
        }
        sql.append(" ORDER BY FIELD(u.role, 'ADMIN', 'TEACHER', 'STUDENT'), u.id");
        return jdbc.sql(sql.toString()).params(params).query(USER_ROW_MAPPER).list();
    }

    public Optional<AdminDtos.UserRow> findRowById(Long id) {
        String sql = """
                SELECT u.id, u.username, u.display_name, u.role, u.ref_id, u.enabled, u.created_at,
                       CASE u.role
                           WHEN 'TEACHER' THEN t.name
                           WHEN 'STUDENT' THEN s.name
                           ELSE NULL
                       END AS linked_name
                FROM sys_user u
                LEFT JOIN teacher t ON u.role = 'TEACHER' AND t.id = u.ref_id
                LEFT JOIN student s ON u.role = 'STUDENT' AND s.id = u.ref_id
                WHERE u.id = :id
                """;
        return jdbc.sql(sql).param("id", id).query(USER_ROW_MAPPER).optional();
    }

    public boolean existsUsername(String username) {
        long count = jdbc.sql("SELECT COUNT(*) FROM sys_user WHERE username = :username")
                .param("username", username).query(Long.class).single();
        return count > 0;
    }

    public Optional<Long> findRoleRefConflict(Role role, Long refId, Long excludeId) {
        if (role == Role.ADMIN || refId == null) {
            return Optional.empty();
        }
        return jdbc.sql("""
                        SELECT id FROM sys_user
                        WHERE role = :role AND ref_id = :refId AND id <> :excludeId
                        LIMIT 1
                        """)
                .param("role", role.name())
                .param("refId", refId)
                .param("excludeId", excludeId == null ? 0L : excludeId)
                .query(Long.class)
                .optional();
    }

    public long insert(String username, String passwordHash, String displayName, Role role, Long refId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO sys_user (username, password_hash, display_name, role, ref_id, enabled)
                        VALUES (:username, :passwordHash, :displayName, :role, :refId, 1)
                        """)
                .param("username", username)
                .param("passwordHash", passwordHash)
                .param("displayName", displayName)
                .param("role", role.name())
                .param("refId", refId)
                .update(keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("未能获取新账号的主键");
        }
        return key.longValue();
    }

    public void update(Long id, String displayName, Role role, Long refId, boolean enabled) {
        jdbc.sql("""
                        UPDATE sys_user
                        SET display_name = :displayName, role = :role, ref_id = :refId, enabled = :enabled
                        WHERE id = :id
                        """)
                .param("displayName", displayName)
                .param("role", role.name())
                .param("refId", refId)
                .param("enabled", enabled)
                .param("id", id)
                .update();
    }

    public void updatePassword(Long id, String passwordHash) {
        jdbc.sql("UPDATE sys_user SET password_hash = :passwordHash WHERE id = :id")
                .param("passwordHash", passwordHash)
                .param("id", id)
                .update();
    }
}
