package com.simcare.backend.modules.cases.mapper;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository public class MedicineRepository {
 private final JdbcTemplate db;
 public MedicineRepository(JdbcTemplate db){this.db=db;}
 public List<Map<String,Object>> search(String keyword){String q="%"+keyword.replace("!","!!").replace("%","!%").replace("_","!_")+"%";return db.queryForList("SELECT CAST(id AS CHAR) id,medicine_name name,medicine_unit unit FROM test_medicine WHERE is_delete=0 AND (medicine_name LIKE ? ESCAPE '!' OR note LIKE ? ESCAPE '!') ORDER BY CASE WHEN medicine_name=? THEN 0 WHEN medicine_name LIKE ? ESCAPE '!' THEN 1 ELSE 2 END,medicine_name,id LIMIT 100",q,q,keyword,q.substring(1));}
}
