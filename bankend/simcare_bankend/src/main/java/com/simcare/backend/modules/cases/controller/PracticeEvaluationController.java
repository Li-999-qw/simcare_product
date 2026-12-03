package com.simcare.backend.modules.cases.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.PracticeEvaluationService;
import com.simcare.backend.modules.cases.dto.PracticeEvaluationRequest;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/cases/{id}/practice")
public class PracticeEvaluationController {
    private final PracticeEvaluationService service;
    public PracticeEvaluationController(PracticeEvaluationService service){this.service=service;}
    @PostMapping("/evaluation")
    public ApiResponse<?> evaluate(@RequestAttribute("currentUser") User actor,@PathVariable long id,@Valid @RequestBody PracticeEvaluationRequest request){return ApiResponse.ok(service.evaluate(actor,id,request));}
}
