package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.EmailCodeDTO;
import com.lizi.manga_v1.service.EmailService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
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
    public Result<Void> sendCode(@Valid @RequestBody EmailCodeDTO emailCodeDTO){
        boolean isSuccess = emailService.sendCode(emailCodeDTO);
        if (!isSuccess) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "验证码发送失败");
        }
        return Result.success();
    }
}
