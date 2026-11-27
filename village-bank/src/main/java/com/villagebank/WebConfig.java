package com.villagebank;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;
@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Autowired UserRepo users;
    @Override
    public void addInterceptors(InterceptorRegistry r) {
        r.addInterceptor(new AuthInterceptor(users)).addPathPatterns("/api/**").excludePathPatterns("/api/auth/**");
    }
}
