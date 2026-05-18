package com.review.utils;

import java.lang.annotation.*;

/**
 * 基于 Redis + Lua 的滑动窗口限流注解。
 * <p>
 * 用法示例：
 * <pre>
 *   {@code @RateLimit(key = "seckill", window = 1000, max = 100, dimension = Dimension.USER)}
 * </pre>
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {

    /** 限流 key 业务前缀 */
    String key();

    /** 窗口大小(毫秒) */
    long window() default 1000L;

    /** 窗口内最大请求数 */
    int max() default 100;

    /** 限流维度：全局 / 按 IP / 按登录用户 */
    Dimension dimension() default Dimension.GLOBAL;

    enum Dimension { GLOBAL, IP, USER }
}
