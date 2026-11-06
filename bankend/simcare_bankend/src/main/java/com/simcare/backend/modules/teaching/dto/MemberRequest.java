package com.simcare.backend.modules.teaching.dto;

import java.util.List;
import javax.validation.constraints.*;
public class MemberRequest {
    @NotEmpty @Size(max=100)
    public List<@NotBlank @Pattern(regexp="[0-9]{1,19}") String> studentIds;
}
