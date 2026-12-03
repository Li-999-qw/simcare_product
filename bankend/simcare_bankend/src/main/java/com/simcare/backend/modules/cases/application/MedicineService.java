package com.simcare.backend.modules.cases.application;
import java.util.*;
import org.springframework.stereotype.Service;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.mapper.MedicineRepository;
import com.simcare.backend.platform.web.ApiException;
@Service public class MedicineService {
 private final CaseService cases; private final MedicineRepository medicines;
 public MedicineService(CaseService cases,MedicineRepository medicines){this.cases=cases;this.medicines=medicines;}
 public List<Map<String,Object>> search(User actor,String keyword){cases.teacher(actor);if(keyword.length()>100)throw new ApiException(400,"INVALID_QUERY","检索内容不能超过100字");return medicines.search(keyword.trim());}
}
