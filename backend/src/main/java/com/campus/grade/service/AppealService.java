package com.campus.grade.service;

import com.campus.grade.domain.AppealDecision;
import com.campus.grade.domain.AppealStatus;
import com.campus.grade.domain.GradeStatus;
import com.campus.grade.dto.StudentDtos;
import com.campus.grade.exception.ApiException;
import com.campus.grade.repository.AppealRepository;
import com.campus.grade.repository.AuditRepository;
import com.campus.grade.repository.GradeRepository;
import com.campus.grade.repository.OfferingRepository;
import com.campus.grade.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AppealService {

    private final AppealRepository appealRepository;
    private final GradeRepository gradeRepository;
    private final OfferingRepository offeringRepository;
    private final AuditRepository auditRepository;

    public AppealService(AppealRepository appealRepository, GradeRepository gradeRepository,
                         OfferingRepository offeringRepository, AuditRepository auditRepository) {
        this.appealRepository = appealRepository;
        this.gradeRepository = gradeRepository;
        this.offeringRepository = offeringRepository;
        this.auditRepository = auditRepository;
    }

    public List<StudentDtos.AppealRow> listForStudent(Long studentId) {
        return appealRepository.list(null, studentId, null);
    }

    public List<StudentDtos.AppealRow> listForAdmin(String status) {
        String normalized = null;
        if (status != null && !status.isBlank()) {
            try {
                normalized = AppealStatus.valueOf(status.trim().toUpperCase()).name();
            } catch (IllegalArgumentException ex) {
                throw ApiException.badRequest("未知的复查状态筛选条件");
            }
        }
        return appealRepository.list(normalized, null, null);
    }

    @Transactional
    public StudentDtos.AppealRow create(Long studentId, StudentDtos.AppealCreateRequest request) {
        GradeRepository.GradeLock grade = gradeRepository.lockById(request.gradeId())
                .orElseThrow(() -> ApiException.notFound("成绩记录不存在或已被删除"));
        if (!grade.studentId().equals(studentId)) {
            throw ApiException.forbidden("只能对本人已发布的成绩申请复查");
        }
        if (grade.status() != GradeStatus.PUBLISHED) {
            throw ApiException.badRequest("只有已发布的成绩可以申请复查");
        }
        if (appealRepository.existsActiveForGrade(grade.id())) {
            throw ApiException.conflict("该成绩已有正在处理的复查申请，请勿重复提交");
        }
        long id = appealRepository.insert(grade.id(), studentId, request.reason().trim(), LocalDateTime.now());
        return appealRepository.findRowById(id)
                .orElseThrow(() -> ApiException.notFound("复查申请提交失败"));
    }

    @Transactional
    public StudentDtos.AppealRow handle(Long appealId, StudentDtos.AppealHandleRequest request, AuthUser admin) {
        // 先读取教学班编号，再按“教学班 → 复查申请 → 成绩”的固定顺序加锁，避免与其他成绩写操作死锁。
        StudentDtos.AppealRow initial = appealRepository.findRowById(appealId)
                .orElseThrow(() -> ApiException.notFound("复查申请不存在或已被删除"));
        if (!offeringRepository.lockById(initial.offeringId())) {
            throw ApiException.notFound("复查申请关联的教学班不存在");
        }
        AppealRepository.AppealLock appeal = appealRepository.lockById(appealId)
                .orElseThrow(() -> ApiException.notFound("复查申请不存在或已被删除"));
        if (appeal.status() != AppealStatus.PENDING) {
            throw ApiException.conflict("该复查申请已经处理，请刷新页面查看最新结果");
        }
        LocalDateTime now = LocalDateTime.now();
        String reply = request.reply().trim();
        AppealDecision decision = request.decision();
        if (decision == AppealDecision.ACCEPT) {
            GradeRepository.GradeLock grade = gradeRepository.lockById(appeal.gradeId())
                    .orElseThrow(() -> ApiException.notFound("申请复查的成绩记录不存在"));
            if (grade.status() != GradeStatus.PUBLISHED) {
                throw ApiException.conflict("该成绩当前不是已发布状态，无法受理退回");
            }
            int reverted = gradeRepository.revertPublishedToDraft(appeal.gradeId(), now);
            if (reverted == 0) {
                throw ApiException.conflict("成绩状态已发生变化，请刷新页面后重试");
            }
            int updated = appealRepository.updateHandled(appealId, AppealStatus.ACCEPTED, reply, admin.id(), now);
            if (updated == 0) {
                throw ApiException.conflict("该复查申请已经处理，请刷新页面查看最新结果");
            }
            offeringRepository.touch(initial.offeringId(), now);
            auditRepository.add(initial.offeringId(), admin.id(), "APPEAL_ACCEPT",
                    "受理成绩复查（申请 #" + appealId + "），将 1 条成绩退回任课教师更正；处理意见：" + reply, now);
        } else {
            int updated = appealRepository.updateHandled(appealId, AppealStatus.REJECTED, reply, admin.id(), now);
            if (updated == 0) {
                throw ApiException.conflict("该复查申请已经处理，请刷新页面查看最新结果");
            }
            offeringRepository.touch(initial.offeringId(), now);
            auditRepository.add(initial.offeringId(), admin.id(), "APPEAL_REJECT",
                    "驳回成绩复查（申请 #" + appealId + "），维持原成绩；处理意见：" + reply, now);
        }
        return appealRepository.findRowById(appealId)
                .orElseThrow(() -> ApiException.notFound("复查申请不存在或已被删除"));
    }
}
