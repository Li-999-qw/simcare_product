package com.simcare.backend.modules.auth.application;

import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.modules.auth.dto.AccountUpdate;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AccountService {
    private final JdbcTemplate jdbc;
    private static final String VISIBLE="is_delete=0 AND (permission_id=100 OR (permission_id=200 AND review_status IN ('APPROVED','EXEMPT')))";
    private static final String SCOPE=" FROM sys_user WHERE "+VISIBLE;
    private static final String COLUMNS="SELECT CAST(id AS CHAR) id,nick_name name,permission_id roleId,username,study_id studyId,major";
    public AccountService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    private void authorize(User actor){
        if(actor.permissionId!=300 || actor.deleted) throw new ApiException(403,"ADMIN_REQUIRED","仅管理员可管理账号");
    }
    private String pattern(String input){
        if(input.length()>128) throw new ApiException(400,"INVALID_FILTER","查询条件过长");
        return "%"+input.trim().replace("!","!!").replace("%","!%").replace("_","!_")+"%";
    }
    public Map<String,Object> list(User actor,Integer role,String name,String username,String studyId,int page,int size){
        authorize(actor);
        if(page<1 || size<1 || size>100 || (role!=null && role!=100 && role!=200))
            throw new ApiException(400,"INVALID_FILTER","分页或角色参数无效");
        String where=SCOPE+" AND nick_name LIKE ? ESCAPE '!' AND username LIKE ? ESCAPE '!' AND COALESCE(study_id,'') LIKE ? ESCAPE '!'";
        List<Object> args=new ArrayList<>(Arrays.asList(pattern(name),pattern(username),pattern(studyId)));
        if(role!=null){where+=" AND permission_id=?";args.add(role);}
        Map<String,Object> data=new LinkedHashMap<>();
        data.put("stats",jdbc.queryForMap("SELECT COUNT(*) total,COUNT(CASE WHEN permission_id=100 THEN 1 END) students,COUNT(CASE WHEN permission_id=200 THEN 1 END) teachers"+SCOPE));
        data.put("total",jdbc.queryForObject("SELECT COUNT(*)"+where,Long.class,args.toArray()));
        data.put("page",page);data.put("size",size);
        args.add(size);args.add((page-1L)*size);
        data.put("items",jdbc.queryForList(COLUMNS+", DATE_FORMAT(CONVERT_TZ(create_time,'+08:00','+00:00'),'%Y-%m-%dT%H:%i:%sZ') createdAt, CASE WHEN phone IS NULL OR phone='' THEN NULL WHEN CHAR_LENGTH(phone)<7 THEN '****' ELSE CONCAT(LEFT(phone,3),'****',RIGHT(phone,4)) END phone"+where+" ORDER BY create_time DESC,id DESC LIMIT ? OFFSET ?",args.toArray()));
        return data;
    }
    public Map<String,Object> detail(User actor,long id){
        authorize(actor);
        List<Map<String,Object>> result=jdbc.queryForList(COLUMNS+",phone,gender,note"+SCOPE+" AND id=?",id);
        if(result.isEmpty()) throw missing();
        return result.get(0);
    }
    public void update(User actor,long id,AccountUpdate data){
        authorize(actor);
        String hash=null;
        if(!Objects.equals(data.password,data.confirmPassword) || (data.password!=null && data.password.getBytes(StandardCharsets.UTF_8).length>72))
            throw new ApiException(400,"INVALID_PASSWORD","请确认两次密码一致且不超过72字节");
        if(data.password!=null) hash=BCrypt.hashpw(data.password,BCrypt.gensalt(12));
        int changed=jdbc.update("UPDATE sys_user SET update_time=?,nick_name=?,study_id=?,major=?,gender=?,phone=?,note=?,password=COALESCE(?,password) WHERE id=? AND "+VISIBLE,BeijingTime.now(),
            data.name.trim(),data.studyId,data.major,data.gender,data.phone,data.note,hash,id);
        if(changed==0) detail(actor,id);
    }
    public void remove(User actor,long id){
        authorize(actor);
        if(jdbc.update("UPDATE sys_user SET update_time=?,is_delete=1 WHERE id=? AND "+VISIBLE,BeijingTime.now(),id)==0) throw missing();
    }
    private ApiException missing(){return new ApiException(404,"ACCOUNT_NOT_FOUND","账号不存在或已删除");}
}
