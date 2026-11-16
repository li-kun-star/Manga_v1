package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * 活动投票入参。
 */
@Data
@Schema(description = "活动投票入参")
public class ActivityVoteDTO {

    @Schema(description = "参赛作品 ID", example = "1")
    @NotNull(message = "参赛作品不能为空")
    @Positive(message = "参赛作品 ID 必须大于 0")
    private Long submissionId;
}
