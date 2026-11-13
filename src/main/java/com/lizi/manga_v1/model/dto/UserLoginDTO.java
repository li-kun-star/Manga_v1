package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户登录入参。
 */
@Data
@Schema(description = "用户登录入参")
public class UserLoginDTO {

    @Schema(description = "用户名", example = "lizi")
    @NotBlank
    private String username;

    @Schema(description = "密码", example = "123456")
    @NotBlank
    private String password;
}
