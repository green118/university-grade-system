package com.campus.grade.dto;

import com.campus.grade.domain.AppealDecision;
import com.campus.grade.domain.AppealStatus;
import com.campus.grade.domain.CourseCategory;
import com.campus.grade.domain.ExamStatus;
import com.campus.grade.domain.GradeStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class StudentDtos {

    private StudentDtos() {
    }

    public record StudentProfile(
            Long id,
            String studentNo,
            String name,
            String gender,
            String className,
            String majorName,
            String collegeName,
            int enrollmentYear,
            String phone,
            String email
    ) {
    }

    public record StudentGradeRow(
            Long gradeId,
            Long offeringId,
            Long termId,
            String termName,
            String courseCode,
            String courseName,
            CourseCategory category,
            BigDecimal credits,
            String teacherName,
            int usualWeight,
            int midtermWeight,
            int finalWeight,
            BigDecimal usualScore,
            BigDecimal midtermScore,
            BigDecimal finalScore,
            BigDecimal totalScore,
            BigDecimal gradePoint,
            String letterGrade,
            ExamStatus examStatus,
            GradeStatus status,
            LocalDateTime publishedAt
    ) {
    }

    public record StudentDashboard(
            StudentProfile profile,
            BigDecimal gpa,
            BigDecimal averageScore,
            int publishedCourseCount,
            BigDecimal totalCredits,
            BigDecimal earnedCredits,
            int pendingAppeals,
            String currentTermName,
            List<StudentGradeRow> recentGrades
    ) {
    }

    public record TranscriptTerm(
            Long termId,
            String termName,
            LocalDate startDate,
            LocalDate endDate,
            List<StudentGradeRow> grades,
            BigDecimal termGpa,
            BigDecimal termAverage,
            BigDecimal termCredits,
            BigDecimal termEarnedCredits
    ) {
    }

    public record TranscriptResponse(
            StudentProfile profile,
            BigDecimal gpa,
            BigDecimal totalCredits,
            BigDecimal earnedCredits,
            int passedCourses,
            List<TranscriptTerm> terms
    ) {
    }

    public record AppealCreateRequest(
            @NotNull(message = "请选择申请复查的成绩")
            Long gradeId,
            @NotBlank(message = "请填写复查理由")
            @Size(min = 5, max = 500, message = "复查理由应为 5-500 字")
            String reason
    ) {
    }

    public record AppealHandleRequest(
            @NotNull(message = "请选择处理结论")
            AppealDecision decision,
            @NotBlank(message = "请填写处理意见")
            @Size(max = 500, message = "处理意见不能超过 500 字")
            String reply
    ) {
    }

    public record AppealRow(
            Long id,
            Long gradeId,
            Long offeringId,
            String termName,
            String courseCode,
            String courseName,
            String studentNo,
            String studentName,
            String className,
            BigDecimal totalScore,
            String reason,
            AppealStatus status,
            String reply,
            String handledByName,
            GradeStatus gradeStatus,
            LocalDateTime createdAt,
            LocalDateTime handledAt
    ) {
    }
}
