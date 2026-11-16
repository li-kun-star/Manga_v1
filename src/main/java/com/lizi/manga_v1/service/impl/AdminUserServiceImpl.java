package com.lizi.manga_v1.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.constant.UserConstants;
import com.lizi.manga_v1.entity.User;
import com.lizi.manga_v1.mapper.UserMapper;
import com.lizi.manga_v1.model.dto.AdminUserUpdateDTO;
import com.lizi.manga_v1.model.dto.UserQueryDTO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.service.AdminUserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class AdminUserServiceImpl implements AdminUserService {

    @Resource
    private UserMapper userMapper;

    @Override
    public PageResult<UserVO> listUsers(UserQueryDTO queryDTO) {
        int offset = (queryDTO.getPageNum() - 1) * queryDTO.getPageSize();
        List<User> users = userMapper.listUsers(queryDTO.getKeyword(), offset, queryDTO.getPageSize());
        Long total = userMapper.countUsers(queryDTO.getKeyword());

        List<UserVO> voList = BeanUtil.copyToList(users, UserVO.class);
        return new PageResult<>(voList, total, queryDTO.getPageNum(), queryDTO.getPageSize());
    }

    @Override
    public UserVO getUserById(Long id) {
        User user = requireUser(id);
        return BeanUtil.copyProperties(user, UserVO.class);
    }

    @Override
    public void updateUser(Long id, AdminUserUpdateDTO updateDTO, Long operatorId) {
        requireUser(id);

        if (id.equals(operatorId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "不能修改自己的角色或状态");
        }
        if (updateDTO.getRole() == null && updateDTO.getStatus() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "没有需要更新的字段");
        }
        if (updateDTO.getRole() != null
                && updateDTO.getRole() != UserConstants.ROLE_USER
                && updateDTO.getRole() != UserConstants.ROLE_ADMIN) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色只能是 1 或 2");
        }
        if (updateDTO.getStatus() != null
                && updateDTO.getStatus() != UserConstants.STATUS_DISABLED
                && updateDTO.getStatus() != UserConstants.STATUS_NORMAL) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "状态只能是 0 或 1");
        }

        User user = new User();
        user.setId(id);
        user.setRole(updateDTO.getRole());
        user.setStatus(updateDTO.getStatus());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateUser(user);

        log.info("管理员更新用户，operatorId={}, userId={}, role={}, status={}",
                operatorId, id, updateDTO.getRole(), updateDTO.getStatus());
    }

    @Override
    public void deleteUser(Long id, Long operatorId) {
        if (id.equals(operatorId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "不能删除当前登录账号");
        }
        requireUser(id);
        userMapper.deleteById(id);
        log.info("管理员删除用户，operatorId={}, userId={}", operatorId, id);
    }

    private User requireUser(Long id) {
        User user = userMapper.getById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "用户不存在");
        }
        return user;
    }
}
