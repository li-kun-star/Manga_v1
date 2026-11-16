package com.lizi.manga_v1.interceptor;

import cn.hutool.json.JSONConfig;
import cn.hutool.json.JSONUtil;
import com.lizi.manga_v1.annotation.RequireAdmin;
import com.lizi.manga_v1.annotation.RequireLogin;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.constant.UserConstants;
import com.lizi.manga_v1.entity.User;
import com.lizi.manga_v1.mapper.UserMapper;
import com.lizi.manga_v1.model.vo.UserVO;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static com.lizi.manga_v1.constant.RedisConstants.USER_LOGIN_STATE;

/**
 * 登录与管理员权限拦截器。
 * <p>
 * 只拦截标注了 {@link RequireLogin} 或 {@link RequireAdmin} 的接口；
 * 每次请求都会从数据库读取最新角色与状态，保证禁用账号立即失效、角色变更即时生效。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final JSONConfig JSON_CONFIG = JSONConfig.create().setIgnoreNullValue(false);

    @Resource
    private UserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        boolean requireAdmin = hasAnnotation(handlerMethod, RequireAdmin.class);
        boolean requireLogin = requireAdmin || hasAnnotation(handlerMethod, RequireLogin.class);
        if (!requireLogin) {
            return true;
        }

        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute(USER_LOGIN_STATE);
        if (!(sessionUser instanceof UserVO userVO) || userVO.getId() == null) {
            writeError(response, HttpStatus.UNAUTHORIZED, "用户未登录");
            return false;
        }

        User user = userMapper.getById(userVO.getId());
        if (user == null) {
            session.invalidate();
            writeError(response, HttpStatus.UNAUTHORIZED, "登录状态已失效，请重新登录");
            return false;
        }

        if (!Objects.equals(user.getStatus(), UserConstants.STATUS_NORMAL)) {
            session.invalidate();
            writeError(response, HttpStatus.FORBIDDEN, "账号已被禁用，请联系管理员");
            return false;
        }

        if (requireAdmin && !Objects.equals(user.getRole(), UserConstants.ROLE_ADMIN)) {
            writeError(response, HttpStatus.FORBIDDEN, "没有管理员权限");
            return false;
        }

        // 角色/状态被管理员修改后，同步更新 Session 中的快照
        if (!Objects.equals(userVO.getRole(), user.getRole()) || !Objects.equals(userVO.getStatus(), user.getStatus())) {
            userVO.setRole(user.getRole());
            userVO.setStatus(user.getStatus());
            session.setAttribute(USER_LOGIN_STATE, userVO);
        }
        return true;
    }

    private boolean hasAnnotation(HandlerMethod handlerMethod, Class<? extends Annotation> type) {
        if (AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getMethod(), type) != null) {
            return true;
        }
        return AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), type) != null;
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(JSONUtil.toJsonStr(Result.fail(status.value(), message), JSON_CONFIG));
    }
}
