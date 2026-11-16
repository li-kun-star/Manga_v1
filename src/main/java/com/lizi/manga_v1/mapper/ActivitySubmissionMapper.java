package com.lizi.manga_v1.mapper;

import com.lizi.manga_v1.entity.ActivitySubmission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ActivitySubmissionMapper {

    void add(ActivitySubmission submission);

    ActivitySubmission getById(@Param("id") Long id);

    ActivitySubmission getByActivityAndUser(@Param("activityId") Long activityId,
                                            @Param("userId") Long userId);

    List<ActivitySubmission> listByActivity(@Param("activityId") Long activityId,
                                            @Param("offset") long offset,
                                            @Param("pageSize") int pageSize,
                                            @Param("sort") String sort,
                                            @Param("submissionId") Long submissionId);

    long countByActivity(@Param("activityId") Long activityId,
                         @Param("submissionId") Long submissionId);

    int increaseVoteCount(@Param("id") Long id);

    int decreaseVoteCount(@Param("id") Long id);

    /**
     * 删除某张手绘图的参赛记录，用于作品被删除时级联清理
     */
    int deleteByFreehandId(@Param("freehandId") Long freehandId);
}
