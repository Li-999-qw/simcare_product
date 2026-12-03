package com.simcare.backend.modules.cases.application;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;
class EvaluationCacheTest {
 @Test void reusesOnlySameUserAndUnchangedContextUntilExpiry(){
  AtomicLong now=new AtomicLong(1000);EvaluationCache cache=new EvaluationCache(now::get);
  Map<String,Object> result=new HashMap<>();result.put("total","3");cache.put(1,"same",result);
  assertSame(result,cache.get(1,"same"));assertNull(cache.get(2,"same"));assertNull(cache.get(1,"changed"));
  now.addAndGet(120001);assertNull(cache.get(1,"same"));
  cache.put(1,"changed",result);assertSame(result,cache.get(1,"changed"));assertNull(cache.get(1,"same"));
 }
}
