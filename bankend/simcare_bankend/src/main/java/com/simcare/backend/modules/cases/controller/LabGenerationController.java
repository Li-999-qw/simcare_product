package com.simcare.backend.modules.cases.controller;

import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.LabGenerationService;
import com.simcare.backend.modules.cases.dto.LabGenerationRequest;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cases/lab-items")
public class LabGenerationController {
    private final LabGenerationService service;
    public LabGenerationController(LabGenerationService service) { this.service=service; }
    @PostMapping("/generate")
    public ApiResponse<?> generate(@RequestAttribute("currentUser") User user,@Valid @RequestBody LabGenerationRequest request) {
        return ApiResponse.ok(service.generate(user,request));
    }
}
