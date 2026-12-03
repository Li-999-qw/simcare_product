package com.simcare.backend.modules.auth.controller;
import com.simcare.backend.modules.auth.application.AccountService;
import com.simcare.backend.modules.auth.dto.AccountUpdate;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/accounts")
public class AccountController {
    private final AccountService service;
    public AccountController(AccountService service){this.service=service;}
    @GetMapping public ApiResponse<?> list(@RequestAttribute("currentUser") User actor,@RequestParam(required=false) Integer role,
        @RequestParam(defaultValue="") String name,@RequestParam(defaultValue="") String username,@RequestParam(defaultValue="") String studyId,
        @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size){
        return ApiResponse.ok(service.list(actor,role,name,username,studyId,page,size));
    }
    @GetMapping("/{id}") public ApiResponse<?> detail(@RequestAttribute("currentUser") User actor,@PathVariable long id){
        return ApiResponse.ok(service.detail(actor,id));
    }
    @PutMapping("/{id}") public ApiResponse<?> update(@RequestAttribute("currentUser") User actor,@PathVariable long id,@Valid @RequestBody AccountUpdate data){
        service.update(actor,id,data);return ApiResponse.ok(null);
    }
    @DeleteMapping("/{id}") public ApiResponse<?> remove(@RequestAttribute("currentUser") User actor,@PathVariable long id){
        service.remove(actor,id);return ApiResponse.ok(null);
    }
}
