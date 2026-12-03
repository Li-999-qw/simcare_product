package com.simcare.backend.modules.cases.application;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
/** One recent result per user, maximum 64 users, two minutes; only exact evidence/rubric fingerprints match. */
class EvaluationCache {
    private final Map<Long,Entry> entries=new ConcurrentHashMap<>();
    private final LongSupplier clock;
    EvaluationCache(){this(System::currentTimeMillis);}
    EvaluationCache(LongSupplier clock){this.clock=clock;}
    Map<String,Object> get(long user,String key){Entry e=entries.get(user);return e!=null&&e.expires>clock.getAsLong()&&e.key.equals(key)?e.result:null;}
    void put(long user,String key,Map<String,Object> result){
        long now=clock.getAsLong();entries.entrySet().removeIf(e->e.getValue().expires<=now);
        if(entries.size()>=64&&!entries.containsKey(user)){Iterator<Long> i=entries.keySet().iterator();if(i.hasNext())entries.remove(i.next());}
        entries.put(user,new Entry(key,result,now+120000));
    }
    private static class Entry {final String key;final Map<String,Object> result;final long expires;Entry(String key,Map<String,Object> result,long expires){this.key=key;this.result=result;this.expires=expires;}}
}
