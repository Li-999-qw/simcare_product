package com.simcare.backend.modules.auth.dto;
import javax.validation.constraints.*;
public class AccountUpdate {
    @NotBlank @Size(max=64) public String name;
    @Size(max=64) public String studyId;
    @Size(max=128) public String major;
    @Size(max=32) public String phone;
    @Size(max=500) public String note;
    @Pattern(regexp="^(MALE|FEMALE|UNDISCLOSED)?$") public String gender;
    @Size(min=8,max=72) public String password;
    @Size(max=72) public String confirmPassword;
}
