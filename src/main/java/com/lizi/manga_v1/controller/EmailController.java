package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.EmailCodeDTO;
import com.lizi.manga_v1.service.EmailService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/email")
public class EmailController {
    @Resource
    private EmailService emailService;

    @PostMapping("/send")
    public Result<Void> sendCode(@RequestBody EmailCodeDTO emailCodeDTO){
        boolean isSuccess = emailService.sendCode(emailCodeDTO);
        return isSuccess ? Result.success() : Result.fail("验证码错误");
    }
}
