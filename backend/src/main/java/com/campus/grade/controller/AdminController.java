package com.campus.grade.controller;

import com.campus.grade.dto.AdminDtos;
import com.campus.grade.dto.CommonDtos;
import com.campus.grade.dto.StatisticsDtos;
import com.campus.grade.dto.StudentDtos;
import com.campus.grade.security.AuthUser;
import com.campus.grade.service.AppealService;
import com.campus.grade.service.BaseDataService;
import com.campus.grade.service.StatisticsService;
import com.campus.grade.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final BaseDataService baseDataService;
    private final UserService userService;
    private final AppealService appealService;
    private final StatisticsService statisticsService;

    public AdminController(BaseDataService baseDataService, UserService userService, AppealService appealService,
                           StatisticsService statisticsService) {
        this.baseDataService = baseDataService;
        this.userService = userService;
        this.appealService = appealService;
        this.statisticsService = statisticsService;
    }

    @GetMapping("/dashboard")
    public StatisticsDtos.AdminDashboard dashboard() {
        return statisticsService.getAdminDashboard();
    }

    @GetMapping("/statistics")
    public StatisticsDtos.StatisticsView statistics(@RequestParam(required = false) Long termId) {
        return statisticsService.getStatistics(termId);
    }

    // ------------------------------------------------------------------ 学期
    @GetMapping("/terms")
    public List<AdminDtos.TermRow> terms() {
        return baseDataService.listTerms();
    }

    @PostMapping("/terms")
    public AdminDtos.TermRow createTerm(@Valid @RequestBody AdminDtos.TermUpsert request) {
        return baseDataService.createTerm(request);
    }

    @PutMapping("/terms/{id}")
    public AdminDtos.TermRow updateTerm(@PathVariable Long id, @Valid @RequestBody AdminDtos.TermUpsert request) {
        return baseDataService.updateTerm(id, request);
    }

    @DeleteMapping("/terms/{id}")
    public ResponseEntity<Void> deleteTerm(@PathVariable Long id) {
        baseDataService.deleteTerm(id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ 学院 / 专业 / 班级
    @GetMapping("/colleges")
    public List<AdminDtos.CollegeRow> colleges() {
        return baseDataService.listColleges();
    }

    @PostMapping("/colleges")
    public AdminDtos.CollegeRow createCollege(@Valid @RequestBody AdminDtos.CollegeUpsert request) {
        return baseDataService.createCollege(request);
    }

    @PutMapping("/colleges/{id}")
    public AdminDtos.CollegeRow updateCollege(@PathVariable Long id,
                                              @Valid @RequestBody AdminDtos.CollegeUpsert request) {
        return baseDataService.updateCollege(id, request);
    }

    @DeleteMapping("/colleges/{id}")
    public ResponseEntity<Void> deleteCollege(@PathVariable Long id) {
        baseDataService.deleteCollege(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/majors")
    public List<AdminDtos.MajorRow> majors() {
        return baseDataService.listMajors();
    }

    @PostMapping("/majors")
    public AdminDtos.MajorRow createMajor(@Valid @RequestBody AdminDtos.MajorUpsert request) {
        return baseDataService.createMajor(request);
    }

    @PutMapping("/majors/{id}")
    public AdminDtos.MajorRow updateMajor(@PathVariable Long id, @Valid @RequestBody AdminDtos.MajorUpsert request) {
        return baseDataService.updateMajor(id, request);
    }

    @DeleteMapping("/majors/{id}")
    public ResponseEntity<Void> deleteMajor(@PathVariable Long id) {
        baseDataService.deleteMajor(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/classes")
    public List<AdminDtos.ClassRow> classes() {
        return baseDataService.listClasses();
    }

    @PostMapping("/classes")
    public AdminDtos.ClassRow createClass(@Valid @RequestBody AdminDtos.ClassUpsert request) {
        return baseDataService.createClass(request);
    }

    @PutMapping("/classes/{id}")
    public AdminDtos.ClassRow updateClass(@PathVariable Long id, @Valid @RequestBody AdminDtos.ClassUpsert request) {
        return baseDataService.updateClass(id, request);
    }

    @DeleteMapping("/classes/{id}")
    public ResponseEntity<Void> deleteClass(@PathVariable Long id) {
        baseDataService.deleteClass(id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ 学生
    @GetMapping("/students")
    public CommonDtos.PageResult<AdminDtos.StudentRow> students(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long classId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return baseDataService.listStudents(keyword, classId, page, size);
    }

    @PostMapping("/students")
    public AdminDtos.StudentRow createStudent(@Valid @RequestBody AdminDtos.StudentUpsert request) {
        return baseDataService.createStudent(request);
    }

    @PutMapping("/students/{id}")
    public AdminDtos.StudentRow updateStudent(@PathVariable Long id,
                                              @Valid @RequestBody AdminDtos.StudentUpsert request) {
        return baseDataService.updateStudent(id, request);
    }

    @DeleteMapping("/students/{id}")
    public ResponseEntity<Void> deleteStudent(@PathVariable Long id) {
        baseDataService.deleteStudent(id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ 教师
    @GetMapping("/teachers")
    public List<AdminDtos.TeacherRow> teachers(@RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) Long collegeId) {
        return baseDataService.listTeachers(keyword, collegeId);
    }

    @PostMapping("/teachers")
    public AdminDtos.TeacherRow createTeacher(@Valid @RequestBody AdminDtos.TeacherUpsert request) {
        return baseDataService.createTeacher(request);
    }

    @PutMapping("/teachers/{id}")
    public AdminDtos.TeacherRow updateTeacher(@PathVariable Long id,
                                              @Valid @RequestBody AdminDtos.TeacherUpsert request) {
        return baseDataService.updateTeacher(id, request);
    }

    @DeleteMapping("/teachers/{id}")
    public ResponseEntity<Void> deleteTeacher(@PathVariable Long id) {
        baseDataService.deleteTeacher(id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ 课程
    @GetMapping("/courses")
    public List<AdminDtos.CourseRow> courses(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) Long collegeId) {
        return baseDataService.listCourses(keyword, collegeId);
    }

    @PostMapping("/courses")
    public AdminDtos.CourseRow createCourse(@Valid @RequestBody AdminDtos.CourseUpsert request) {
        return baseDataService.createCourse(request);
    }

    @PutMapping("/courses/{id}")
    public AdminDtos.CourseRow updateCourse(@PathVariable Long id, @Valid @RequestBody AdminDtos.CourseUpsert request) {
        return baseDataService.updateCourse(id, request);
    }

    @DeleteMapping("/courses/{id}")
    public ResponseEntity<Void> deleteCourse(@PathVariable Long id) {
        baseDataService.deleteCourse(id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ 账号
    @GetMapping("/users")
    public List<AdminDtos.UserRow> users(@RequestParam(required = false) String role,
                                         @RequestParam(required = false) String keyword) {
        return userService.listUsers(role, keyword);
    }

    @PostMapping("/users")
    public AdminDtos.UserRow createUser(@Valid @RequestBody AdminDtos.UserCreate request) {
        return userService.create(request);
    }

    @PutMapping("/users/{id}")
    public AdminDtos.UserRow updateUser(@PathVariable Long id, @Valid @RequestBody AdminDtos.UserUpdate request,
                                        @AuthenticationPrincipal AuthUser admin) {
        return userService.update(id, request, admin);
    }

    // ------------------------------------------------------------------ 成绩复查
    @GetMapping("/appeals")
    public List<StudentDtos.AppealRow> appeals(@RequestParam(required = false) String status) {
        return appealService.listForAdmin(status);
    }

    @PostMapping("/appeals/{id}/handle")
    public StudentDtos.AppealRow handleAppeal(@PathVariable Long id,
                                              @Valid @RequestBody StudentDtos.AppealHandleRequest request,
                                              @AuthenticationPrincipal AuthUser admin) {
        return appealService.handle(id, request, admin);
    }
}
