package com.campus.grade.service;

import com.campus.grade.domain.Role;
import com.campus.grade.dto.AdminDtos;
import com.campus.grade.dto.CommonDtos;
import com.campus.grade.exception.ApiException;
import com.campus.grade.repository.BaseDataRepository;
import com.campus.grade.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

@Service
public class BaseDataService {

    private final BaseDataRepository repository;
    private final UserRepository userRepository;

    public BaseDataService(BaseDataRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    private <T> T require(Optional<T> value, String message) {
        return value.orElseThrow(() -> ApiException.notFound(message));
    }

    private String requiredText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw ApiException.badRequest(label + "不能为空");
        }
        return value.trim();
    }

    private String optionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    // ------------------------------------------------------------------ 学期
    public List<AdminDtos.TermRow> listTerms() {
        return repository.listTerms();
    }

    @Transactional
    public AdminDtos.TermRow createTerm(AdminDtos.TermUpsert request) {
        validateTerm(request);
        long id = repository.insertTerm(request.name().trim(), request.startDate(), request.endDate(), request.current());
        return require(repository.findTerm(id), "学期创建失败");
    }

    @Transactional
    public AdminDtos.TermRow updateTerm(Long id, AdminDtos.TermUpsert request) {
        require(repository.findTerm(id), "学期不存在或已被删除");
        validateTerm(request);
        repository.updateTerm(id, request.name().trim(), request.startDate(), request.endDate(), request.current());
        return require(repository.findTerm(id), "学期不存在或已被删除");
    }

    @Transactional
    public void deleteTerm(Long id) {
        AdminDtos.TermRow row = require(repository.findTerm(id), "学期不存在或已被删除");
        if (row.offeringCount() > 0) {
            throw ApiException.conflict("该学期下仍有 " + row.offeringCount() + " 个教学班，不能删除");
        }
        repository.deleteTerm(id);
    }

    private void validateTerm(AdminDtos.TermUpsert request) {
        if (request.startDate() == null || request.endDate() == null || !request.endDate().isAfter(request.startDate())) {
            throw ApiException.badRequest("学期结束日期必须晚于开始日期");
        }
    }

    // ------------------------------------------------------------------ 学院
    public List<AdminDtos.CollegeRow> listColleges() {
        return repository.listColleges();
    }

    public AdminDtos.CollegeRow createCollege(AdminDtos.CollegeUpsert request) {
        long id = repository.insertCollege(request.code().trim(), request.name().trim());
        return require(repository.findCollege(id), "学院创建失败");
    }

    public AdminDtos.CollegeRow updateCollege(Long id, AdminDtos.CollegeUpsert request) {
        require(repository.findCollege(id), "学院不存在或已被删除");
        repository.updateCollege(id, request.code().trim(), request.name().trim());
        return require(repository.findCollege(id), "学院不存在或已被删除");
    }

    public void deleteCollege(Long id) {
        AdminDtos.CollegeRow row = require(repository.findCollege(id), "学院不存在或已被删除");
        if (row.majorCount() > 0 || row.teacherCount() > 0) {
            throw ApiException.conflict("该学院下仍有专业或教师，不能删除");
        }
        repository.deleteCollege(id);
    }

    // ------------------------------------------------------------------ 专业
    public List<AdminDtos.MajorRow> listMajors() {
        return repository.listMajors();
    }

    public AdminDtos.MajorRow createMajor(AdminDtos.MajorUpsert request) {
        if (!repository.collegeExists(request.collegeId())) {
            throw ApiException.badRequest("所选学院不存在");
        }
        long id = repository.insertMajor(request.collegeId(), request.code().trim(), request.name().trim(),
                request.duration());
        return require(repository.findMajor(id), "专业创建失败");
    }

    public AdminDtos.MajorRow updateMajor(Long id, AdminDtos.MajorUpsert request) {
        require(repository.findMajor(id), "专业不存在或已被删除");
        if (!repository.collegeExists(request.collegeId())) {
            throw ApiException.badRequest("所选学院不存在");
        }
        repository.updateMajor(id, request.collegeId(), request.code().trim(), request.name().trim(),
                request.duration());
        return require(repository.findMajor(id), "专业不存在或已被删除");
    }

    public void deleteMajor(Long id) {
        AdminDtos.MajorRow row = require(repository.findMajor(id), "专业不存在或已被删除");
        if (row.classCount() > 0) {
            throw ApiException.conflict("该专业下仍有班级，不能删除");
        }
        repository.deleteMajor(id);
    }

    // ------------------------------------------------------------------ 班级
    public List<AdminDtos.ClassRow> listClasses() {
        return repository.listClasses();
    }

    public AdminDtos.ClassRow createClass(AdminDtos.ClassUpsert request) {
        if (!repository.majorExists(request.majorId())) {
            throw ApiException.badRequest("所选专业不存在");
        }
        long id = repository.insertClass(request.majorId(), request.name().trim(), request.gradeYear(),
                optionalText(request.counselor()));
        return require(repository.findClass(id), "班级创建失败");
    }

    public AdminDtos.ClassRow updateClass(Long id, AdminDtos.ClassUpsert request) {
        require(repository.findClass(id), "班级不存在或已被删除");
        if (!repository.majorExists(request.majorId())) {
            throw ApiException.badRequest("所选专业不存在");
        }
        repository.updateClass(id, request.majorId(), request.name().trim(), request.gradeYear(),
                optionalText(request.counselor()));
        return require(repository.findClass(id), "班级不存在或已被删除");
    }

    public void deleteClass(Long id) {
        AdminDtos.ClassRow row = require(repository.findClass(id), "班级不存在或已被删除");
        if (row.studentCount() > 0 || repository.countOfferingsByClass(id) > 0) {
            throw ApiException.conflict("该班级下仍有学生或教学班，不能删除");
        }
        repository.deleteClass(id);
    }

    // ------------------------------------------------------------------ 学生
    public CommonDtos.PageResult<AdminDtos.StudentRow> listStudents(String keyword, Long classId, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int offset = (safePage - 1) * safeSize;
        long total = repository.countStudents(keyword, classId);
        List<AdminDtos.StudentRow> content = repository.listStudents(keyword, classId, safeSize, offset);
        return new CommonDtos.PageResult<>(content, total, safePage, safeSize);
    }

    public AdminDtos.StudentRow createStudent(AdminDtos.StudentUpsert request) {
        if (!repository.classExists(request.classId())) {
            throw ApiException.badRequest("所选班级不存在");
        }
        long id = repository.insertStudent(request.studentNo().trim(), request.name().trim(), request.gender(),
                request.classId(), request.enrollmentYear(), optionalText(request.phone()), optionalText(request.email()));
        return require(repository.findStudent(id), "学生创建失败");
    }

    public AdminDtos.StudentRow updateStudent(Long id, AdminDtos.StudentUpsert request) {
        require(repository.findStudent(id), "学生不存在或已被删除");
        if (!repository.classExists(request.classId())) {
            throw ApiException.badRequest("所选班级不存在");
        }
        repository.updateStudent(id, request.studentNo().trim(), request.name().trim(), request.gender(),
                request.classId(), request.enrollmentYear(), optionalText(request.phone()), optionalText(request.email()));
        return require(repository.findStudent(id), "学生不存在或已被删除");
    }

    public void deleteStudent(Long id) {
        require(repository.findStudent(id), "学生不存在或已被删除");
        if (userRepository.findRoleRefConflict(Role.STUDENT, id, null).isPresent()) {
            throw ApiException.conflict("该学生仍有关联登录账号，请先在账号管理中处理");
        }
        if (repository.countGradesByStudent(id) > 0) {
            throw ApiException.conflict("该学生已有成绩记录，不能删除，可保留档案或办理状态变更");
        }
        repository.deleteStudent(id);
    }

    // ------------------------------------------------------------------ 教师
    public List<AdminDtos.TeacherRow> listTeachers(String keyword, Long collegeId) {
        return repository.listTeachers(keyword, collegeId);
    }

    public AdminDtos.TeacherRow createTeacher(AdminDtos.TeacherUpsert request) {
        if (!repository.collegeExists(request.collegeId())) {
            throw ApiException.badRequest("所选学院不存在");
        }
        long id = repository.insertTeacher(request.teacherNo().trim(), request.name().trim(), request.gender(),
                request.title().trim(), request.collegeId(), optionalText(request.phone()), optionalText(request.email()));
        return require(repository.findTeacher(id), "教师创建失败");
    }

    public AdminDtos.TeacherRow updateTeacher(Long id, AdminDtos.TeacherUpsert request) {
        require(repository.findTeacher(id), "教师不存在或已被删除");
        if (!repository.collegeExists(request.collegeId())) {
            throw ApiException.badRequest("所选学院不存在");
        }
        repository.updateTeacher(id, request.teacherNo().trim(), request.name().trim(), request.gender(),
                request.title().trim(), request.collegeId(), optionalText(request.phone()), optionalText(request.email()));
        return require(repository.findTeacher(id), "教师不存在或已被删除");
    }

    public void deleteTeacher(Long id) {
        require(repository.findTeacher(id), "教师不存在或已被删除");
        if (userRepository.findRoleRefConflict(Role.TEACHER, id, null).isPresent()) {
            throw ApiException.conflict("该教师仍有关联登录账号，请先在账号管理中处理");
        }
        if (repository.countOfferingsByTeacher(id) > 0) {
            throw ApiException.conflict("该教师仍有教学班记录，不能删除");
        }
        repository.deleteTeacher(id);
    }

    // ------------------------------------------------------------------ 课程
    public List<AdminDtos.CourseRow> listCourses(String keyword, Long collegeId) {
        return repository.listCourses(keyword, collegeId);
    }

    public AdminDtos.CourseRow createCourse(AdminDtos.CourseUpsert request) {
        if (!repository.collegeExists(request.collegeId())) {
            throw ApiException.badRequest("所选开课学院不存在");
        }
        BigDecimal credits = request.credits().setScale(1, RoundingMode.HALF_UP);
        long id = repository.insertCourse(request.code().trim(), request.name().trim(), request.collegeId(),
                request.category().name(), credits, request.totalHours());
        return require(repository.findCourse(id), "课程创建失败");
    }

    public AdminDtos.CourseRow updateCourse(Long id, AdminDtos.CourseUpsert request) {
        require(repository.findCourse(id), "课程不存在或已被删除");
        if (!repository.collegeExists(request.collegeId())) {
            throw ApiException.badRequest("所选开课学院不存在");
        }
        BigDecimal credits = request.credits().setScale(1, RoundingMode.HALF_UP);
        repository.updateCourse(id, request.code().trim(), request.name().trim(), request.collegeId(),
                request.category().name(), credits, request.totalHours());
        return require(repository.findCourse(id), "课程不存在或已被删除");
    }

    public void deleteCourse(Long id) {
        AdminDtos.CourseRow row = require(repository.findCourse(id), "课程不存在或已被删除");
        if (row.offeringCount() > 0) {
            throw ApiException.conflict("该课程已有教学班开课记录，不能删除");
        }
        repository.deleteCourse(id);
    }
}
