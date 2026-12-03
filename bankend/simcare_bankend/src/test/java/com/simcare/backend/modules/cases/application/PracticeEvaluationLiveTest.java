package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.env.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.*;
import java.io.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@EnabledIfEnvironmentVariable(named="SIMCARE_EVALUATION_LIVE_TEST",matches="true")
class PracticeEvaluationLiveTest {
 @Test void evaluatesUsingConfiguredBailianAndRecordsPrompt()throws Exception{
  Properties local=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){local.load(in);}
  YamlPropertiesFactoryBean yaml=new YamlPropertiesFactoryBean();yaml.setResources(new FileSystemResource("src/main/resources/application.yml"),new FileSystemResource("application.yml"));
  StandardEnvironment env=new StandardEnvironment();env.getPropertySources().addFirst(new PropertiesPropertySource("local",local));env.getPropertySources().addFirst(new PropertiesPropertySource("qwen",yaml.getObject()));
  JdbcTemplate db=new JdbcTemplate(new DriverManagerDataSource("jdbc:mysql://172.19.126.82:3306/simcare_database?connectTimeout=5000",local.getProperty("SIMCARE_DB_USERNAME","root"),local.getProperty("SIMCARE_DB_PASSWORD")));
  User actor=new User();actor.id=db.queryForObject("SELECT create_user_id FROM case_desing_info WHERE is_delete=0 ORDER BY id LIMIT 1",Long.class);actor.permissionId=200;
  CaseDraft draft=new CaseDraft();CaseDraft.Scene scene=new CaseDraft.Scene();scene.id="1";scene.name="实时评价联调";draft.scenes.add(scene);
  CaseDraft.Score score=new CaseDraft.Score();score.id="1";score.stage=1;score.name="主诉记录";score.dimension="问诊";score.value="5";score.detail="记录症状、部位和持续时间";score.full="三项完整得5分";score.partial="遗漏一项得3分";score.zero="未记录得0分";draft.scores.add(score);
  PracticeEvaluationRequest request=new PracticeEvaluationRequest();request.sceneId="1";request.notes.put("complaint","胸口疼痛持续20分钟");
  CaseService cases=mock(CaseService.class);when(cases.evaluationDetail(eq(actor),eq(1L),any())).thenReturn(draft);CaseRepository repository=mock(CaseRepository.class);when(repository.bodyItems()).thenReturn(Collections.emptyList());
  PromptLogRepository logs=spy(new PromptLogRepository(db));
  PracticeEvaluationService service=new PracticeEvaluationService(cases,repository,logs,new ObjectMapper(),env);
  long start=System.nanoTime();Map<String,Object> result=service.evaluate(actor,1,request);long firstMs=(System.nanoTime()-start)/1000000;
  start=System.nanoTime();assertEquals(result,service.evaluate(actor,1,request));long repeatedMs=(System.nanoTime()-start)/1000000;
  verify(logs,times(1)).startEvaluation(eq(actor.id),anyString());
  System.out.println("Synthetic AI evaluation (ms): first="+firstMs+", cached="+repeatedMs);
  assertEquals(1,((List<?>)result.get("items")).size());assertEquals("5",result.get("maxTotal"));
  assertTrue(db.queryForObject("SELECT COUNT(*) FROM log_promot WHERE promot_type_id=2026112403 AND user_id=? AND note='SUCCESS' AND is_delete=0",Integer.class,actor.id)>0);
 }
}
