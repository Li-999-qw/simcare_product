package com.simcare.backend.modules.auth.dto;
import javax.validation.constraints.*;
public class LoginRequest {
    @NotBlank @Size(max=64) public String username;
    @NotBlank @Size(max=72) public String password;
    @NotBlank @Pattern(regexp="[a-f0-9]{32}") public String captchaId;
    @NotBlank @Pattern(regexp="[0-9]{4}") public String captchaCode;
}
