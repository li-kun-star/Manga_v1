package com.lizi.manga_v1.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.model.dto.EmailCodeDTO;
import com.lizi.manga_v1.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

import static com.lizi.manga_v1.constant.RedisConstants.PREFIX_REGISTER;
import static com.lizi.manga_v1.constant.RedisConstants.REGISTER_CODE_FAIL;
import static com.lizi.manga_v1.constant.RedisConstants.REGISTER_CODE_LIMIT;


@Service
@Slf4j
public class EmailServiceImpl implements EmailService {

    /** 同一邮箱发送验证码的最小间隔（秒） */
    private static final long SEND_INTERVAL_SECONDS = 60;

    /** 验证码有效时长（分钟） */
    private static final long CODE_EXPIRE_MINUTES = 5;

    /** 单个验证码允许的最大错误次数 */
    private static final int MAX_CODE_FAIL = 5;

    private final StringRedisTemplate stringRedisTemplate;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String from;

    public EmailServiceImpl(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }


    @Override
    public boolean check(String email, String code) {
        String key = PREFIX_REGISTER + email;
        String failKey = REGISTER_CODE_FAIL + email;

        String realCode = stringRedisTemplate.opsForValue().get(key);

        if (realCode == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "验证码不存在或已过期");
        }

        if (!realCode.equals(code)) {
            Long fails = stringRedisTemplate.opsForValue().increment(failKey);
            if (fails != null && fails == 1L) {
                stringRedisTemplate.expire(failKey, CODE_EXPIRE_MINUTES, TimeUnit.MINUTES);
            }
            if (fails != null && fails >= MAX_CODE_FAIL) {
                // 错误次数过多直接作废当前验证码，强制重新获取
                stringRedisTemplate.delete(key);
                stringRedisTemplate.delete(failKey);
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "验证码错误次数过多，请重新获取");
            }
            return false;
        }

        // 验证码一次性使用，校验通过后立即删除
        stringRedisTemplate.delete(key);
        stringRedisTemplate.delete(failKey);
        return true;
    }

    @Override
    public boolean sendCode(EmailCodeDTO emailCodeDTO) {
        String email = emailCodeDTO.getEmail();
        String limitKey = REGISTER_CODE_LIMIT + email;

        // 同一邮箱 60 秒内只允许发送一次，防止邮件轰炸
        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(limitKey, "1", SEND_INTERVAL_SECONDS, TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(acquired)) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS.getCode(), "验证码发送过于频繁，请稍后再试");
        }

        //生成随机验证码
        String code = RandomUtil.randomNumbers(6);

        //发送验证码
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);                 // 发件人
        message.setTo(email);                  // 收件人
        message.setSubject("【漫域】注册验证码");
        message.setText("您的验证码是：" + code + "，5分钟内有效。请勿泄露给他人。");
        try {
            mailSender.send(message);
        } catch (RuntimeException e) {
            // 发送失败时释放频率限制，允许用户立即重试
            stringRedisTemplate.delete(limitKey);
            throw e;
        }

        //存入Redis设置过期时间
        String key = PREFIX_REGISTER + email;
        stringRedisTemplate.opsForValue().set(key, code, CODE_EXPIRE_MINUTES, TimeUnit.MINUTES);
        stringRedisTemplate.delete(REGISTER_CODE_FAIL + email);

        log.info("注册验证码已发送");

        return true;
    }
}
