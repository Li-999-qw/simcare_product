package com.simcare.backend.modules.exams.controller;
import com.simcare.backend.modules.auth.entity.User;import com.simcare.backend.modules.exams.application.ExamResultsService;import com.simcare.backend.platform.web.ApiResponse;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/exam-results")
public class ExamResultsController {
 private final ExamResultsService service;public ExamResultsController(ExamResultsService s){service=s;}
 @GetMapping("/exams") public ApiResponse<?> exams(@RequestAttribute("currentUser")User u){return ApiResponse.ok(service.exams(u));}
 @GetMapping public ApiResponse<?> list(@RequestAttribute("currentUser")User u,@RequestParam long examId,@RequestParam(defaultValue="")String keyword,@RequestParam(defaultValue="")String status,@RequestParam(defaultValue="name")String sort,@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size){return ApiResponse.ok(service.list(u,examId,keyword,status,sort,page,size));}
 @GetMapping("/export") public ApiResponse<?> export(@RequestAttribute("currentUser")User u,@RequestParam long examId,@RequestParam(defaultValue="")String keyword,@RequestParam(defaultValue="")String status,@RequestParam(defaultValue="name")String sort){return ApiResponse.ok(service.export(u,examId,keyword,status,sort));}
 @GetMapping("/{id}") public ApiResponse<?> detail(@RequestAttribute("currentUser")User u,@PathVariable long id){return ApiResponse.ok(service.detail(u,id));}
 @GetMapping("/analytics") public ApiResponse<?> analytics(@RequestAttribute("currentUser")User u,@RequestParam long examId){return ApiResponse.ok(service.analytics(u,examId));}
}
