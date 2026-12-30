package com.campus.grade.controller;

import com.campus.grade.dto.AdminDtos;
import com.campus.grade.dto.TeacherDtos;
import com.campus.grade.exception.ApiException;
import com.campus.grade.security.AuthUser;
import com.campus.grade.service.GradeService;
import com.campus.grade.service.OfferingService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/teacher")
public class TeacherController {

    private final OfferingService offeringService;
    private final GradeService gradeService;

    public TeacherController(OfferingService offeringService, GradeService gradeService) {
        this.offeringService = offeringService;
        this.gradeService = gradeService;
    }

    private Long teacherId(AuthUser user) {
        if (user.refId() == null) {
            throw ApiException.forbidden("当前账号未绑定教师档案");
        }
        return user.refId();
    }

    @GetMapping("/dashboard")
    public TeacherDtos.TeacherDashboard dashboard(@AuthenticationPrincipal AuthUser user) {
        return offeringService.getTeacherDashboard(teacherId(user));
    }

    @GetMapping("/offerings")
    public List<AdminDtos.OfferingRow> offerings(@RequestParam(required = false) Long termId,
                                                 @AuthenticationPrincipal AuthUser user) {
        return offeringService.listForTeacher(teacherId(user), termId);
    }

    @GetMapping("/offerings/{id}")
    public AdminDtos.OfferingDetail detail(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        return offeringService.getDetailForTeacher(id, teacherId(user));
    }

    @GetMapping("/offerings/{id}/grades")
    public List<TeacherDtos.GradeRow> grades(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        return gradeService.listGradesForTeacher(id, user);
    }

    @PutMapping("/offerings/{offeringId}/grades/{gradeId}")
    public TeacherDtos.GradeRow saveGrade(@PathVariable Long offeringId, @PathVariable Long gradeId,
                                          @Valid @RequestBody TeacherDtos.GradeUpdateRequest request,
                                          @AuthenticationPrincipal AuthUser user) {
        return gradeService.saveGrade(offeringId, gradeId, request, user);
    }

    @PostMapping("/offerings/{id}/submit")
    public AdminDtos.OfferingRow submit(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        return gradeService.submit(id, user);
    }
}
