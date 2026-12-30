package com.campus.grade.controller;

import com.campus.grade.dto.AdminDtos;
import com.campus.grade.dto.TeacherDtos;
import com.campus.grade.security.AuthUser;
import com.campus.grade.service.GradeService;
import com.campus.grade.service.OfferingService;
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
@RequestMapping("/api/admin/offerings")
public class AdminOfferingController {

    private final OfferingService offeringService;
    private final GradeService gradeService;

    public AdminOfferingController(OfferingService offeringService, GradeService gradeService) {
        this.offeringService = offeringService;
        this.gradeService = gradeService;
    }

    @GetMapping
    public List<AdminDtos.OfferingRow> list(@RequestParam(required = false) Long termId,
                                            @RequestParam(required = false) Long classGroupId,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String state) {
        return offeringService.listForAdmin(termId, classGroupId, keyword, state);
    }

    @GetMapping("/{id}")
    public AdminDtos.OfferingDetail detail(@PathVariable Long id) {
        return offeringService.getDetailForAdmin(id);
    }

    @GetMapping("/{id}/grades")
    public List<TeacherDtos.GradeRow> grades(@PathVariable Long id) {
        return gradeService.listGradesForAdmin(id);
    }

    @PostMapping
    public AdminDtos.OfferingRow create(@Valid @RequestBody AdminDtos.OfferingUpsert request,
                                        @AuthenticationPrincipal AuthUser admin) {
        return offeringService.create(request, admin.id());
    }

    @PutMapping("/{id}")
    public AdminDtos.OfferingRow update(@PathVariable Long id, @Valid @RequestBody AdminDtos.OfferingUpsert request,
                                        @AuthenticationPrincipal AuthUser admin) {
        return offeringService.update(id, request, admin.id());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        offeringService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/publish")
    public AdminDtos.OfferingRow publish(@PathVariable Long id, @AuthenticationPrincipal AuthUser admin) {
        return gradeService.publish(id, admin);
    }

    @PostMapping("/{id}/reject")
    public AdminDtos.OfferingRow reject(@PathVariable Long id, @Valid @RequestBody AdminDtos.RejectRequest request,
                                        @AuthenticationPrincipal AuthUser admin) {
        return gradeService.reject(id, request, admin);
    }
}
