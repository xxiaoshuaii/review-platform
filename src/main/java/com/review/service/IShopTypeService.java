package com.review.service;

import com.review.dto.Result;
import com.review.entity.ShopType;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 */
public interface IShopTypeService extends IService<ShopType> {

    /**
     * 查询所有商铺类型
     * @return 商铺类型列表
     */
    Result queryList();
}
