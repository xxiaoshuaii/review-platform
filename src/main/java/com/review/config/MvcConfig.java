package com.review.config;

import com.review.utils.AllinInterceptor;
import com.review.utils.LoginInterceptor;
import com.review.utils.RedisConstants;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.annotation.Resource;

@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    //添加拦截器
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 先执行，刷新 token 并保存用户到 ThreadLocal
        registry.addInterceptor(new AllinInterceptor(stringRedisTemplate))
                .addPathPatterns("/**")
                .order(0);

        // 后执行，拦截需要登录的接口
        registry.addInterceptor(new LoginInterceptor())
                .excludePathPatterns(
                        "/shop/**",
                        "/voucher/**",
                        "/shop-type/**",
                        "/upload/**",
                        "/blog/hot",
                        "/user/code",
                        "/user/login",
                        "/**/*.html",
                        "/**/*.css",
                        "/**/*.js",
                        "/**/*.png",
                        "/**/*.jpg",
                        "/**/*.jpeg",
                        "/**/*.gif",
                        "/**/*.svg",
                        "/favicon.ico"
                )
                .order(1);
    }
}
