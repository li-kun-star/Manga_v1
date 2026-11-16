package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.annotation.RequireAdmin;
import com.lizi.manga_v1.annotation.RequireLogin;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.CategoryDTO;
import com.lizi.manga_v1.model.dto.FreehandQueryDTO;
import com.lizi.manga_v1.model.dto.FreehandUpdateDTO;
import com.lizi.manga_v1.model.vo.CategoryVO;
import com.lizi.manga_v1.model.vo.FreehandVO;
import com.lizi.manga_v1.service.FreehandCategoryService;
import com.lizi.manga_v1.service.FreehandService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/freehand")
public class FreehandController {

    @Resource
    private FreehandService freehandService;

    @Resource
    private FreehandCategoryService freehandCategoryService;

    /**
     * 上传手绘图并写入数据库
     *
     * @param file     图片文件
     * @param category 类别名称，不存在时自动创建
     * @param request  当前请求（取登录用户）
     * @return 新增的手绘图信息
     */
    @RequireLogin
    @PostMapping("/add")
    public Result<FreehandVO> add(@RequestParam("file") MultipartFile file,
                                  @RequestParam("category") String category,
                                  HttpServletRequest request) {
        return Result.success(freehandService.add(file, category, request));
    }

    /**
     * 查询手绘图详情（任意登录用户可查看），返回上传用户信息与当前用户点赞状态
     *
     * @param id      手绘图 ID
     * @param request 当前请求（取登录用户，游客可为空）
     * @return 手绘图信息
     */
    @RequireLogin
    @GetMapping("/{id}")
    public Result<FreehandVO> getById(@PathVariable Long id, HttpServletRequest request) {
        return Result.success(freehandService.getById(id, request));
    }

    /**
     * 分页查询全站手绘图列表
     *
     * @param queryDTO 查询条件
     * @param request  当前请求（取登录用户，游客可为空）
     * @return 分页结果
     */
    @GetMapping("/list")
    public Result<PageResult<FreehandVO>> list(@Valid FreehandQueryDTO queryDTO, HttpServletRequest request) {
        return Result.success(freehandService.list(queryDTO, request));
    }

    /**
     * 查询有手绘图引用的类别（公开，用于筛选与上传联想）
     *
     * @return 类别列表
     */
    @GetMapping("/categories")
    public Result<List<CategoryVO>> categories() {
        return Result.success(freehandCategoryService.listUsed());
    }

    /**
     * 查询全部手绘图类别（含空类别，仅管理员）
     *
     * @return 类别列表
     */
    @RequireAdmin
    @GetMapping("/categories/all")
    public Result<List<CategoryVO>> allCategories() {
        return Result.success(freehandCategoryService.listAll());
    }

    /**
     * 新增手绘图类别（登录用户可用，同名返回 409）
     *
     * @param categoryDTO 类别名称
     * @return 新增的类别
     */
    @RequireLogin
    @PostMapping("/categories/add")
    public Result<CategoryVO> addCategory(@Valid @RequestBody CategoryDTO categoryDTO) {
        return Result.success(freehandCategoryService.add(categoryDTO.getName()));
    }

    /**
     * 修改手绘图类别名称（仅管理员）
     *
     * @param id          类别 ID
     * @param categoryDTO 新名称
     * @return 操作结果
     */
    @RequireAdmin
    @PostMapping("/categories/update/{id}")
    public Result<Void> updateCategory(@PathVariable Long id,
                                       @Valid @RequestBody CategoryDTO categoryDTO) {
        freehandCategoryService.rename(id, categoryDTO.getName());
        return Result.success();
    }

    /**
     * 删除手绘图类别（仅管理员，仍被引用时返回 409）
     *
     * @param id 类别 ID
     * @return 操作结果
     */
    @RequireAdmin
    @PostMapping("/categories/delete/{id}")
    public Result<Void> deleteCategory(@PathVariable Long id) {
        freehandCategoryService.delete(id);
        return Result.success();
    }

    /**
     * 修改当前用户手绘图的类别
     *
     * @param id        手绘图 ID
     * @param updateDTO 更新入参
     * @param request   当前请求（取登录用户）
     * @return 操作结果
     */
    @RequireLogin
    @PostMapping("/update/{id}")
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody FreehandUpdateDTO updateDTO,
                               HttpServletRequest request) {
        freehandService.update(id, updateDTO, request);
        return Result.success();
    }

    /**
     * 删除当前用户的手绘图（同步删除 bucket 对象）
     *
     * @param id      手绘图 ID
     * @param request 当前请求（取登录用户）
     * @return 操作结果
     */
    @RequireLogin
    @PostMapping("/delete/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        freehandService.delete(id, request);
        return Result.success();
    }
}
