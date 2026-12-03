package com.simcare.backend.modules.exams.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.exams.application.ExamService;
import com.simcare.backend.modules.exams.dto.ExamRequest;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/exams")
public class ExamController {
 private final ExamService service;
 public ExamController(ExamService service){this.service=service;}
 @GetMapping public ApiResponse<?> list(@RequestAttribute("currentUser") User u,@RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size){return ApiResponse.ok(service.list(u,keyword,page,size));}
 @GetMapping("/options/groups") public ApiResponse<?> groups(@RequestAttribute("currentUser") User u,@RequestParam(defaultValue="") String keyword){return ApiResponse.ok(service.options(u,true,keyword));}
 @GetMapping("/options/cases") public ApiResponse<?> cases(@RequestAttribute("currentUser") User u,@RequestParam(defaultValue="") String keyword){return ApiResponse.ok(service.options(u,false,keyword));}
 @PostMapping public ApiResponse<?> create(@RequestAttribute("currentUser") User u,@Valid @RequestBody ExamRequest r){service.save(u,null,r);return ApiResponse.ok(null);}
 @PutMapping("/{id}") public ApiResponse<?> update(@RequestAttribute("currentUser") User u,@PathVariable long id,@Valid @RequestBody ExamRequest r){service.save(u,id,r);return ApiResponse.ok(null);}
 @DeleteMapping("/{id}") public ApiResponse<?> delete(@RequestAttribute("currentUser") User u,@PathVariable long id){service.delete(u,id);return ApiResponse.ok(null);}
}
