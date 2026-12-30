package com.campus.grade.dto;

import com.campus.grade.domain.CourseCategory;
import com.campus.grade.domain.OfferingState;
import com.campus.grade.domain.Role;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class AdminDtos {

    private AdminDtos() {
    }

    // ---------- 学期 ----------
    public record TermUpsert(
            @NotBlank(message = "请填写学期名称")
            @Size(max = 40, message = "学期名称不能超过 40 字")
            String name,
            @NotNull(message = "请选择开始日期")
            LocalDate startDate,
            @NotNull(message = "请选择结束日期")
            LocalDate endDate,
            boolean current
    ) {
    }

    public record TermRow(Long id, String name, LocalDate startDate, LocalDate endDate, boolean current,
                          long offeringCount) {
    }

    // ---------- 学院 / 专业 / 班级 ----------
    public record CollegeUpsert(
            @NotBlank(message = "请填写学院编码")
            @Pattern(regexp = "[A-Za-z0-9_-]{2,20}", message = "学院编码应为 2-20 位字母、数字、下划线或短横线")
            String code,
            @NotBlank(message = "请填写学院名称")
            @Size(max = 80, message = "学院名称不能超过 80 字")
            String name
    ) {
    }

    public record CollegeRow(Long id, String code, String name, long majorCount, long teacherCount) {
    }

    public record MajorUpsert(
            @NotNull(message = "请选择所属学院")
            Long collegeId,
            @NotBlank(message = "请填写专业编码")
            @Pattern(regexp = "[A-Za-z0-9_-]{2,20}", message = "专业编码应为 2-20 位字母、数字、下划线或短横线")
            String code,
            @NotBlank(message = "请填写专业名称")
            @Size(max = 80, message = "专业名称不能超过 80 字")
            String name,
            @NotNull(message = "请填写学制")
            @Min(value = 2, message = "学制不能少于 2 年")
            @Max(value = 8, message = "学制不能超过 8 年")
            Integer duration
    ) {
    }

    public record MajorRow(Long id, String code, String name, Long collegeId, String collegeName, int duration,
                           long classCount) {
    }

    public record ClassUpsert(
            @NotNull(message = "请选择所属专业")
            Long majorId,
            @NotBlank(message = "请填写班级名称")
            @Size(max = 60, message = "班级名称不能超过 60 字")
            String name,
            @NotNull(message = "请填写年级")
            @Min(value = 2000, message = "年级不能早于 2000")
            @Max(value = 2100, message = "年级不能晚于 2100")
            Integer gradeYear,
            @Size(max = 40, message = "辅导员姓名不能超过 40 字")
            String counselor
    ) {
    }

    public record ClassRow(Long id, String name, Long majorId, String majorName, Long collegeId, String collegeName,
                           int gradeYear, String counselor, long studentCount) {
    }

    // ---------- 学生 / 教师 ----------
    public record StudentUpsert(
            @NotBlank(message = "请填写学号")
            @Pattern(regexp = "\\d{8,12}", message = "学号应为 8-12 位数字")
            String studentNo,
            @NotBlank(message = "请填写姓名")
            @Size(max = 40, message = "姓名不能超过 40 字")
            String name,
            @NotBlank(message = "请选择性别")
            @Pattern(regexp = "男|女", message = "性别只能为男或女")
            String gender,
            @NotNull(message = "请选择班级")
            Long classId,
            @NotNull(message = "请填写入学年份")
            @Min(value = 2000, message = "入学年份不能早于 2000")
            @Max(value = 2100, message = "入学年份不能晚于 2100")
            Integer enrollmentYear,
            @Size(max = 20, message = "手机号不能超过 20 位")
            String phone,
            @Email(message = "邮箱格式不正确")
            @Size(max = 80, message = "邮箱不能超过 80 位")
            String email
    ) {
    }

    public record StudentRow(Long id, String studentNo, String name, String gender, Long classId, String className,
                             String majorName, String collegeName, int enrollmentYear, String phone, String email,
                             String status) {
    }

    public record TeacherUpsert(
            @NotBlank(message = "请填写工号")
            @Pattern(regexp = "[A-Za-z0-9]{4,20}", message = "工号应为 4-20 位字母或数字")
            String teacherNo,
            @NotBlank(message = "请填写姓名")
            @Size(max = 40, message = "姓名不能超过 40 字")
            String name,
            @NotBlank(message = "请选择性别")
            @Pattern(regexp = "男|女", message = "性别只能为男或女")
            String gender,
            @NotBlank(message = "请填写职称")
            @Size(max = 30, message = "职称不能超过 30 字")
            String title,
            @NotNull(message = "请选择所属学院")
            Long collegeId,
            @Size(max = 20, message = "手机号不能超过 20 位")
            String phone,
            @Email(message = "邮箱格式不正确")
            @Size(max = 80, message = "邮箱不能超过 80 位")
            String email
    ) {
    }

    public record TeacherRow(Long id, String teacherNo, String name, String gender, String title, Long collegeId,
                             String collegeName, String phone, String email) {
    }

    // ---------- 课程 ----------
    public record CourseUpsert(
            @NotBlank(message = "请填写课程代码")
            @Pattern(regexp = "[A-Za-z0-9_-]{2,20}", message = "课程代码应为 2-20 位字母、数字、下划线或短横线")
            String code,
            @NotBlank(message = "请填写课程名称")
            @Size(max = 80, message = "课程名称不能超过 80 字")
            String name,
            @NotNull(message = "请选择开课学院")
            Long collegeId,
            @NotNull(message = "请选择课程类别")
            CourseCategory category,
            @NotNull(message = "请填写学分")
            @DecimalMin(value = "0.5", message = "学分不能低于 0.5")
            @DecimalMax(value = "10.0", message = "学分不能高于 10.0")
            @Digits(integer = 2, fraction = 1, message = "学分最多保留 1 位小数")
            BigDecimal credits,
            @NotNull(message = "请填写总学时")
            @Min(value = 8, message = "总学时不能少于 8")
            @Max(value = 256, message = "总学时不能超过 256")
            Integer totalHours
    ) {
    }

    public record CourseRow(Long id, String code, String name, Long collegeId, String collegeName,
                            CourseCategory category, BigDecimal credits, int totalHours, long offeringCount) {
    }

    // ---------- 教学班 ----------
    public record OfferingUpsert(
            @NotNull(message = "请选择学期")
            Long termId,
            @NotNull(message = "请选择课程")
            Long courseId,
            @NotNull(message = "请选择任课教师")
            Long teacherId,
            @NotNull(message = "请选择授课班级")
            Long classGroupId,
            @NotBlank(message = "请填写上课教室")
            @Size(max = 60, message = "教室不能超过 60 字")
            String classroom,
            @NotBlank(message = "请填写上课安排")
            @Size(max = 100, message = "上课安排不能超过 100 字")
            String scheduleInfo,
            @NotNull(message = "请填写平时成绩权重")
            @Min(value = 0, message = "权重不能小于 0")
            @Max(value = 100, message = "权重不能大于 100")
            Integer usualWeight,
            @NotNull(message = "请填写期中成绩权重")
            @Min(value = 0, message = "权重不能小于 0")
            @Max(value = 100, message = "权重不能大于 100")
            Integer midtermWeight,
            @NotNull(message = "请填写期末成绩权重")
            @Min(value = 0, message = "权重不能小于 0")
            @Max(value = 100, message = "权重不能大于 100")
            Integer finalWeight
    ) {
    }

    public record OfferingRow(
            Long id, Long termId, String termName, Long courseId, String courseCode, String courseName,
            CourseCategory category, BigDecimal credits, Long teacherId, String teacherName, Long classGroupId,
            String className, String majorName, String classroom, String scheduleInfo, int usualWeight,
            int midtermWeight, int finalWeight, int totalStudents, int draftCount, int submittedCount,
            int publishedCount, OfferingState state, String reviewRemark, LocalDateTime reviewedAt,
            LocalDateTime updatedAt
    ) {
    }

    public record OfferingDetail(OfferingRow offering, List<CommonDtos.AuditLogRow> logs) {
    }

    public record RejectRequest(
            @NotBlank(message = "请填写退回原因")
            @Size(max = 250, message = "退回原因不能超过 250 字")
            String remark
    ) {
    }

    // ---------- 账号 ----------
    public record UserCreate(
            @NotBlank(message = "请填写用户名")
            @Pattern(regexp = "[A-Za-z0-9_]{3,30}", message = "用户名应为 3-30 位字母、数字或下划线")
            String username,
            @NotBlank(message = "请填写显示名称")
            @Size(max = 40, message = "显示名称不能超过 40 字")
            String displayName,
            @NotNull(message = "请选择角色")
            Role role,
            Long refId,
            @NotBlank(message = "请填写初始密码")
            @Size(min = 6, max = 64, message = "密码长度应为 6-64 位")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{6,64}$", message = "密码需同时包含字母和数字")
            String password
    ) {
    }

    public record UserUpdate(
            @NotBlank(message = "请填写显示名称")
            @Size(max = 40, message = "显示名称不能超过 40 字")
            String displayName,
            @NotNull(message = "请选择角色")
            Role role,
            Long refId,
            @NotNull(message = "请选择是否启用")
            Boolean enabled,
            @Size(min = 6, max = 64, message = "新密码长度应为 6-64 位")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{6,64}$", message = "新密码需同时包含字母和数字")
            String password
    ) {
    }

    public record UserRow(Long id, String username, String displayName, Role role, Long refId, boolean enabled,
                          String linkedName, LocalDateTime createdAt) {
    }
}
