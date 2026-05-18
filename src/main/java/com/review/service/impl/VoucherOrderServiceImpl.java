package com.review.service.impl;

import com.review.dto.Result;
import com.review.entity.SeckillVoucher;
import com.review.entity.VoucherOrder;
import com.review.mapper.VoucherOrderMapper;
import com.review.service.ISeckillVoucherService;
import com.review.service.IVoucherOrderService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.review.utils.RedisIdWorker;
import com.review.utils.SimpleRedis;
import com.review.utils.UserHolder;
import org.springframework.aop.framework.AopContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 */
@Service
public class VoucherOrderServiceImpl extends ServiceImpl<VoucherOrderMapper, VoucherOrder> implements IVoucherOrderService {

    /**
     * 秒杀优惠券
     * @param voucherId 优惠券id
     * @return 订单id
     */
    @Resource
    private ISeckillVoucherService seckillVoucherService;
    @Resource
    private RedisIdWorker redisIdWorker;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
//    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;
//    static {
//        SECKILL_SCRIPT = new DefaultRedisScript<>();
//        SECKILL_SCRIPT.setLocation(new ClassPathResource("unlock.lua"));
//        SECKILL_SCRIPT.setResultType(Long.class);
//    }


    @Override
    public Result seckillVoucher(Long voucherId) {
        // 查询优惠券
        SeckillVoucher voucher = seckillVoucherService.getById(voucherId);
        if (voucher.getBeginTime().isAfter(LocalDateTime.now())) {
            // 尚未开始
            return Result.fail("秒杀尚未开始");
        } else if (voucher.getEndTime().isBefore(LocalDateTime.now())) {
            // 秒杀已经结束
            return Result.fail("秒杀已经结束");
        }
        if (voucher.getStock() < 1) {
            // 库存不足
            return Result.fail("库存不足");
        }
//        // 加入悲观锁
//        synchronized (UserHolder.getUser().getId().toString().intern()) {
//            // 获取代理对象
//            IVoucherOrderService proxy = (IVoucherOrderService) AopContext.currentProxy();
//            return proxy.getResult(voucherId);
//        }
        Long userId = UserHolder.getUser().getId();
        SimpleRedis simpleRedis = new SimpleRedis(stringRedisTemplate, "lock:order:" + userId);
        boolean b = simpleRedis.tryLock(120L);
        if (!b) {
            return Result.fail("请勿重复下单");
        }
        try {
            IVoucherOrderService proxy = (IVoucherOrderService) AopContext.currentProxy();
            return proxy.getResult(voucherId);
        } finally {
            simpleRedis.unLock();
        }

    }

    @Transactional
    public Result getResult(Long voucherId) {
        // 判断库存一人一单实现方案
        Long userId = UserHolder.getUser().getId();
        int count = query().eq("user_id", userId).eq("voucher_id", voucherId).count();
        if (count > 0) {
            // 用户已经购买过
            return Result.fail("用户已经购买过");
        }
        // 扣减库存
        boolean b = seckillVoucherService.update()
                .setSql("stock = stock - 1")
                .eq("voucher_id", voucherId).gt("stock", 0) // 要求线程中库存必须大于0(乐观锁)
                .update();
        if (!b) {
            // 扣减库存失败
            return Result.fail("库存不足");
        }
        // 创建订单
        VoucherOrder order = new VoucherOrder();
        //用户 id
        order.setUserId(userId);
        //订单 id
        order.setId(redisIdWorker.nextId("order"));
        //优惠券 id
        order.setVoucherId(voucherId);
        save(order);
        return Result.ok(order.getId());
    }
}
