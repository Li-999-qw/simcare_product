package com.simcare.backend.modules.exams;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;import java.math.BigDecimal;
import com.simcare.backend.modules.exams.application.ManualScoreService;
import com.simcare.backend.modules.exams.dto.ManualScoreRequest;
import com.simcare.backend.platform.web.ApiException;
class ManualScoreValidationTest {
 Map<String,Object> data(){Map<String,Object> rule=new HashMap<>();rule.put("id","12");rule.put("maxScore",5);Map<String,Object> stage=new HashMap<>();stage.put("index",0);stage.put("status","SUCCEEDED");stage.put("items",Collections.singletonList(rule));return Collections.singletonMap("feedback",Collections.singletonMap("stages",Collections.singletonList(stage)));}
 ManualScoreRequest request(String score){ManualScoreRequest r=new ManualScoreRequest();r.version=0;r.items=new ArrayList<>();ManualScoreRequest.Item i=new ManualScoreRequest.Item();i.stage=0;i.id="12";i.score=new BigDecimal(score);r.items.add(i);return r;}
 @Test void zeroIsValidButInvalidValuesAndMissingOrDuplicateItemsAreRejected(){
  assertEquals(1,ManualScoreService.validate(request("0"),data()).size());
  for(String value:Arrays.asList("-1","6","1.001"))assertThrows(ApiException.class,()->ManualScoreService.validate(request(value),data()));
  ManualScoreRequest r=request("2");r.items.clear();assertThrows(ApiException.class,()->ManualScoreService.validate(r,data()));
  ManualScoreRequest duplicate=request("2");duplicate.items.add(duplicate.items.get(0));assertThrows(ApiException.class,()->ManualScoreService.validate(duplicate,data()));
  ManualScoreRequest unknown=request("2");unknown.items.get(0).stage=3;assertThrows(ApiException.class,()->ManualScoreService.validate(unknown,data()));
 }
}
