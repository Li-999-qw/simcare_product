package com.simcare.backend.modules.auth.application;
import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ReviewService {
    private final JdbcTemplate jdbc;
    public ReviewService(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    private void requireAdmin(User actor) {
        if (actor.permissionId != 300 || actor.deleted) throw new ApiException(403,"ADMIN_REQUIRED","仅管理员可以审核注册申请");
    }
    public Map<String,Object> list(User actor,String status,String keyword,int page,int size) {
        requireAdmin(actor);
        if (!Arrays.asList("PENDING","REJECTED","APPROVED").contains(status) || page<1 || size<1 || size>100 || keyword.length()>128)
            throw new ApiException(400,"INVALID_FILTER","查询条件无效");
        String pattern="%"+keyword.trim().replace("!","!!").replace("%","!%").replace("_","!_")+"%";
        String scope=" FROM sys_user WHERE permission_id=200 AND is_delete=0 AND review_status=? ";
        String where=scope+"AND (nick_name LIKE ? ESCAPE '!' OR username LIKE ? ESCAPE '!' OR study_id LIKE ? ESCAPE '!') ";
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("pending",jdbc.queryForObject("SELECT COUNT(*)"+scope,Long.class,"PENDING"));
        result.put("total",jdbc.queryForObject("SELECT COUNT(*)"+where,Long.class,status,pattern,pattern,pattern));
        result.put("page",page); result.put("size",size);
        result.put("items",jdbc.query("SELECT id,username,nick_name,study_id,major,phone,note,create_time"+where+
            "ORDER BY create_time DESC,id DESC LIMIT ? OFFSET ?",(rs,n)->{
                Map<String,Object> row=new LinkedHashMap<>();
                row.put("id",rs.getString("id")); row.put("username",rs.getString("username"));
                row.put("name",rs.getString("nick_name")); row.put("staff",rs.getString("study_id"));
                row.put("major",rs.getString("major")); row.put("note",rs.getString("note"));
                String phone=rs.getString("phone");
                row.put("phone",phone==null || phone.isEmpty()?null:phone.length()<7?"****":phone.substring(0,3)+"****"+phone.substring(phone.length()-4));
                row.put("created",BeijingTime.toInstant(rs.getObject("create_time",java.time.LocalDateTime.class)));
                return row;
            },status,pattern,pattern,pattern,size,(page-1L)*size));
        return result;
    }
    public void decide(User actor,long id,String status) {
        requireAdmin(actor);
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) throw new ApiException(400,"INVALID_DECISION","审核决定无效");
        int changed=jdbc.update("UPDATE sys_user SET update_time=?,review_status=?,reviewed_by=?,reviewed_at=? WHERE id=? AND permission_id=200 AND review_status='PENDING' AND is_delete=0",BeijingTime.now(),status,actor.id,BeijingTime.now(),id);
        if(changed!=1) throw new ApiException(409,"REVIEW_CONFLICT","该申请已处理或不存在");
    }
}
