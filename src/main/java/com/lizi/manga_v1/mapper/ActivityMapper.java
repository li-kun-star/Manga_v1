package com.lizi.manga_v1.mapper;

import com.lizi.manga_v1.entity.Activity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ActivityMapper {

    Activity getById(@Param("id") Long id);

    /**
     * 查询当前正在进行且已发布的活动
     */
    Activity getActive(@Param("now") LocalDateTime now);

    /**
     * 查询最近一次发布的活动，用于活动空档期展示上一期结果
     */
    Activity getLatestPublished();

    /**
     * 查询已结束的往期活动
     */
    List<Activity> listEnded(@Param("now") LocalDateTime now);

    List<Activity> listAll();

    void add(Activity activity);

    int update(Activity activity);
}
