package com.lizi.manga_v1.entity;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户表实体，对应 blog.user 表。
 */
@Data
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private Long id;

    /** 用户名，唯一 */
    private String username;

    /** 密码（加密后存储） */
    private String password;

    /** 昵称 */
    private String nickname;

    /** 邮箱 */
    private String email;

    /** 头像地址 */
    private String avatar;

    /** 角色：1-普通用户，其他值按业务约定扩展 */
    private Integer role;

    /** 状态：1-正常，其他值按业务约定扩展 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
