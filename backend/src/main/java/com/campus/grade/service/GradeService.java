package com.campus.grade.service;

import com.campus.grade.domain.ExamStatus;
import com.campus.grade.domain.GradeStatus;
import com.campus.grade.dto.AdminDtos;
import com.campus.grade.dto.TeacherDtos;
import com.campus.grade.exception.ApiException;
import com.campus.grade.repository.AuditRepository;
import com.campus.grade.repository.GradeRepository;
import com.campus.grade.repository.OfferingRepository;
import com.campus.grade.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class GradeService {

    private final GradeRepository gradeRepository;
    private final OfferingRepository offeringRepository;
    private final AuditRepository auditRepository;

    public GradeService(GradeRepository gradeRepository, OfferingRepository offeringRepository,
                        AuditRepository auditRepository) {
        this.gradeRepository = gradeRepository;
        this.offeringRepository = offeringRepository;
        this.auditRepository = auditRepository;
    }

    private Long requireTeacherId(AuthUser user) {
        if (user.refId() == null) {
            throw ApiException.forbidden("当前账号未绑定教师档案");
        }
        return user.refId();
    }

    private AdminDtos.OfferingRow requireOwnedOffering(Long offeringId, Long teacherId) {
        AdminDtos.OfferingRow offering = offeringRepository.findById(offeringId)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
        if (!offering.teacherId().equals(teacherId)) {
            throw ApiException.forbidden("无权访问该教学班的成绩");
        }
        return offering;
    }

    public List<TeacherDtos.GradeRow> listGradesForAdmin(Long offeringId) {
        if (offeringRepository.findById(offeringId).isEmpty()) {
            throw ApiException.notFound("教学班不存在或已被删除");
        }
        return gradeRepository.findByOffering(offeringId);
    }

    public List<TeacherDtos.GradeRow> listGradesForTeacher(Long offeringId, AuthUser user) {
        Long teacherId = requireTeacherId(user);
        requireOwnedOffering(offeringId, teacherId);
        return gradeRepository.findByOffering(offeringId);
    }

    @Transactional
    public TeacherDtos.GradeRow saveGrade(Long offeringId, Long gradeId, TeacherDtos.GradeUpdateRequest request,
                                         AuthUser user) {
        Long teacherId = requireTeacherId(user);
        if (!offeringRepository.lockById(offeringId)) {
            throw ApiException.notFound("教学班不存在或已被删除");
        }
        AdminDtos.OfferingRow offering = requireOwnedOffering(offeringId, teacherId);
        if (offering.submittedCount() > 0) {
            throw ApiException.conflict("该教学班有成绩正在等待教务审核，暂不能修改成绩");
        }
        GradeRepository.GradeLock lock = gradeRepository.lockById(gradeId)
                .orElseThrow(() -> ApiException.notFound("成绩记录不存在或已被删除"));
        if (!lock.offeringId().equals(offeringId)) {
            throw ApiException.badRequest("成绩记录不属于当前教学班");
        }
        if (lock.status() == GradeStatus.PUBLISHED) {
            throw ApiException.conflict("已发布的成绩不能直接修改；学生申请复查并由教务处受理后，方可更正并重新提交");
        }
        if (lock.status() != GradeStatus.DRAFT) {
            throw ApiException.conflict("该成绩已提交审核，不能修改");
        }
        GradeCalculator.GradeResult result;
        try {
            result = GradeCalculator.calculate(request.usualScore(), request.midtermScore(), request.finalScore(),
                    offering.usualWeight(), offering.midtermWeight(), offering.finalWeight(), request.examStatus());
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest(ex.getMessage());
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = gradeRepository.updateDraftGrade(gradeId, result.usualScore(), result.midtermScore(),
                result.finalScore(), result.totalScore(), result.gradePoint(), result.letterGrade(),
                result.examStatus(), now);
        if (updated == 0) {
            throw ApiException.conflict("成绩状态已发生变化，请刷新页面后重试");
        }
        offeringRepository.touch(offeringId, now);
        return gradeRepository.findById(gradeId)
                .orElseThrow(() -> ApiException.notFound("成绩记录不存在或已被删除"));
    }

    @Transactional
    public AdminDtos.OfferingRow submit(Long offeringId, AuthUser user) {
        Long teacherId = requireTeacherId(user);
        if (!offeringRepository.lockById(offeringId)) {
            throw ApiException.notFound("教学班不存在或已被删除");
        }
        AdminDtos.OfferingRow offering = requireOwnedOffering(offeringId, teacherId);
        if (offering.submittedCount() > 0) {
            throw ApiException.conflict("该教学班已有成绩正在等待教务审核，请勿重复提交");
        }
        if (offering.draftCount() == 0) {
            throw ApiException.badRequest("当前没有可提交的草稿成绩");
        }
        List<TeacherDtos.GradeRow> grades = gradeRepository.findByOffering(offeringId);
        for (TeacherDtos.GradeRow grade : grades) {
            if (grade.status() != GradeStatus.DRAFT) {
                continue;
            }
            if (grade.examStatus() == ExamStatus.NORMAL
                    && (grade.usualScore() == null || grade.midtermScore() == null || grade.finalScore() == null)) {
                throw ApiException.badRequest("学生 " + grade.studentName() + "（" + grade.studentNo()
                        + "）的平时、期中或期末成绩尚未录入完整，不能提交审核");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        int submitted = gradeRepository.submitDraftGrades(offeringId, now);
        if (submitted == 0) {
            throw ApiException.conflict("成绩状态已发生变化，请刷新页面后重试");
        }
        offeringRepository.clearReview(offeringId, now);
        String detail = offering.publishedCount() > 0
                ? "提交 " + submitted + " 条更正成绩重新进入教务审核。"
                : "提交 " + submitted + " 条成绩进入教务审核。";
        auditRepository.add(offeringId, user.id(), "SUBMIT", detail, now);
        return offeringRepository.findById(offeringId)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
    }

    @Transactional
    public AdminDtos.OfferingRow publish(Long offeringId, AuthUser admin) {
        if (!offeringRepository.lockById(offeringId)) {
            throw ApiException.notFound("教学班不存在或已被删除");
        }
        AdminDtos.OfferingRow offering = offeringRepository.findById(offeringId)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
        if (offering.submittedCount() == 0) {
            throw ApiException.conflict("当前没有等待教务审核的成绩，无法发布");
        }
        LocalDateTime now = LocalDateTime.now();
        int published = gradeRepository.publishSubmittedGrades(offeringId, now);
        if (published == 0) {
            throw ApiException.conflict("成绩状态已发生变化，请刷新页面后重试");
        }
        offeringRepository.markPublished(offeringId, null, now);
        auditRepository.add(offeringId, admin.id(), "PUBLISH",
                "审核通过，发布 " + published + " 条成绩；学生可在成绩查询中查看。", now);
        return offeringRepository.findById(offeringId)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
    }

    @Transactional
    public AdminDtos.OfferingRow reject(Long offeringId, AdminDtos.RejectRequest request, AuthUser admin) {
        if (request.remark() == null || request.remark().isBlank()) {
            throw ApiException.badRequest("请填写退回原因");
        }
        if (!offeringRepository.lockById(offeringId)) {
            throw ApiException.notFound("教学班不存在或已被删除");
        }
        AdminDtos.OfferingRow offering = offeringRepository.findById(offeringId)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
        if (offering.submittedCount() == 0) {
            throw ApiException.conflict("当前没有等待教务审核的成绩，无法退回");
        }
        LocalDateTime now = LocalDateTime.now();
        String remark = request.remark().trim();
        int rejected = gradeRepository.rejectSubmittedGrades(offeringId, now);
        if (rejected == 0) {
            throw ApiException.conflict("成绩状态已发生变化，请刷新页面后重试");
        }
        offeringRepository.markRejected(offeringId, remark, now);
        auditRepository.add(offeringId, admin.id(), "REJECT",
                "审核退回 " + rejected + " 条成绩，原因：" + remark, now);
        return offeringRepository.findById(offeringId)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
    }
}
