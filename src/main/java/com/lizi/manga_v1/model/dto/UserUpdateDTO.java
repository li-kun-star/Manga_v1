package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 用户信息更新入参。
 */
@Data
@Schema(description = "用户信息更新入参")
public class UserUpdateDTO {

    @Schema(description = "昵称", example = "栗子")
    @Size(max = 20, message = "昵称长度不能超过20")
    private String nickname;

    @Schema(description = "邮箱", example = "lizi@example.com")
    @Email(message = "邮箱格式不正确")
    private String email;

    @Schema(description = "角色：1-普通用户", example = "1")
    private Integer role;

    @Schema(description = "状态：1-正常", example = "1")
    private Integer status;
}
