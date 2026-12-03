package com.simcare.backend.modules.exams;
import java.util.*;import java.io.*;import java.time.LocalDate;
import org.junit.jupiter.api.Test;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.jdbc.datasource.*;import org.springframework.transaction.support.TransactionTemplate;
import com.simcare.backend.modules.exams.mapper.ExamRepository;import com.simcare.backend.modules.exams.dto.ExamRequest;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="SIMCARE_PRACTICE_DB_TEST",matches="true")
class ExamDatabaseTest {
 @Test void persistsDatesOwnershipAndSoftDelete()throws Exception{Properties p=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){p.load(in);}DriverManagerDataSource ds=new DriverManagerDataSource("jdbc:mysql://172.19.126.82:3306/simcare_database?connectTimeout=5000",p.getProperty("SIMCARE_DB_USERNAME","root"),p.getProperty("SIMCARE_DB_PASSWORD"));JdbcTemplate db=new JdbcTemplate(ds);ExamRepository r=new ExamRepository(db);new TransactionTemplate(new DataSourceTransactionManager(ds)).execute(t->{ExamRequest q=new ExamRequest();q.name="考试验证_"+UUID.randomUUID();q.groupId=1L;q.caseId=1L;q.duration=60;q.endDate=LocalDate.of(2026,12,10);r.insert(-999,q);long id=db.queryForObject("SELECT id FROM exam_info WHERE exam_name=?",Long.class,q.name);assertEquals(1L,r.list(-999,q.name,1,10).get("total"));assertEquals(0L,r.list(-998,q.name,1,10).get("total"));assertEquals(0,r.update(-998,id,q));q.duration=90;assertEquals(1,r.update(-999,id,q));assertEquals(90,db.queryForObject("SELECT duration_minutes FROM exam_info WHERE id=?",Integer.class,id));assertEquals(1,r.delete(-999,id));assertEquals(0L,r.list(-999,q.name,1,10).get("total"));assertEquals(1,db.queryForObject("SELECT is_delete FROM exam_info WHERE id=?",Integer.class,id));t.setRollbackOnly();return null;});}
}
