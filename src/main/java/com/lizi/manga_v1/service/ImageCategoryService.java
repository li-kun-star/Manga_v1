package com.lizi.manga_v1.service;

import com.lizi.manga_v1.model.vo.CategoryVO;

import java.util.List;

/**
 * 图片类别业务接口。
 */
public interface ImageCategoryService {

    /**
     * 查询有图片引用的类别（用于筛选与上传联想）。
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
     * 删除类别，仍被图片引用时返回 409。
     */
    void delete(Long id);

    /**
     * 按名称获取类别，不存在时自动创建，用于上传 / 改类别。
     */
    CategoryVO resolveOrCreate(String name);
}
