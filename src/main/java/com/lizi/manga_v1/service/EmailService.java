package com.lizi.manga_v1.service;

import com.lizi.manga_v1.model.dto.EmailCodeDTO;

public interface EmailService {
    /**
     *  邮箱校验
     * @return
     */
    boolean check(String email,String code);

    /**
     * 验证码发送
     * @param emailCodeDTO
     * @return
     */
    boolean sendCode(EmailCodeDTO emailCodeDTO);

    /**
     * 获取邮箱数量，用于校验邮箱是否已经存在
     * @param email
     * @return
     */
    Integer getCount(String email);
}
