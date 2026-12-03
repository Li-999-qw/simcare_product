package com.simcare.backend.modules.cases.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.SeniorConsultationService;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/cases/{id}/practice/senior-consultation")
public class SeniorConsultationController {
 private final SeniorConsultationService service;
 public SeniorConsultationController(SeniorConsultationService service){this.service=service;}
 @PostMapping public ApiResponse<?> reply(@RequestAttribute("currentUser") User u,@PathVariable long id,@Valid @RequestBody SeniorConsultationService.Request request){return ApiResponse.ok(service.reply(u,id,request));}
}
