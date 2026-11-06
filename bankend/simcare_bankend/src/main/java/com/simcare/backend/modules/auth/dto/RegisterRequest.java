package com.simcare.backend.modules.auth.dto;
import javax.validation.constraints.*;
public class RegisterRequest {
    @NotBlank @Size(max=64) public String username;
    @NotBlank @Size(max=72) public String password;
    @NotBlank @Size(max=72) public String confirmPassword;
    @NotBlank @Size(max=64) public String nickName;
    @NotNull public Integer permissionId;
    @Size(max=64) public String studyId;
    @Pattern(regexp="^(MALE|FEMALE|UNDISCLOSED)?$") public String gender;
    @Size(max=32) public String phone;
    @Size(max=128) public String major;
    @Size(max=500) public String note;
}
