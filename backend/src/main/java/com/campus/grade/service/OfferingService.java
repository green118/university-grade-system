package com.campus.grade.service;

import com.campus.grade.domain.OfferingState;
import com.campus.grade.dto.AdminDtos;
import com.campus.grade.dto.TeacherDtos;
import com.campus.grade.exception.ApiException;
import com.campus.grade.repository.AuditRepository;
import com.campus.grade.repository.BaseDataRepository;
import com.campus.grade.repository.GradeRepository;
import com.campus.grade.repository.OfferingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class OfferingService {

    private final OfferingRepository offeringRepository;
    private final GradeRepository gradeRepository;
    private final AuditRepository auditRepository;
    private final BaseDataRepository baseDataRepository;

    public OfferingService(OfferingRepository offeringRepository, GradeRepository gradeRepository,
                           AuditRepository auditRepository, BaseDataRepository baseDataRepository) {
        this.offeringRepository = offeringRepository;
        this.gradeRepository = gradeRepository;
        this.auditRepository = auditRepository;
        this.baseDataRepository = baseDataRepository;
    }

    public List<AdminDtos.OfferingRow> listForAdmin(Long termId, Long classGroupId, String keyword, String state) {
        List<AdminDtos.OfferingRow> rows = offeringRepository.list(termId, null, classGroupId, keyword);
        if (state == null || state.isBlank()) {
            return rows;
        }
        OfferingState target;
        try {
            target = OfferingState.valueOf(state.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("未知的教学班状态筛选条件");
        }
        return rows.stream().filter(row -> row.state() == target).toList();
    }

    public List<AdminDtos.OfferingRow> listForTeacher(Long teacherId, Long termId) {
        return offeringRepository.list(termId, teacherId, null, null);
    }

    public AdminDtos.OfferingDetail getDetailForAdmin(Long id) {
        AdminDtos.OfferingRow row = offeringRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
        return new AdminDtos.OfferingDetail(row, auditRepository.listByOffering(id));
    }

    public AdminDtos.OfferingDetail getDetailForTeacher(Long id, Long teacherId) {
        AdminDtos.OfferingRow row = offeringRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
        if (!row.teacherId().equals(teacherId)) {
            throw ApiException.forbidden("无权查看该教学班");
        }
        return new AdminDtos.OfferingDetail(row, auditRepository.listByOffering(id));
    }

    private void validateRequest(AdminDtos.OfferingUpsert request) {
        int total = request.usualWeight() + request.midtermWeight() + request.finalWeight();
        if (total != 100) {
            throw ApiException.badRequest("平时、期中、期末成绩权重之和必须等于 100%");
        }
        if (!baseDataRepository.termExists(request.termId())) {
            throw ApiException.badRequest("所选学期不存在");
        }
        if (!baseDataRepository.courseExists(request.courseId())) {
            throw ApiException.badRequest("所选课程不存在");
        }
        if (!baseDataRepository.teacherExists(request.teacherId())) {
            throw ApiException.badRequest("所选任课教师不存在");
        }
        if (!baseDataRepository.classExists(request.classGroupId())) {
            throw ApiException.badRequest("所选授课班级不存在");
        }
    }

    @Transactional
    public AdminDtos.OfferingRow create(AdminDtos.OfferingUpsert request, Long operatorId) {
        validateRequest(request);
        if (offeringRepository.existsDuplicate(request.termId(), request.courseId(), request.classGroupId(), null)) {
            throw ApiException.conflict("同一学期内该班级已经开设了这门课程，请勿重复创建教学班");
        }
        long id = offeringRepository.insert(request.termId(), request.courseId(), request.teacherId(),
                request.classGroupId(), request.classroom().trim(), request.scheduleInfo().trim(),
                request.usualWeight(), request.midtermWeight(), request.finalWeight());
        int initialized = offeringRepository.initializeGrades(id, request.classGroupId());
        AdminDtos.OfferingRow row = offeringRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("教学班创建失败"));
        LocalDateTime now = LocalDateTime.now();
        auditRepository.add(id, operatorId, "CREATE",
                "新建教学班「" + row.termName() + " · " + row.courseName() + " · " + row.className() + "」，并初始化 "
                        + initialized + " 名学生的成绩记录。", now);
        return row;
    }

    @Transactional
    public AdminDtos.OfferingRow update(Long id, AdminDtos.OfferingUpsert request, Long operatorId) {
        validateRequest(request);
        if (!offeringRepository.lockById(id)) {
            throw ApiException.notFound("教学班不存在或已被删除");
        }
        AdminDtos.OfferingRow existing = offeringRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
        if (offeringRepository.existsDuplicate(request.termId(), request.courseId(), request.classGroupId(), id)) {
            throw ApiException.conflict("同一学期内该班级已经开设了这门课程，请勿重复创建教学班");
        }
        boolean weightChanged = existing.usualWeight() != request.usualWeight()
                || existing.midtermWeight() != request.midtermWeight()
                || existing.finalWeight() != request.finalWeight();
        boolean lockedFieldChanged = !existing.termId().equals(request.termId())
                || !existing.courseId().equals(request.courseId())
                || !existing.teacherId().equals(request.teacherId())
                || !existing.classGroupId().equals(request.classGroupId())
                || weightChanged;
        if (lockedFieldChanged && existing.submittedCount() + existing.publishedCount() > 0) {
            throw ApiException.conflict("该教学班已有成绩进入审核或已发布，不能修改学期、课程、教师、班级或成绩权重");
        }
        if (weightChanged && gradeRepository.countWithEnteredScores(id) > 0) {
            throw ApiException.conflict("已有录入的分数，不能修改成绩权重；如需调整请先清空草稿成绩");
        }
        boolean classChanged = !existing.classGroupId().equals(request.classGroupId());
        if (classChanged) {
            offeringRepository.deleteAllGrades(id);
        }
        offeringRepository.update(id, request.termId(), request.courseId(), request.teacherId(),
                request.classGroupId(), request.classroom().trim(), request.scheduleInfo().trim(),
                request.usualWeight(), request.midtermWeight(), request.finalWeight());
        if (classChanged) {
            offeringRepository.initializeGrades(id, request.classGroupId());
        }
        AdminDtos.OfferingRow updated = offeringRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
        auditRepository.add(id, operatorId, "UPDATE",
                "调整教学班安排为「" + updated.termName() + " · " + updated.courseName() + " · "
                        + updated.className() + "」，当前名单 " + updated.totalStudents() + " 人。",
                LocalDateTime.now());
        return updated;
    }

    @Transactional
    public void delete(Long id) {
        if (!offeringRepository.lockById(id)) {
            throw ApiException.notFound("教学班不存在或已被删除");
        }
        AdminDtos.OfferingRow existing = offeringRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("教学班不存在或已被删除"));
        if (existing.submittedCount() + existing.publishedCount() > 0) {
            throw ApiException.conflict("该教学班已有成绩进入审核或已发布，不能删除");
        }
        offeringRepository.delete(id);
    }

    public TeacherDtos.TeacherDashboard getTeacherDashboard(Long teacherId) {
        Long currentTermId = baseDataRepository.findCurrentTermId().orElse(null);
        List<AdminDtos.OfferingRow> current = currentTermId == null
                ? List.of()
                : offeringRepository.list(currentTermId, teacherId, null, null);
        int editable = (int) current.stream()
                .filter(row -> row.state() == OfferingState.DRAFT || row.state() == OfferingState.REOPENED).count();
        int submitted = (int) current.stream().filter(row -> row.state() == OfferingState.SUBMITTED).count();
        int published = (int) current.stream().filter(row -> row.state() == OfferingState.PUBLISHED).count();
        int pendingAppeals = (int) offeringRepository.countPendingAppealsByTeacher(teacherId);
        return new TeacherDtos.TeacherDashboard(current.size(), editable, submitted, published, pendingAppeals, current);
    }
}
