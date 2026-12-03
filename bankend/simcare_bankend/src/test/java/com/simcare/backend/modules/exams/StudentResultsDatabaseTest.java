package com.simcare.backend.modules.exams;
import java.util.*;import java.io.*;
import org.junit.jupiter.api.Test;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.jdbc.datasource.DriverManagerDataSource;
import com.simcare.backend.modules.exams.mapper.StudentExamRepository;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="SIMCARE_PRACTICE_DB_TEST",matches="true")
class StudentResultsDatabaseTest {
 @Test void ownResultsAndNoResultsForUnknownStudent() throws Exception {
 Properties p=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){p.load(in);}
 JdbcTemplate db=new JdbcTemplate(new DriverManagerDataSource("jdbc:mysql://172.19.126.82:3306/simcare_database?connectTimeout=5000",p.getProperty("SIMCARE_DB_USERNAME","root"),p.getProperty("SIMCARE_DB_PASSWORD")));
 StudentExamRepository repo=new StudentExamRepository(db);
 assertTrue(((List<?>)repo.results(-99999).get("exams")).isEmpty());
 List<Long> students=db.queryForList("SELECT DISTINCT student_id FROM exam_attempt WHERE status='COMPLETED' AND is_delete=0 LIMIT 2",Long.class);
 for(long student:students){
 Map<String,Object> result=repo.results(student);Set<String> ids=new HashSet<>();
 for(Object value:(List<?>)result.get("exams")){Map<?,?> row=(Map<?,?>)value;ids.add(String.valueOf(row.get("id")));
 if("COMPLETED".equals(row.get("status")))assertTrue(db.queryForObject("SELECT COUNT(*) FROM exam_attempt WHERE student_id=? AND exam_id=? AND status='COMPLETED' AND is_delete=0",Long.class,student,row.get("id"))>0);
 }
 for(Object value:(List<?>)result.get("dimensions")){Map<?,?> row=(Map<?,?>)value;assertTrue(ids.contains(String.valueOf(row.get("examId"))));assertNotNull(row.get("score"));}
 }
 }
}
