package com.simcare.backend.modules.cases.dto;
import java.util.*;
import javax.validation.Valid;
import javax.validation.constraints.*;
public class PracticeSubmission {
    @NotNull @Pattern(regexp="[a-fA-F0-9-]{36}") public String attemptKey;
    @Min(0) @Max(19) public int stageIndex;
    @Min(0) public int caseVersion;
    @NotNull @Pattern(regexp="[1-9][0-9]{0,18}") public String sceneId;
    @NotNull @Size(max=30) public Map<String,String> notes=new LinkedHashMap<>();
    @NotNull @Size(max=200) @Valid public List<Exam> examinations=new ArrayList<>();
    @NotNull @Size(max=30) public List<@NotNull @Min(0) @Max(29) Integer> applied=new ArrayList<>();
    @NotNull @Size(max=200) public List<Map<String,Object>> orders=new ArrayList<>();
    @NotNull @Size(max=500) @Valid public List<Dialogue> dialogues=new ArrayList<>();
    @NotNull @Size(max=30) public List<@NotNull @Min(0) @Max(29) Integer> viewedReports=new ArrayList<>();
    @Size(max=300) public Map<@Size(max=120) String,@Size(max=40) String> operationTimes=new LinkedHashMap<>();
    @Valid public Discharge discharge;
    public static class Discharge {
        @NotNull @Size(max=20) @Valid public List<Diagnosis> diagnoses=new ArrayList<>();
        @NotNull @Size(max=20) @Valid public List<Followup> followups=new ArrayList<>();
        public boolean confirmed;
    }
    public static class Diagnosis {
        @NotBlank @Size(max=100) public String id;
        @NotBlank @Size(max=500) public String name;
        public boolean primary;
    }
    public static class Followup {
        @NotBlank @Size(max=100) public String id;
        @NotBlank @Size(max=1000) public String time;
        @NotBlank @Size(max=1000) public String department;
        @Size(max=1000) public String tests;
        @Size(max=1000) public String purpose;
        @Size(max=1000) public String pending;
        @Size(max=1000) public String owner;
    }
    public static class Dialogue {
        @Size(max=40) public String occurredAt;
        @NotBlank @Size(max=4000) public String question;
        @NotBlank @Size(max=4000) public String answer;
    }
    public static class Exam {
        @NotBlank @Size(max=40) public String performedAt;
        @NotNull @Size(min=1,max=500) public List<@NotNull @Pattern(regexp="[1-9][0-9]{0,18}") String> itemIds=new ArrayList<>();
    }
}
