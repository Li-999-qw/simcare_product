package com.simcare.backend.modules.exams.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.exams.application.ManualScoreService;
import com.simcare.backend.modules.exams.dto.ManualScoreRequest;
import com.simcare.backend.platform.web.ApiResponse;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/exam-results/{id}/manual")
public class ManualScoreController {
 private final ManualScoreService service;
 public ManualScoreController(ManualScoreService service){this.service=service;}
 @GetMapping public ApiResponse<?> read(@RequestAttribute("currentUser")User u,@PathVariable long id){return ApiResponse.ok(service.read(u,id));}
 @PostMapping public ApiResponse<?> save(@RequestAttribute("currentUser")User u,@PathVariable long id,@RequestBody ManualScoreRequest request){return ApiResponse.ok(service.save(u,id,request));}
}
