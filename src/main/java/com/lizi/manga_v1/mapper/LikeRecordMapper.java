package com.lizi.manga_v1.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface LikeRecordMapper {

    /**
     * 写入点赞记录，重复点赞依赖唯一索引忽略
     *
     * @return 实际插入行数，0 表示已点过赞
     */
    int insertIgnore(@Param("userId") Long userId,
                     @Param("targetType") int targetType,
                     @Param("targetId") Long targetId);

    int delete(@Param("userId") Long userId,
               @Param("targetType") int targetType,
               @Param("targetId") Long targetId);

    /**
     * 删除某个目标下的全部点赞，用于内容删除后清理
     */
    int deleteByTarget(@Param("targetType") int targetType,
                       @Param("targetId") Long targetId);

    boolean exists(@Param("userId") Long userId,
                   @Param("targetType") int targetType,
                   @Param("targetId") Long targetId);

    /**
     * 批量查询当前用户已点赞的目标 ID
     */
    List<Long> listLikedTargetIds(@Param("userId") Long userId,
                                  @Param("targetType") int targetType,
                                  @Param("targetIds") List<Long> targetIds);
}
