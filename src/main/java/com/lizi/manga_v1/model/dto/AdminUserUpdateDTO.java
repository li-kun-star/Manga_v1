package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 管理员修改用户角色/状态的入参，字段均可选，但至少传一个。
 */
@Data
@Schema(description = "管理员用户更新入参")
public class AdminUserUpdateDTO {

    @Schema(description = "角色：1-普通用户，2-管理员", example = "1")
    @Min(value = 1, message = "角色只能是 1 或 2")
    @Max(value = 2, message = "角色只能是 1 或 2")
    private Integer role;

    @Schema(description = "状态：1-正常，0-禁用", example = "1")
    @Min(value = 0, message = "状态只能是 0 或 1")
    @Max(value = 1, message = "状态只能是 0 或 1")
    private Integer status;
}
