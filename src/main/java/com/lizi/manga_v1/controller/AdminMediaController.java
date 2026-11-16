package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.annotation.RequireAdmin;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.FreehandUpdateDTO;
import com.lizi.manga_v1.model.dto.ImageUpdateDTO;
import com.lizi.manga_v1.service.FreehandService;
import com.lizi.manga_v1.service.ImageService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员图片 / 手绘图管理接口，整类仅管理员可访问。
 */
@RequireAdmin
@RestController
@RequestMapping("/admin")
public class AdminMediaController {

    @Resource
    private ImageService imageService;

    @Resource
    private FreehandService freehandService;

    /**
     * 修改任意图片的类别
     */
    @PostMapping("/image/update/{id}")
    public Result<Void> updateImage(@PathVariable Long id,
                                    @Valid @RequestBody ImageUpdateDTO updateDTO) {
        imageService.updateCategoryByAdmin(id, updateDTO);
        return Result.success();
    }

    /**
     * 删除任意图片，并同步删除对象存储中的文件
     */
    @PostMapping("/image/delete/{id}")
    public Result<Void> deleteImage(@PathVariable Long id) {
        imageService.deleteByAdmin(id);
        return Result.success();
    }

    /**
     * 修改任意手绘图的类别
     */
    @PostMapping("/freehand/update/{id}")
    public Result<Void> updateFreehand(@PathVariable Long id,
                                       @Valid @RequestBody FreehandUpdateDTO updateDTO) {
        freehandService.updateCategoryByAdmin(id, updateDTO);
        return Result.success();
    }

    /**
     * 删除任意手绘图，并同步删除对象存储中的文件
     */
    @PostMapping("/freehand/delete/{id}")
    public Result<Void> deleteFreehand(@PathVariable Long id) {
        freehandService.deleteByAdmin(id);
        return Result.success();
    }
}
