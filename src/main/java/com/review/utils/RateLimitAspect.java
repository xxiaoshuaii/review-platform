package com.review.utils;

import com.review.dto.Result;
import com.review.dto.UserDTO;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.Collections;

/**
 * 滑动窗口限流切面，命中限流时返回 {@link Result#fail(String)}。
 * 仅在 Controller 返回类型为 Result 时安全使用。
 */
@Aspect
@Component
public class RateLimitAspect {

    private static final DefaultRedisScript<Long> SCRIPT;
    static {
        SCRIPT = new DefaultRedisScript<>();
        SCRIPT.setLocation(new ClassPathResource("scripts/rate_limit.lua"));
        SCRIPT.setResultType(Long.class);
    }

    @Resource
    private StringRedisTemplate redis;

    @Around("@annotation(com.review.utils.RateLimit)")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        Method method = sig.getMethod();
        RateLimit ann = method.getAnnotation(RateLimit.class);

        String suffix = resolveDimension(ann.dimension());
        String key = "rl:" + ann.key() + ":" + suffix;

        Long allow = redis.execute(SCRIPT,
                Collections.singletonList(key),
                String.valueOf(ann.window()),
                String.valueOf(ann.max()),
                String.valueOf(System.currentTimeMillis()));

        if (allow == null || allow == 0L) {
            return Result.fail("请求太频繁，请稍后再试");
        }
        return pjp.proceed();
    }

    private String resolveDimension(RateLimit.Dimension dim) {
        switch (dim) {
            case USER:
                UserDTO u = UserHolder.getUser();
                return u != null ? "u:" + u.getId() : "u:anon";
            case IP:
                ServletRequestAttributes attrs =
                        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                if (attrs == null) return "ip:unknown";
                HttpServletRequest req = attrs.getRequest();
                String ip = req.getHeader("X-Forwarded-For");
                if (ip == null || ip.isEmpty()) ip = req.getRemoteAddr();
                return "ip:" + ip;
            default:
                return "global";
        }
    }
}
