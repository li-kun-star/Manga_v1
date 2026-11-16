package com.lizi.manga_v1.mapper;

import com.lizi.manga_v1.entity.ActivityVote;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ActivityVoteMapper {

    ActivityVote getByActivityAndUser(@Param("activityId") Long activityId,
                                      @Param("userId") Long userId);

    int insert(ActivityVote vote);

    int deleteById(@Param("id") Long id);

    /**
     * 删除某张手绘图下所有参赛作品收到的票，用于作品被删除时级联清理
     */
    int deleteByFreehandId(@Param("freehandId") Long freehandId);

    long countByActivity(@Param("activityId") Long activityId);
}
