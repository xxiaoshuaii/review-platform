package com.review;

import cn.hutool.core.util.RandomUtil;
import com.review.utils.RedisConstants;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.annotation.Resource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 秒杀接口并发压测
 * 运行前确认：
 *   1. 应用已启动在 http://localhost:8081
 *   2. tb_seckill_voucher 中存在 VOUCHER_ID 对应的优惠券，且时间窗口有效
 *   3. 已根据需要清空 tb_voucher_order 中相同 user_id+voucher_id 的历史订单
 *
 * 输出：总耗时、成功数、失败数、QPS、平均响应时间。
 */
@SpringBootTest
public class SeckillStressTest {

    private static final String BASE_URL = "http://localhost:8081";
    private static final Long VOUCHER_ID = 10L;       // 实际存在的秒杀券 id
    private static final int  STOCK      = 200;       // 重置库存数量
    private static final int  THREADS    = 500;       // 并发线程数
    private static final int  REQUESTS   = 1000;      // 总请求数

    @Resource
    private StringRedisTemplate redis;

    @Test
    void runSeckill() throws Exception {
        // 1. 预热：生成 REQUESTS 个 token，写入 Redis（每个 token 对应一个虚拟用户）
        String[] tokens = new String[REQUESTS];
        for (int i = 0; i < REQUESTS; i++) {
            String token = RandomUtil.randomString(32);
            tokens[i] = token;
            Map<String, String> userMap = new HashMap<>();
            userMap.put("id", String.valueOf(100000L + i));
            userMap.put("nickName", "stress_user_" + i);
            userMap.put("icon", "");
            String key = RedisConstants.LOGIN_USER_KEY + token;
            redis.opsForHash().putAll(key, userMap);
            redis.expire(key, 1, TimeUnit.HOURS);
        }
        System.out.println(">> 已注入虚拟用户 token: " + REQUESTS);

        // 2. 重置 Redis 中的库存预扣键（如果走 Lua 脚本预扣）
        redis.opsForValue().set(RedisConstants.SECKILL_STOCK_KEY + VOUCHER_ID, String.valueOf(STOCK));

        // 3. 并发压测
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done  = new CountDownLatch(REQUESTS);

        AtomicInteger ok   = new AtomicInteger();
        AtomicInteger fail = new AtomicInteger();
        AtomicInteger sumRtMs = new AtomicInteger();

        for (int i = 0; i < REQUESTS; i++) {
            final String token = tokens[i];
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    long t0 = System.currentTimeMillis();
                    HttpRequest req = HttpRequest.newBuilder()
                            .uri(URI.create(BASE_URL + "/voucher-order/seckill/" + VOUCHER_ID))
                            .header("authorization", token)
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.noBody())
                            .timeout(Duration.ofSeconds(10))
                            .build();
                    HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
                    long rt = System.currentTimeMillis() - t0;
                    sumRtMs.addAndGet((int) rt);
                    String body = resp.body() == null ? "" : resp.body();
                    if (resp.statusCode() == 200 && body.contains("\"success\":true")) {
                        ok.incrementAndGet();
                    } else {
                        fail.incrementAndGet();
                    }
                } catch (Exception e) {
                    fail.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        long begin = System.currentTimeMillis();
        start.countDown();
        done.await();
        long elapsed = System.currentTimeMillis() - begin;
        pool.shutdown();

        int total = ok.get() + fail.get();
        double qps = total * 1000.0 / Math.max(elapsed, 1);
        double avgRt = sumRtMs.get() * 1.0 / Math.max(total, 1);

        System.out.println("============ 秒杀压测结果 ============");
        System.out.println("并发线程数  : " + THREADS);
        System.out.println("总请求数    : " + REQUESTS);
        System.out.println("成功(下单)  : " + ok.get());
        System.out.println("失败/被拦截 : " + fail.get());
        System.out.println("总耗时(ms)  : " + elapsed);
        System.out.println("QPS         : " + String.format("%.2f", qps));
        System.out.println("平均RT(ms)  : " + String.format("%.2f", avgRt));
        System.out.println("=====================================");
    }
}
