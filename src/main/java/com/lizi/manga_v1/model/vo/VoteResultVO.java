package com.lizi.manga_v1.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 活动投票后的最新状态。
 */
@Data
@Schema(description = "活动投票结果")
public class VoteResultVO {

    @Schema(description = "当前票投给的参赛作品 ID，取消投票后为 null")
    private Long submissionId;

    @Schema(description = "改投前票投给的参赛作品 ID，首次投票为 null")
    private Long previousSubmissionId;

    @Schema(description = "被投票作品的最新票数")
    private Integer voteCount;

    @Schema(description = "活动总票数")
    private Long totalVotes;
}
