package com.lizi.manga_v1.constant;

/**
 * 用户角色与状态常量，避免业务代码散落魔法值。
 */
public final class UserConstants {

    private UserConstants() {
    }

    /** 角色：普通用户 */
    public static final int ROLE_USER = 1;

    /** 角色：管理员 */
    public static final int ROLE_ADMIN = 2;

    /** 状态：禁用 */
    public static final int STATUS_DISABLED = 0;

    /** 状态：正常 */
    public static final int STATUS_NORMAL = 1;
}
