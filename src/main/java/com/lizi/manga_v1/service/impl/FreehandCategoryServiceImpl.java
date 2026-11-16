package com.lizi.manga_v1.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.entity.Category;
import com.lizi.manga_v1.mapper.FreehandCategoryMapper;
import com.lizi.manga_v1.mapper.FreehandMapper;
import com.lizi.manga_v1.model.vo.CategoryVO;
import com.lizi.manga_v1.service.FreehandCategoryService;
import com.lizi.manga_v1.util.CategoryValidator;
import jakarta.annotation.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FreehandCategoryServiceImpl implements FreehandCategoryService {

    @Resource
    private FreehandCategoryMapper categoryMapper;

    @Resource
    private FreehandMapper freehandMapper;

    @Override
    public List<CategoryVO> listUsed() {
        return BeanUtil.copyToList(categoryMapper.listUsed(), CategoryVO.class);
    }

    @Override
    public List<CategoryVO> listAll() {
        return BeanUtil.copyToList(categoryMapper.listAll(), CategoryVO.class);
    }

    @Override
    public CategoryVO add(String name) {
        String value = CategoryValidator.validate(name);
        if (categoryMapper.getByName(value) != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "类别已存在");
        }

        Category category = new Category();
        category.setName(value);
        try {
            categoryMapper.add(category);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CONFLICT, "类别已存在");
        }
        return BeanUtil.copyProperties(category, CategoryVO.class);
    }

    @Override
    public void rename(Long id, String name) {
        String value = CategoryValidator.validate(name);
        Category category = categoryMapper.getById(id);
        if (category == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "类别不存在");
        }
        if (value.equals(category.getName())) {
            return;
        }

        Category sameName = categoryMapper.getByName(value);
        if (sameName != null && !sameName.getId().equals(id)) {
            throw new BusinessException(ErrorCode.CONFLICT, "类别已存在");
        }
        try {
            categoryMapper.updateName(id, value);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CONFLICT, "类别已存在");
        }
    }

    @Override
    public void delete(Long id) {
        if (categoryMapper.getById(id) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "类别不存在");
        }
        if (freehandMapper.countByCategoryId(id) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "类别正在使用，无法删除");
        }
        try {
            categoryMapper.deleteById(id);
        } catch (DataIntegrityViolationException e) {
            // 并发上传可能在校验之后引用该类别，由外键兜底
            throw new BusinessException(ErrorCode.CONFLICT, "类别正在使用，无法删除");
        }
    }

    @Override
    public CategoryVO resolveOrCreate(String name) {
        String value = CategoryValidator.validate(name);
        Category existing = categoryMapper.getByName(value);
        if (existing != null) {
            return BeanUtil.copyProperties(existing, CategoryVO.class);
        }

        Category category = new Category();
        category.setName(value);
        try {
            categoryMapper.add(category);
            return BeanUtil.copyProperties(category, CategoryVO.class);
        } catch (DuplicateKeyException e) {
            Category concurrent = categoryMapper.getByName(value);
            if (concurrent == null) {
                throw e;
            }
            return BeanUtil.copyProperties(concurrent, CategoryVO.class);
        }
    }
}
