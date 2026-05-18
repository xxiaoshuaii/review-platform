# 本地生活服务平台 (Review Platform)

基于 Spring Boot + Redis + MySQL 的本地生活服务平台后端，提供商户浏览、优惠券秒杀、博客探店、用户关注、附近商铺、签到打卡等核心能力。项目重点解决**高并发秒杀超卖**、**缓存一致性**、**Feed 流推送**等典型互联网后端问题。

## 技术栈

| 类别       | 选型                                                |
| ---------- | --------------------------------------------------- |
| 基础框架   | Spring Boot 2.3.12 / Java 8                         |
| 持久层     | MyBatis-Plus 3.4 / MySQL 5.7                        |
| 缓存与队列 | Redis 6 (Lettuce) / Redis Stream                    |
| 工具       | Hutool 5.7 / Lombok / AspectJ                       |
| 测试       | JUnit 5 / Java HttpClient (并发压测)                |

## 模块概览

```
com.review
├── controller   # REST 接口层
├── service      # 业务接口与实现
├── mapper       # MyBatis-Plus 数据访问层
├── entity / dto # 领域对象 / 传输对象
├── config       # MVC、MyBatis、全局异常配置
└── utils        # RedisIdWorker、SimpleRedis（分布式锁）、
                 # LoginInterceptor、CacheClient 等核心工具
```

## 核心实现

### 1. 缓存三大问题
- **缓存穿透**：空值缓存 + 短 TTL，结合参数校验防止无效 key 击穿数据库
- **缓存击穿**：提供两套方案
  - 互斥锁方案：`SETNX` 锁，单线程重建缓存，保证强一致
  - 逻辑过期方案：缓存永不过期 + 异步重建，保证高可用
- **缓存雪崩**：TTL 随机化 + Redis 多级 + 兜底降级

### 2. 分布式锁
- 自研 `SimpleRedis` 实现，基于 `SETNX + EX` 保证原子加锁
- 锁标识使用 UUID + 线程 ID，避免误删
- 释放锁通过 **Lua 脚本** 保证"判断锁归属"和"删除锁"的原子性

### 3. 秒杀下单
- **一人一单**：Redis 分布式锁 + 数据库乐观锁双重防护
- **库存超卖**：MySQL `UPDATE ... WHERE stock > 0` 利用行锁兜底
- **异步下单**：Redis Stream 消息队列承载下单消息，DB 异步落库
- **全局唯一 ID**：自研 `RedisIdWorker`（时间戳 + Redis 自增序列）

### 4. 社交模块
- **点赞排行**：Redis `SortedSet` 按时间戳排序，O(logN) 查询 TopN
- **关注 / 共同关注**：Redis `Set` + `SINTER` 求交集
- **Feed 流（推模式）**：发博文时推送到所有粉丝的收件箱 `SortedSet`，前端按 score 滚动分页

### 5. 自研滑动窗口限流器
- 基于 Redis `SortedSet` + Lua 脚本实现，原子性由 Lua 保证
- 通过自定义注解 `@RateLimit` + AOP 切面无侵入接入
- 支持三种限流维度：全局 / 按 IP / 按登录用户
- 已挂在秒杀接口：`@RateLimit(key="seckill", window=1000, max=1, dimension=USER)`
  实现"同一用户 1 秒内只能下单 1 次"

### 6. 附近商铺与签到
- **附近商铺**：Redis `GEO` 按距离排序，支持半径检索
- **连续签到**：Redis `BitMap`，单用户每月仅占 4 字节
- **UV 统计**：Redis `HyperLogLog`，百万级 UV 仅 12KB

## 性能压测

项目自带 `SeckillStressTest` 并发压测类（位于 `src/test/java/com/review/SeckillStressTest.java`），无需安装 JMeter，直接用 JDK11+ 的 `HttpClient` 模拟并发：

```bash
# 1. 启动应用
mvn spring-boot:run

# 2. 单独跑压测类
mvn test -Dtest=SeckillStressTest#runSeckill
```

可调参数（在测试类常量中）：
- `VOUCHER_ID` 目标秒杀券 ID
- `STOCK` 重置库存数量
- `THREADS` 并发线程数
- `REQUESTS` 总请求数

输出示例：
```
============ 秒杀压测结果 ============
并发线程数  : 500
总请求数    : 1000
成功(下单)  : 200
失败/被拦截 : 800
总耗时(ms)  : 1342
QPS         : 745
平均RT(ms)  : 67
=====================================
```

## 一键启动开发依赖（Docker Compose）

无需手动安装 MySQL / Redis：

```bash
docker-compose up -d        # 启动 MySQL + Redis
docker-compose logs -f      # 看日志
docker-compose down         # 停止
```

- MySQL 容器会自动加载 `src/main/resources/db/*.sql` 初始化表结构
- 启动后用 IDE 或 `mvn spring-boot:run` 启动应用即可

## 环境准备

| 组件   | 版本   | 备注                                  |
| ------ | ------ | ------------------------------------- |
| JDK    | 1.8+   | 压测类需要 11+（用了 java.net.http）  |
| MySQL  | 5.7+   | 执行 `db/` 下的初始化 SQL             |
| Redis  | 6.0+   | 单机即可；生产建议 Sentinel/Cluster   |
| Maven  | 3.6+   |                                       |

修改 `src/main/resources/application.yaml` 中的数据库 / Redis 连接信息后，执行：

```bash
mvn spring-boot:run
```

服务默认监听 `http://localhost:8081`。
