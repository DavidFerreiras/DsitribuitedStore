package sic.saga.demo.store.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import sic.saga.demo.store.controller.ApiKeyInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final ApiKeyInterceptor interceptor;
    public WebConfig(ApiKeyInterceptor interceptor) { this.interceptor = interceptor; }
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor);
    }
}
