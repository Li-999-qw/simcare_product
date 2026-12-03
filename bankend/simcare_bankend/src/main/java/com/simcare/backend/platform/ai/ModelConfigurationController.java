package com.simcare.backend.platform.ai;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.*;
@RestController
@RequestMapping("/api/v1/admin/model-config")
public class ModelConfigurationController {
 private final ModelConfiguration service;
 public ModelConfigurationController(ModelConfiguration service){this.service=service;}
 private void check(User user){if(user==null||user.deleted||user.permissionId!=300)throw new ApiException(403,"ADMIN_REQUIRED","仅管理员可配置模型");}
 @GetMapping public ApiResponse<?> get(@RequestAttribute("currentUser") User user){check(user);return ApiResponse.ok(service.status());}
 @PutMapping public ApiResponse<?> save(@RequestAttribute("currentUser") User user,@RequestBody Map<String,String> body){check(user);return ApiResponse.ok(service.save(body.get("selected")));}
}
