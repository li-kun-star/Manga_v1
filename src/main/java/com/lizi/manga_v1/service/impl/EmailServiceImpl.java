package com.lizi.manga_v1.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.mapper.UserMapper;
import com.lizi.manga_v1.model.dto.EmailCodeDTO;
import com.lizi.manga_v1.service.EmailService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

import static com.lizi.manga_v1.constant.RedisConstants.PREFIX_REGISTER;


@Service
@Slf4j
public class EmailServiceImpl implements EmailService {

    private final StringRedisTemplate stringRedisTemplate;

    @Resource
    UserMapper userMapper;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String from;

    public EmailServiceImpl(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }


    @Override
    public boolean check(String email,String code) {
        String key = PREFIX_REGISTER + email;

        String realCode = stringRedisTemplate.opsForValue().get(key);

        if(realCode == null){
           throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "验证码不存在或已过期");
        }

        return realCode.equals(code);
    }

    @Override
    public boolean sendCode(EmailCodeDTO emailCodeDTO) {
        //生成随即验证码
        String code = RandomUtil.randomNumbers(6);

        //发送验证码
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);                 // 发件人
        message.setTo(emailCodeDTO.getEmail());                // 收件人
        message.setSubject("【博客系统】注册验证码");
        message.setText("您的验证码是：" + code + "，5分钟内有效。请勿泄露给他人。");
        mailSender.send(message);

        //存入Redis设置过期时间
        String key = PREFIX_REGISTER + emailCodeDTO.getEmail();
        stringRedisTemplate.opsForValue().set(key,code,5, TimeUnit.MINUTES);

        log.info("验证码：{}存入redis",code);


        return true;
    }

    @Override
    public Integer getCount(String email) {
        return userMapper.getEmailCount(email);
    }
}
