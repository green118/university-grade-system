package com.campus.grade.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class CommonDtos {

    private CommonDtos() {
    }

    public record PageResult<T>(List<T> content, long total, int page, int size) {
    }

    public record AuditLogRow(Long id, String action, String detail, String operatorName, LocalDateTime createdAt) {
    }

    public record TermOption(Long id, String name, boolean current) {
    }

    public record HealthResponse(String status, String application, LocalDateTime timestamp) {
    }
}
