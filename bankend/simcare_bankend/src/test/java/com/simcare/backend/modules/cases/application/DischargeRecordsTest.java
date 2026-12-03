package com.simcare.backend.modules.cases.application;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.PracticeRepository;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DischargeRecordsTest {
 PracticeSubmission request(){PracticeSubmission r=new PracticeSubmission();r.stageIndex=3;r.discharge=new PracticeSubmission.Discharge();PracticeSubmission.Diagnosis d=new PracticeSubmission.Diagnosis();d.id="1";d.name="待排诊断";d.primary=true;r.discharge.diagnoses.add(d);return r;}
 @Test void allowsSubmissionWithoutDischargeDiagnosis(){PracticeSubmission r=new PracticeSubmission();r.stageIndex=3;r.discharge=new PracticeSubmission.Discharge();assertDoesNotThrow(()->DischargeRecords.validate(r,true));assertEquals("practice_stage_four_",PracticeRepository.prefix(3));}
 @Test void pendingResultsNeedAnOwner(){PracticeSubmission r=request();PracticeSubmission.Followup f=new PracticeSubmission.Followup();f.time="一周后";f.department="门诊";f.pending="病理";r.discharge.followups.add(f);assertThrows(ApiException.class,()->DischargeRecords.validate(r,false));f.owner="门诊医生，电话告知";assertDoesNotThrow(()->DischargeRecords.validate(r,false));}
 @Test void stoppedMedicineIsNotAnActivePrescription(){PracticeSubmission r=request();Map<String,Object> m=new LinkedHashMap<>();m.put("kind","药物医嘱");m.put("name","测试药");m.put("reconciliation","停用");r.orders.add(m);assertDoesNotThrow(()->DischargeRecords.validate(r,false));m.put("reconciliation","继续");assertThrows(ApiException.class,()->DischargeRecords.validate(r,false));}
}
