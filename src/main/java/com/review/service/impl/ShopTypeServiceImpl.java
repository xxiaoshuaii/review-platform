package com.review.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.review.dto.Result;
import com.review.entity.ShopType;
import com.review.mapper.ShopTypeMapper;
import com.review.service.IShopTypeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.review.utils.RedisConstants;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.awt.*;
import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 */
@Service
public class ShopTypeServiceImpl extends ServiceImpl<ShopTypeMapper, ShopType> implements IShopTypeService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    /**
     * 查询所有商铺类型
     * @return 商铺类型列表
     */
    @Override
    public Result queryList() {
        //在redis中查询
        String shopJSON = stringRedisTemplate.opsForValue().get(RedisConstants.SHOP_TYPE_KEY);
        if (StrUtil.isNotBlank(shopJSON)) {
            //存在，直接返回
            //这里需要用list集合来解析不然也会报错
            List<ShopType> shop = JSONUtil.toList(shopJSON, ShopType.class);
            return Result.ok(shop);
        }
        //不存在，根据id查询数据库
        List<ShopType> shopTypes = query().orderByAsc("sort").list();
        if (shopTypes == null) {
            return Result.fail("店铺类型不存在");
        }
        stringRedisTemplate.opsForValue().set(RedisConstants.SHOP_TYPE_KEY, JSONUtil.toJsonStr(shopTypes));
        return Result.ok(shopTypes);
    }
}
