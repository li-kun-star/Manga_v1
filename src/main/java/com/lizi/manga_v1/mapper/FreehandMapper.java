package com.lizi.manga_v1.mapper;

import com.lizi.manga_v1.entity.Freehand;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FreehandMapper {

    void add(Freehand freehand);

    Freehand getByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    Freehand getById(@Param("id") Long id);

    List<Freehand> list(@Param("categoryId") Long categoryId,
                        @Param("offset") long offset,
                        @Param("pageSize") int pageSize,
                        @Param("sort") String sort);

    Long count(@Param("categoryId") Long categoryId);

    long countByCategoryId(@Param("categoryId") Long categoryId);

    int updateCategory(@Param("id") Long id,
                       @Param("userId") Long userId,
                       @Param("categoryId") Long categoryId);

    int updateCategoryByAdmin(@Param("id") Long id, @Param("categoryId") Long categoryId);

    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    int deleteById(@Param("id") Long id);

    int increaseLikeCount(@Param("id") Long id);

    int decreaseLikeCount(@Param("id") Long id);
}
