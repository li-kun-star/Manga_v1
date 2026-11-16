package com.lizi.manga_v1.mapper;

import com.lizi.manga_v1.entity.Category;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FreehandCategoryMapper {

    Category getById(@Param("id") Long id);

    Category getByName(@Param("name") String name);

    int add(Category category);

    List<Category> listUsed();

    List<Category> listAll();

    int updateName(@Param("id") Long id, @Param("name") String name);

    int deleteById(@Param("id") Long id);
}
