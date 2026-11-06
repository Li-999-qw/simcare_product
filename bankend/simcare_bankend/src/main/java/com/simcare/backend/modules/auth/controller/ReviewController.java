package com.simcare.backend.modules.auth.controller;
import com.simcare.backend.modules.auth.application.ReviewService;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.ApiResponse;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/admin/reviews")
public class ReviewController {
    private final ReviewService service;
    public ReviewController(ReviewService service){this.service=service;}
    @GetMapping public ApiResponse<?> list(@RequestAttribute("currentUser") User actor,@RequestParam(defaultValue="PENDING") String status,@RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size){
        return ApiResponse.ok(service.list(actor,status,keyword,page,size));
    }
    @PostMapping("/{id}/{status}") public ApiResponse<?> decide(@RequestAttribute("currentUser") User actor,@PathVariable long id,@PathVariable String status){
        service.decide(actor,id,status);return ApiResponse.ok(null);
    }
}
