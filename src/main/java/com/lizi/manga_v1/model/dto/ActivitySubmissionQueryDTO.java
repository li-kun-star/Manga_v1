package com.lizi.manga_v1.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 活动参赛作品列表查询入参。
 */
@Data
@Schema(description = "活动作品列表查询入参")
public class ActivitySubmissionQueryDTO {

    @Schema(description = "排序方式：votes-票数（默认） / latest-最新投稿", example = "votes")
    private String sort;

    @Schema(description = "作品编号精确搜索，支持 12 / NO.0012 两种写法", example = "12")
    private String keyword;

    @Schema(description = "页码", example = "1")
    @Min(value = 1, message = "页码必须大于等于1")
    private Integer pageNum = 1;

    @Schema(description = "每页大小", example = "12")
    @Min(value = 1, message = "每页大小必须大于等于1")
    @Max(value = 100, message = "每页大小不能超过100")
    private Integer pageSize = 12;
}
