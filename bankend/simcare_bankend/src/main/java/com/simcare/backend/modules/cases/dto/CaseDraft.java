package com.simcare.backend.modules.cases.dto;
import java.util.*;
import javax.validation.Valid;
import javax.validation.constraints.*;
public class CaseDraft  {
    @Min(0) @Max(1) public int identityVersion;
    @NotNull @Valid public Info info=new Info();
    @NotNull @Valid public Patient patient=new Patient();
    @NotNull @Size(min=1,max=20) @Valid public List<Scene> scenes=new ArrayList<>();
    @NotNull @Size(min=1,max=100) @Valid public List<Score> scores=new ArrayList<>();
    @NotNull @Size(max=500) @Valid public List<BodyValue> bodyValues=new ArrayList<>();
    @Min(0) public int version;
    public static class Info  {
        @NotBlank @Size(max=200) public String name;
        @NotBlank @Size(max=100) public String subject;
        @NotBlank @Pattern(regexp="INTERNAL|SURGERY|OBGYN|PEDIATRICS|EMERGENCY|OTHER") public String type;
        @Size(max=200) public String diagnosis;
        @Size(max=500) public String keywords;
        @NotBlank @Size(max=10000) public String objectives;
        @NotBlank @Size(max=10000) public String overview;
        @Min(1) @Max(1440) public Integer duration;
        @Size(max=1024) public String cover;
    }
    public static class Patient  {
        @NotBlank @Size(max=100) public String name;
        @Min(0) @Max(150) public Integer age;
        @NotNull @Min(0) @Max(2) public Integer gender=0;
        @Pattern(regexp="^$|[0-9]{1,3}(\\.[0-9]{1,2})?") public String height;
        @Pattern(regexp="^$|[0-9]{1,3}(\\.[0-9]{1,2})?") public String weight;
        @Size(max=50) public String nationality;
        @Size(max=100) public String profession;
        @Size(max=10000) public String maritalStatus;
        @Size(max=500) public String residence;
        @Size(max=1024) public String photo;
        @NotBlank @Size(max=10000) public String complaint;
        @Size(max=10000) public String background,information,illnessHistory,pastHistory,personalHistory,familyHistory,allergyHistory;
    }
    public static class Scene  {
        @Pattern(regexp="[1-9][0-9]{0,18}") public String id;
        @NotNull @Size(max=30) @Valid public List<ReportDraft> reports=new ArrayList<>();
        @NotBlank @Size(max=100) public String name;
        @Size(max=1024) public String image;
        @NotBlank @Size(max=10000) public String status;
        @Size(max=10000) public String opening,teaching;
    }
    public static class Score  {
        @Pattern(regexp="[1-9][0-9]{0,18}") public String id;
        public boolean safetyCritical;
        @Size(max=100) public String targetStage;
        @NotBlank @Size(max=50) public String dimension;
        @NotBlank @Size(max=200) public String name;
        @NotBlank @Pattern(regexp="[0-9]{1,3}(\\.[0-9]{1,2})?") public String value;
        @Min(1) @Max(20) public int stage;
        @NotBlank @Size(max=10000) public String detail;
        @Size(max=10000) public String full,partial,zero;
    }
    public static class BodyValue  {
        @NotBlank @Pattern(regexp="[1-9][0-9]{0,18}") public String itemId;
        @NotNull @Size(max=255) public String value;
    }
}
