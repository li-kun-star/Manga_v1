package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.annotation.RequireAdmin;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.ActivitySaveDTO;
import com.lizi.manga_v1.model.vo.ActivityVO;
import com.lizi.manga_v1.service.ActivityService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 管理员活动配置接口，整类仅管理员可访问。
 */
@RequireAdmin
@RestController
@RequestMapping("/admin/activity")
public class AdminActivityController {

    @Resource
    private ActivityService activityService;

    /**
     * 全部活动（含草稿）
     */
    @GetMapping("/list")
    public Result<List<ActivityVO>> list() {
        return Result.success(activityService.adminList());
    }

    /**
     * 新建活动，published=false 时为草稿
     */
    @PostMapping("/add")
    public Result<ActivityVO> add(@Valid @RequestBody ActivitySaveDTO saveDTO) {
        return Result.success(activityService.create(saveDTO));
    }

    /**
     * 修改活动；把截止时间改到过去即可提前结束
     */
    @PostMapping("/update/{id}")
    public Result<ActivityVO> update(@PathVariable Long id,
                                     @Valid @RequestBody ActivitySaveDTO saveDTO) {
        return Result.success(activityService.update(id, saveDTO));
    }

    /**
     * 上传活动封面，返回对象存储直连地址
     */
    @PostMapping("/cover")
    public Result<String> uploadCover(@RequestParam("file") MultipartFile file) {
        return Result.success(activityService.uploadCover(file));
    }
}
