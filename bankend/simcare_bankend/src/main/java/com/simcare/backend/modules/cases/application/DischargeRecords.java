package com.simcare.backend.modules.cases.application;
import com.simcare.backend.modules.cases.dto.PracticeSubmission;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import java.math.BigDecimal;
final class DischargeRecords {
 static final String[] EDUCATION={"diet","activity","monitoring","care","warning"};
 static void validate(PracticeSubmission r, boolean submitting){
  if(r.discharge==null)invalid("请填写出院记录");
  if(!r.examinations.isEmpty()||!r.applied.isEmpty()||!r.viewedReports.isEmpty())invalid("出院阶段请填写出院记录");
  if(r.discharge.followups.size()>20)invalid("随访不能超过20条");
  for(PracticeSubmission.Followup f:r.discharge.followups){if(f==null||blank(f.time)||blank(f.department))invalid("请填写随访时间及科室");if(!blank(f.pending)&&blank(f.owner))invalid("请填写待回报检查的跟进人员及结果获取方式");}
  for(String value:r.notes.values())if(value==null||value.length()>10000)invalid("记录不能超过10000字");
  for(Map<String,Object> order:r.orders){
   if(order==null)invalid("药物格式不正确");
   for(Map.Entry<String,Object> field:order.entrySet()){Object value=field.getValue();if("isDelete".equals(field.getKey())){if(!(value instanceof Boolean))invalid("删除状态不正确");}else if(value!=null&&(!(value instanceof String)||((String)value).length()>2000))invalid("药物字段格式不正确或过长");}
   if(!"药物医嘱".equals(order.get("kind"))||blank(Objects.toString(order.get("name"),"")))invalid("出院用药仅支持药物医嘱");
   if(Boolean.TRUE.equals(order.get("isDelete")))continue;
   if(!Arrays.asList("继续","调整","新增","停用").contains(order.get("reconciliation")))invalid("请选择用药调整状态");
   if(!"停用".equals(order.get("reconciliation"))){
    for(String field:Arrays.asList("medicineId","unit","route","frequency","duration"))if(blank(Objects.toString(order.get(field),"")))invalid("请完善出院用药剂量、途径、频次及疗程或停药条件");
    try{if(new BigDecimal(Objects.toString(order.get("dose"),"")).signum()<=0)invalid("药物剂量必须大于0");}catch(NumberFormatException e){invalid("药物剂量格式不正确");}
   }
  }
 }
 static boolean blank(String value){return value==null||value.trim().isEmpty();}
 static void invalid(String message){throw new ApiException(400,"DISCHARGE_INVALID",message);}
}
