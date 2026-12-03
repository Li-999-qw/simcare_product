package com.simcare.backend.modules.exams;
import java.util.*;import java.io.*;
import org.junit.jupiter.api.Test;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.jdbc.datasource.DriverManagerDataSource;
import com.simcare.backend.modules.exams.mapper.*;
@EnabledIfEnvironmentVariable(named="SIMCARE_PRACTICE_DB_TEST",matches="true")
class ExamAnalyticsTimingTest {
 @Test void measureReadOnly() throws Exception {
 Properties p=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){p.load(in);}
 com.zaxxer.hikari.HikariDataSource ds=new com.zaxxer.hikari.HikariDataSource();ds.setJdbcUrl("jdbc:mysql://172.19.126.82:3306/simcare_database?connectTimeout=5000");ds.setUsername(p.getProperty("SIMCARE_DB_USERNAME","root"));ds.setPassword(p.getProperty("SIMCARE_DB_PASSWORD"));ds.setMaximumPoolSize(2);
 JdbcTemplate db=new JdbcTemplate(ds);
 Map<String,Object> e=db.queryForMap("SELECT id,create_user_id FROM exam_info WHERE exam_name=? AND is_delete=0 LIMIT 1","胸痛诊断考试1127");
 ExamResultsRepository repo=new ExamResultsRepository(db,new StudentExamRepository(db));
 long exam=((Number)e.get("id")).longValue(),owner=((Number)e.get("create_user_id")).longValue();
 for(int n=0;n<3;n++) {
 long t=System.nanoTime();repo.exams(owner);long a=System.nanoTime();
 List<Map<String,Object>> rows=repo.rows(owner,exam);long b=System.nanoTime();Set<String> eligible=new HashSet<>();for(Map<String,Object> r:rows)if("SUCCEEDED".equals(r.get("aiScoreStatus")))eligible.add(String.valueOf(r.get("attemptId")));
 List<Map<String,Object>> items=repo.analytics(owner,exam,eligible);long c=System.nanoTime();
 System.out.println("TIMING examsMs="+(a-t)/1000000+" rowsMs="+(b-a)/1000000+" analyticsMs="+(c-b)/1000000+" students="+rows.size()+" scoreItems="+items.size());
 }
 }
}
