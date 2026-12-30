package com.campus.grade.dto;

import com.campus.grade.domain.ExamStatus;
import com.campus.grade.domain.GradeStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class TeacherDtos {

    private TeacherDtos() {
    }

    public record GradeRow(
            Long id,
            Long offeringId,
            Long studentId,
            String studentNo,
            String studentName,
            String className,
            BigDecimal usualScore,
            BigDecimal midtermScore,
            BigDecimal finalScore,
            BigDecimal totalScore,
            BigDecimal gradePoint,
            String letterGrade,
            ExamStatus examStatus,
            GradeStatus status,
            LocalDateTime submittedAt,
            LocalDateTime publishedAt,
            LocalDateTime updatedAt
    ) {
    }

    public record GradeUpdateRequest(
            @DecimalMin(value = "0", message = "平时成绩不能低于 0 分")
            @DecimalMax(value = "100", message = "平时成绩不能高于 100 分")
            BigDecimal usualScore,
            @DecimalMin(value = "0", message = "期中成绩不能低于 0 分")
            @DecimalMax(value = "100", message = "期中成绩不能高于 100 分")
            BigDecimal midtermScore,
            @DecimalMin(value = "0", message = "期末成绩不能低于 0 分")
            @DecimalMax(value = "100", message = "期末成绩不能高于 100 分")
            BigDecimal finalScore,
            @NotNull(message = "请选择考务状态")
            ExamStatus examStatus
    ) {
    }

    public record TeacherDashboard(
            int totalOfferings,
            int editableOfferings,
            int submittedOfferings,
            int publishedOfferings,
            int pendingAppeals,
            List<AdminDtos.OfferingRow> currentOfferings
    ) {
    }
}
