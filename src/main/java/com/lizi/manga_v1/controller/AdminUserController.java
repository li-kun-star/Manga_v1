package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.annotation.RequireAdmin;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.AdminUserUpdateDTO;
import com.lizi.manga_v1.model.dto.UserQueryDTO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.service.AdminUserService;
import com.lizi.manga_v1.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * 管理员用户管理接口，整类仅管理员可访问。
 */
@RequireAdmin
@RestController
@RequestMapping("/admin/user")
public class AdminUserController {

    @Resource
    private AdminUserService adminUserService;

    @Resource
    private UserService userService;

    /**
     * 分页查询用户列表
     */
    @GetMapping("/list")
    public Result<PageResult<UserVO>> listUsers(@Valid UserQueryDTO queryDTO) {
        return Result.success(adminUserService.listUsers(queryDTO));
    }

    /**
     * 查看用户详情
     */
    @GetMapping("/{id}")
    public Result<UserVO> getUserById(@PathVariable Long id) {
        return Result.success(adminUserService.getUserById(id));
    }

    /**
     * 修改用户角色 / 状态
     */
    @PostMapping("/update/{id}")
    public Result<Void> updateUser(@PathVariable Long id,
                                   @Valid @RequestBody AdminUserUpdateDTO updateDTO,
                                   HttpServletRequest request) {
        adminUserService.updateUser(id, updateDTO, currentUserId(request));
        return Result.success();
    }

    /**
     * 删除用户
     */
    @PostMapping("/delete/{id}")
    public Result<Void> deleteUser(@PathVariable Long id, HttpServletRequest request) {
        adminUserService.deleteUser(id, currentUserId(request));
        return Result.success();
    }

    private Long currentUserId(HttpServletRequest request) {
        return userService.getCurrentUser(request).getId();
    }
}
