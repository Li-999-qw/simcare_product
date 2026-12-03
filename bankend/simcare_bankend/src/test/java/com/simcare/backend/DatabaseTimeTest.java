package com.simcare.backend;

import java.io.*;
import java.util.Properties;
import java.time.*;
import java.util.UUID;
import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.modules.auth.mapper.UserRepository;
import com.simcare.backend.modules.auth.application.*;
import com.simcare.backend.modules.auth.dto.*;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.teaching.mapper.TeachingRepository;
import com.simcare.backend.modules.teaching.dto.GroupRequest;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@EnabledIfSystemProperty(named="case.db.integration", matches="true")
class DatabaseTimeTest {
    @Test void javaTimesDoNotDependOnDatabaseSessionTimezone() throws Exception {
        Properties config=new Properties();
        try(InputStream in=new FileInputStream("application-local.properties")) { config.load(in); }
        DriverManagerDataSource source=new DriverManagerDataSource(
            config.getProperty("SIMCARE_DB_URL","jdbc:mysql://172.19.126.82:3306/simcare_database?connectionTimeZone=%2B08:00&forceConnectionTimeZoneToSession=true"),
            config.getProperty("SIMCARE_DB_USERNAME","root"),config.getProperty("SIMCARE_DB_PASSWORD"));
        JdbcTemplate db=new JdbcTemplate(source);
        new TransactionTemplate(new DataSourceTransactionManager(source)).execute(status -> {
            status.setRollbackOnly();
            db.execute("SET SESSION time_zone='+00:00'");
            UserRepository users=new UserRepository(db);
            RegisterRequest request=new RegisterRequest();request.username="clock_"+UUID.randomUUID().toString().replace("-","");request.nickName="clock fixture";request.permissionId=200;
            User teacher=users.insert(request,"fixture-hash");
            assertCurrent(db,"sys_user",teacher.id,"create_time");
            assertCurrent(db,"sys_user",teacher.id,"update_time");
            User admin=new User(); admin.permissionId=300;
            admin.id=db.queryForObject("SELECT id FROM sys_user WHERE permission_id=300 AND is_delete=0 LIMIT 1",Long.class);
            new ReviewService(db).decide(admin,teacher.id,"APPROVED");
            assertCurrent(db,"sys_user",teacher.id,"reviewed_at");
            request.username="clock_"+UUID.randomUUID().toString().replace("-","");request.permissionId=100;
            User student=users.insert(request,"fixture-hash");
            LocalDateTime created=read(db,"sys_user",student.id,"create_time");
            AccountUpdate edit=new AccountUpdate();edit.name="updated fixture";
            new AccountService(db).update(admin,student.id,edit);
            assertEquals(created,read(db,"sys_user",student.id,"create_time"));
            assertCurrent(db,"sys_user",student.id,"update_time");
            TeachingRepository groups=new TeachingRepository(db);
            GroupRequest group=new GroupRequest();group.name="clock fixture";group.iconKey="group";
            long id=groups.create(teacher.id,group,null);
            assertCurrent(db,"teaching_group",id,"create_time");
            assertTrue(Math.abs(Duration.between(Instant.parse(groups.detail(teacher.id,id).createdAt),Instant.now()).getSeconds())<10);
            groups.update(teacher.id,id,group,null);
            groups.add(id,student.id);
            long membership=db.queryForObject("SELECT id FROM teaching_group_student WHERE teaching_group_id=?",Long.class,id);
            assertCurrent(db,"teaching_group_student",membership,"create_time");
            groups.remove(id,student.id);
            assertCurrent(db,"teaching_group_student",membership,"update_time");
            groups.add(id,student.id);
            assertCurrent(db,"teaching_group_student",membership,"create_time");
            groups.delete(teacher.id,id);
            assertCurrent(db,"teaching_group",id,"update_time");
            new AccountService(db).remove(admin,student.id);
            assertCurrent(db,"sys_user",student.id,"update_time");
            return null;
        });
    }
    static LocalDateTime read(JdbcTemplate db,String table,Object id,String field) {
        return db.queryForObject("SELECT "+field+" FROM "+table+" WHERE id=?",(rs,n)->rs.getObject(1,LocalDateTime.class),id);
    }
    static void assertCurrent(JdbcTemplate db,String table,Object id,String field) {
        assertTrue(Math.abs(Duration.between(read(db,table,id,field),BeijingTime.now()).getSeconds())<10,table+"."+field+" must be current Beijing time");
    }
}
