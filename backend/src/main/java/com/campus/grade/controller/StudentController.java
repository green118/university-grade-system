package com.campus.grade.controller;

import com.campus.grade.dto.StudentDtos;
import com.campus.grade.security.AuthUser;
import com.campus.grade.service.AppealService;
import com.campus.grade.service.StudentService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/student")
public class StudentController {

    private final StudentService studentService;
    private final AppealService appealService;

    public StudentController(StudentService studentService, AppealService appealService) {
        this.studentService = studentService;
        this.appealService = appealService;
    }

    @GetMapping("/dashboard")
    public StudentDtos.StudentDashboard dashboard(@AuthenticationPrincipal AuthUser user) {
        return studentService.getDashboard(user);
    }

    @GetMapping("/grades")
    public List<StudentDtos.StudentGradeRow> grades(@RequestParam(required = false) Long termId,
                                                    @AuthenticationPrincipal AuthUser user) {
        return studentService.listGrades(user, termId);
    }

    @GetMapping("/transcript")
    public StudentDtos.TranscriptResponse transcript(@AuthenticationPrincipal AuthUser user) {
        return studentService.getTranscript(user);
    }

    @GetMapping("/appeals")
    public List<StudentDtos.AppealRow> appeals(@AuthenticationPrincipal AuthUser user) {
        return appealService.listForStudent(studentService.requireStudentId(user));
    }

    @PostMapping("/appeals")
    public StudentDtos.AppealRow createAppeal(@Valid @RequestBody StudentDtos.AppealCreateRequest request,
                                              @AuthenticationPrincipal AuthUser user) {
        return appealService.create(studentService.requireStudentId(user), request);
    }
}
