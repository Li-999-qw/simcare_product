package com.simcare.backend.modules.cases.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.PracticeService;
import com.simcare.backend.modules.cases.dto.PracticeSubmission;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/cases/{id}/practice")
public class PracticeController {
    private final PracticeService service;
    public PracticeController(PracticeService service){this.service=service;}
    @PostMapping("/stages")
    public ApiResponse<?> submit(@RequestAttribute("currentUser") User actor,@PathVariable long id,@Valid @RequestBody PracticeSubmission request){return ApiResponse.ok(service.submit(actor,id,request));}
}
