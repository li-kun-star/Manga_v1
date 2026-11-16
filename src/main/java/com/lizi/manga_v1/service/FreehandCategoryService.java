package com.lizi.manga_v1.service;

import com.lizi.manga_v1.model.vo.CategoryVO;

import java.util.List;

/**
 * 手绘图类别业务接口。
 */
public interface FreehandCategoryService {

    /**
     * 查询有手绘图引用的类别（用于筛选与上传联想）。
     */
    List<CategoryVO> listUsed();

    /**
     * 查询全部类别（含空类别，仅管理员使用）。
     */
    List<CategoryVO> listAll();

    /**
     * 新增类别，名称已存在时返回 409。
     */
    CategoryVO add(String name);

    /**
     * 修改类别名称。
     */
    void rename(Long id, String name);

    /**
     * 删除类别，仍被手绘图引用时返回 409。
     */
    void delete(Long id);

    /**
     * 按名称获取类别，不存在时自动创建，用于上传 / 改类别。
     */
    CategoryVO resolveOrCreate(String name);
}
