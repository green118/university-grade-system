package com.campus.grade.controller;

import com.campus.grade.dto.CommonDtos;
import com.campus.grade.repository.BaseDataRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api")
public class CommonController {

    private final BaseDataRepository baseDataRepository;

    public CommonController(BaseDataRepository baseDataRepository) {
        this.baseDataRepository = baseDataRepository;
    }

    @GetMapping("/health")
    public CommonDtos.HealthResponse health() {
        return new CommonDtos.HealthResponse("UP", "campus-grade-management", LocalDateTime.now());
    }

    @GetMapping("/common/terms")
    public List<CommonDtos.TermOption> terms() {
        return baseDataRepository.listTermOptions();
    }
}
