package com.review.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.review.dto.LoginFormDTO;
import com.review.dto.Result;
import com.review.entity.User;

import javax.servlet.http.HttpSession;

/**
 * <p>
 *  服务类
 * </p>
 *
 */
public interface IUserService extends IService<User> {

    /**
     * 登录功能
     * @param loginForm 登录参数，包含手机号、验证码；或者手机号、密码
     * @return 登录结果
     */
    Result login(LoginFormDTO loginForm, HttpSession session);

    /**
     * 发送验证码
     * @param phone 手机号
     * @return 发送结果
     */
    Result sendCoe(String phone, HttpSession session);

    Result sign();

    Result signCount();
}
