package com.lizi.manga_v1.service;

import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.model.dto.AdminUserUpdateDTO;
import com.lizi.manga_v1.model.dto.UserQueryDTO;
import com.lizi.manga_v1.model.vo.UserVO;

/**
 * 管理员用户管理服务。
 */
public interface AdminUserService {

    /**
     * 分页查询用户
     */
    PageResult<UserVO> listUsers(UserQueryDTO queryDTO);

    /**
     * 查看用户详情
     */
    UserVO getUserById(Long id);

    /**
     * 修改用户角色/状态
     *
     * @param operatorId 当前管理员 ID，用于阻止自我降权/禁用
     */
    void updateUser(Long id, AdminUserUpdateDTO updateDTO, Long operatorId);

    /**
     * 删除用户
     *
     * @param operatorId 当前管理员 ID，用于阻止删除自己
     */
    void deleteUser(Long id, Long operatorId);
}
