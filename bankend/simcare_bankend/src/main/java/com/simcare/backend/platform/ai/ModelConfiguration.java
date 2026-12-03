package com.simcare.backend.platform.ai;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;
import com.simcare.backend.platform.web.ApiException;
@Service
public class ModelConfiguration {
 private final Environment env; private final StringRedisTemplate redis;
 public ModelConfiguration(Environment env,StringRedisTemplate redis){this.env=env;this.redis=redis;}
 private String key(){return env.getProperty("simcare.redis-prefix","simcare")+":ai-model";}
 public String selected(){String value=redis.opsForValue().get(key());return value==null?"bailian":value;}
 public Profile profile(){return new Profile(env,selected());}
 public Map<String,Object> status(){Map<String,Object> out=new LinkedHashMap<>();out.put("selected",selected());out.put("bailianConfigured",!new Profile(env,"bailian").key.trim().isEmpty());out.put("deepseekConfigured",!new Profile(env,"deepseek").key.trim().isEmpty());return out;}
 public Map<String,Object> save(String value){if(!Arrays.asList("bailian","deepseek","deepseek-high").contains(value))throw new ApiException(400,"MODEL_INVALID","请选择有效模型");if(new Profile(env,value).key.trim().isEmpty())throw new ApiException(400,"MODEL_KEY_MISSING","请先在后端 application.yml 配置对应 API Key 并重启后端");redis.opsForValue().set(key(),value);return status();}
 public static class Profile {
  public final String key,endpoint,model; public final boolean deep,high;
  public Profile(Environment env,String selected){deep=selected.startsWith("deepseek");high="deepseek-high".equals(selected);String prefix=deep?"simcare.deepseek.":"simcare.qwen.";key=env.getProperty(prefix+"api-key","");endpoint=env.getProperty(prefix+"endpoint",deep?"https://api.deepseek.com/chat/completions":"https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions");model=env.getProperty(prefix+"model",deep?"deepseek-flash":"qwen-plus");}
  public void apply(Map<String,Object> body){if(deep){body.remove("enable_thinking");body.remove("temperature");body.put("reasoning_effort",high?"high":"none");if(high)body.put("max_tokens",Math.max(16000,((Number)body.get("max_tokens")).intValue()));}}
 }
}
