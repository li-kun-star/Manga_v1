package com.lizi.manga_v1.config;

import com.lizi.manga_v1.interceptor.AuthInterceptor;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC 配置：注册登录/权限拦截器。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Resource
    private AuthInterceptor authInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 拦截器内部只处理带 @RequireLogin / @RequireAdmin 的接口，其余请求直接放行
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/**");
    }
}
