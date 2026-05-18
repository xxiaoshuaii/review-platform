package com.review.utils;

import cn.hutool.core.lang.UUID;
import cn.hutool.core.util.BooleanUtil;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Collections;
import java.util.concurrent.TimeUnit;

public class SimpleRedis implements ILock{

    // 构造参数
    private StringRedisTemplate stringRedisTemplate;
    private String name;
    public SimpleRedis(StringRedisTemplate stringRedisTemplate, String name) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.name = name;
    }
    //防止线程删除费自身的锁
    private static final String KEY_PREFIX = "lock:";
    private static final String ID = UUID.randomUUID().toString() + "-";

    @Override
    public boolean tryLock(long timeoutSec) {
        String key = KEY_PREFIX + name;
        String value = ID + Thread.currentThread().getId();
        Boolean flag = stringRedisTemplate.opsForValue().setIfAbsent(key, value, timeoutSec, TimeUnit.SECONDS);
        return BooleanUtil.isTrue(flag);
    }

    @Override
    public void unLock() {
        String key = KEY_PREFIX + name;
        String s = stringRedisTemplate.opsForValue().get(key);
        if (s == ID + Thread.currentThread().getId()) {
            stringRedisTemplate.delete(key);
        }
    }
}
