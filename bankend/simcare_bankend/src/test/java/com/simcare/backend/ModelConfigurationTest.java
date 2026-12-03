package com.simcare.backend;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.mock.env.MockEnvironment;
import com.simcare.backend.platform.ai.*;
import java.util.*;
class ModelConfigurationTest {
 @Test void deepseekParameters(){MockEnvironment env=new MockEnvironment();ModelConfiguration.Profile p=new ModelConfiguration.Profile(env,"deepseek-high");Map<String,Object> body=new HashMap<>();body.put("enable_thinking",false);body.put("temperature",0.4);body.put("max_tokens",800);p.apply(body);assertEquals("deepseek-flash",p.model);assertEquals("high",body.get("reasoning_effort"));assertEquals(16000,body.get("max_tokens"));assertFalse(body.containsKey("enable_thinking"));assertFalse(body.containsKey("temperature"));new ModelConfiguration.Profile(env,"deepseek").apply(body);assertEquals("none",body.get("reasoning_effort"));}
 @Test void administratorRequired(){ModelConfigurationController c=new ModelConfigurationController(null);assertThrows(com.simcare.backend.platform.web.ApiException.class,()->c.get(null));}
 @Test void bailianPreserved(){MockEnvironment env=new MockEnvironment().withProperty("simcare.qwen.model","qwen-plus");ModelConfiguration.Profile p=new ModelConfiguration.Profile(env,"bailian");Map<String,Object> body=new HashMap<>();body.put("enable_thinking",false);p.apply(body);assertEquals("qwen-plus",p.model);assertEquals(false,body.get("enable_thinking"));assertFalse(body.containsKey("reasoning_effort"));}
}
