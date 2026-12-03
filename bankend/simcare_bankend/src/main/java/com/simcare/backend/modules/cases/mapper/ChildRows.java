package com.simcare.backend.modules.cases.mapper;

import com.simcare.backend.platform.web.ApiException;
import com.simcare.backend.platform.time.BeijingTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import java.sql.PreparedStatement;
import java.sql.Statement;

/** Table/column names are repository constants. Parent is checked and locked by the case transaction. */
final class ChildRows {
    private final JdbcTemplate db;
    private final String table, parentColumn;
    private final long parent;
    private final Set<String> remaining = new LinkedHashSet<>();
    private final Set<String> used = new HashSet<>();
    ChildRows(JdbcTemplate db, String table, String parentColumn, long parent) {
        this.db=db; this.table=table; this.parentColumn=parentColumn; this.parent=parent;
        remaining.addAll(db.queryForList("SELECT CAST(id AS CHAR) FROM "+table+" WHERE "+parentColumn+"=? AND is_delete=0",String.class,parent));
    }
    long put(String id, String columns, Object... values) {
        List<Object> args = new ArrayList<>(Arrays.asList(values));
        java.time.LocalDateTime now = BeijingTime.now();
        boolean hasUpdateTime = !"case_design_score_item".equals(table);
        if(hasUpdateTime) {
            columns += ",update_time";
            args.add(now);
        }
        if(id != null) {
            if(!remaining.remove(id) || !used.add(id))
                throw new ApiException(400,"INVALID_CHILD_ID","记录不存在、已删除、重复或不属于当前案例，请重新打开案例");
            List<String> assignments = new ArrayList<>();
            for(String column:columns.split(",")) assignments.add(column+"=?");
            args.add(id); args.add(parent);
            db.update("UPDATE "+table+" SET "+String.join(",",assignments)+" WHERE id=? AND "+parentColumn+"=? AND is_delete=0",args.toArray());
            return Long.parseLong(id);
        }
        columns += ",create_time";
        args.add(now);
        args.add(0,parent);
        if("case_desgin_process".equals(table) || "case_design_score_item".equals(table)) {
            KeyHolder keys = new GeneratedKeyHolder();
            String sql="INSERT INTO "+table+"("+parentColumn+","+columns+") VALUES("+String.join(",",Collections.nCopies(args.size(),"?"))+")";
            db.update(connection -> {
                PreparedStatement statement=connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
                for(int i=0;i<args.size();i++) statement.setObject(i+1,args.get(i));
                return statement;
            },keys);
            return keys.getKey().longValue();
        }
        long created = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        args.add(0,created);
        db.update("INSERT INTO "+table+"(id,"+parentColumn+","+columns+") VALUES("+String.join(",",Collections.nCopies(args.size(),"?"))+")",args.toArray());
        return created;
    }
    Set<String> removed() { return new LinkedHashSet<>(remaining); }
    void finish() {
        for(String id:remaining) {
            if("case_design_score_item".equals(table))
                db.update("UPDATE "+table+" SET is_delete=1 WHERE id=? AND "+parentColumn+"=? AND is_delete=0",id,parent);
            else
                db.update("UPDATE "+table+" SET update_time=?,is_delete=1 WHERE id=? AND "+parentColumn+"=? AND is_delete=0",BeijingTime.now(),id,parent);
        }
    }
}
