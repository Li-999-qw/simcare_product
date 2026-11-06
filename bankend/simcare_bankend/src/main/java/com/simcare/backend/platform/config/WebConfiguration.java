package com.simcare.backend.platform.config;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;
@Configuration
public class WebConfiguration implements WebMvcConfigurer {
    private final LoginInterceptor interceptor;
    public WebConfiguration(LoginInterceptor interceptor) { this.interceptor = interceptor; }
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor).addPathPatterns("/api/**")
            .excludePathPatterns("/api/v1/auth/captcha", "/api/v1/auth/register", "/api/v1/auth/login");
    }
}
