package com.lizi.manga_v1.constant;

public class RedisConstants {

    /** 注册邮箱验证码 */
    public static final String PREFIX_REGISTER = "register:code:";

    /** 验证码发送频率限制 */
    public static final String REGISTER_CODE_LIMIT = "register:code:limit:";

    /** 验证码错误次数 */
    public static final String REGISTER_CODE_FAIL = "register:code:fail:";

    /** 登录失败次数 */
    public static final String LOGIN_FAIL = "login:fail:";

    /** 当前登录用户 */
    public static final String USER_LOGIN_STATE = "user_login_state";
}
