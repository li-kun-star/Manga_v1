package com.lizi.manga_v1.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.BCrypt;
import cn.hutool.crypto.digest.DigestUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.constant.UserConstants;
import com.lizi.manga_v1.entity.User;
import com.lizi.manga_v1.mapper.UserMapper;
import com.lizi.manga_v1.model.dto.UserLoginDTO;
import com.lizi.manga_v1.model.dto.UserRegisterDTO;
import com.lizi.manga_v1.model.dto.UserUpdateDTO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.service.UserService;
import com.lizi.manga_v1.util.ImageValidator;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.regex.Pattern;

import static com.lizi.manga_v1.constant.RedisConstants.LOGIN_FAIL;
import static com.lizi.manga_v1.constant.RedisConstants.USER_LOGIN_STATE;


@Service
@Slf4j
public class UserServiceImpl implements UserService {

    /** 旧版 MD5 加盐使用的固定盐，仅用于兼容迁移存量密码 */
    private static final String LEGACY_SALT = "lizigao";

    /** 32 位十六进制视为旧版 MD5 密码 */
    private static final Pattern LEGACY_MD5 = Pattern.compile("^[a-fA-F0-9]{32}$");

    /** 连续登录失败次数上限 */
    private static final int MAX_LOGIN_FAIL = 5;

    /** 登录失败计数窗口 */
    private static final Duration LOGIN_FAIL_WINDOW = Duration.ofMinutes(15);

    private static final String BUCKET = "avatar";

    @Resource
    private UserMapper userMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private S3Client s3Client;

    @Value("${rufs.url}")
    private String url;


    /**
     * 注册
     * @param userRegisterDTO
     */
    @Override
    public void register(UserRegisterDTO userRegisterDTO) {
        Integer usernameCount = userMapper.getUsernameCount(userRegisterDTO.getUsername());
        if (usernameCount != null && usernameCount > 0) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "该用户名已被注册");
        }
        if (userMapper.getEmailCount(userRegisterDTO.getEmail()) != null) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "该邮箱已经被注册");
        }

        User user = BeanUtil.copyProperties(userRegisterDTO, User.class);

        // 密码使用 BCrypt 加随机盐存储
        user.setPassword(encodePassword(userRegisterDTO.getPassword()));

        //时间
        LocalDateTime time = LocalDateTime.now();
        user.setCreateTime(time);
        user.setUpdateTime(time);

        //插入数据库
        userMapper.register(user);
    }


    /**
     * 登陆
     * @param userLoginDTO
     * @param request
     * @return
     */
    @Override
    public UserVO login(UserLoginDTO userLoginDTO, HttpServletRequest request) {
        String username = userLoginDTO.getUsername();
        ensureLoginAllowed(username);

        User user = userMapper.getByUsername(username);
        if (user == null || !matchesPassword(userLoginDTO.getPassword(), user.getPassword())) {
            recordLoginFailure(username);
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "账号或密码错误");
        }

        if (!Objects.equals(user.getStatus(), UserConstants.STATUS_NORMAL)) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "账号已被禁用，请联系管理员");
        }

        clearLoginFailure(username);

        // 旧版 MD5 密码校验通过后自动升级为 BCrypt
        if (isLegacyHash(user.getPassword())) {
            userMapper.updatePassword(user.getId(), encodePassword(userLoginDTO.getPassword()), LocalDateTime.now());
            log.info("用户密码已升级为 BCrypt，userId={}", user.getId());
        }

        //仅存轻量登录态 VO（不包含 password 等敏感字段）
        UserVO userVO = BeanUtil.copyProperties(user, UserVO.class);
        HttpSession session = request.getSession(true);
        // 防止会话固定攻击：登录成功后轮换 SessionId
        request.changeSessionId();
        session.setAttribute(USER_LOGIN_STATE, userVO);
        log.info("登陆成功，userId={}", user.getId());

        return userVO;
    }


    /**
     * 登出
     * @param request
     * @return
     */
    @Override
    public Boolean logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object userObject = session == null ? null : session.getAttribute(USER_LOGIN_STATE);

        if (userObject == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "用户未登录");
        }

        session.invalidate();
        log.info("用户登出");
        return true;
    }


    /**
     * 预上传头像（注册前使用），仅上传对象存储并返回 URL，不落库
     * @param file
     * @return 头像访问 URL
     */
    @Override
    public String preUploadAvatar(MultipartFile file) {
        return uploadToS3(file);
    }

    /**
     * 修改当前登录用户头像，上传后并更新数据库
     * @param file
     * @param request
     * @return 头像访问 URL
     */
    @Override
    public String updateAvatar(MultipartFile file, HttpServletRequest request) {
        UserVO currentUser = getCurrentUser(request);
        String address = uploadToS3(file);
        userMapper.uploadAvatar(address, currentUser.getId());
        refreshSessionUser(request, currentUser.getId());
        return address;
    }

    /**
     * 上传文件到对象存储，返回访问 URL
     * @param file
     * @return
     */
    private String uploadToS3(MultipartFile file) {
        // 通过文件头魔数识别真实类型，不信任客户端扩展名与 Content-Type
        ImageValidator.ImageFile image = ImageValidator.validate(file);
        String fileName = IdUtil.randomUUID() + "." + image.extension();

        try (InputStream in = file.getInputStream()) {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(BUCKET)
                            .key(fileName)
                            .contentType(image.contentType())
                            .build(),
                    RequestBody.fromInputStream(in, file.getSize())
            );
        } catch (IOException | SdkException e) {
            log.error("头像上传失败", e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "头像上传失败");
        }

        return url + "/" + BUCKET + "/" + fileName;
    }




    /**
     * 获取当前登录用户信息
     * @param request
     * @return
     */
    @Override
    public UserVO getCurrentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object userObject = session == null ? null : session.getAttribute(USER_LOGIN_STATE);
        if (!(userObject instanceof UserVO userVO)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "用户未登录");
        }
        return userVO;
    }

    /**
     * 根据 ID 查询用户，仅本人或管理员可查看
     * @param id
     * @param request
     * @return
     */
    @Override
    public UserVO getUserById(Long id, HttpServletRequest request) {
        UserVO currentUser = getCurrentUser(request);
        boolean isSelf = currentUser.getId().equals(id);
        boolean isAdmin = Objects.equals(currentUser.getRole(), UserConstants.ROLE_ADMIN);
        if (!isSelf && !isAdmin) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "没有访问权限");
        }

        User user = userMapper.getById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "用户不存在");
        }
        return BeanUtil.copyProperties(user, UserVO.class);
    }

    /**
     * 更新当前登录用户资料（仅昵称、邮箱）
     * @param updateDTO
     * @param request
     */
    @Override
    public void updateCurrentUser(UserUpdateDTO updateDTO, HttpServletRequest request) {
        UserVO currentUser = getCurrentUser(request);

        if (updateDTO.getNickname() == null && updateDTO.getEmail() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "没有需要更新的字段");
        }
        if (updateDTO.getEmail() != null) {
            if (!StringUtils.hasText(updateDTO.getEmail())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "邮箱不能为空");
            }
            if (userMapper.countEmailExcludingId(updateDTO.getEmail(), currentUser.getId()) > 0) {
                throw new BusinessException(ErrorCode.CONFLICT.getCode(), "该邮箱已经被注册");
            }
        }

        User user = new User();
        user.setId(currentUser.getId());
        user.setNickname(updateDTO.getNickname());
        user.setEmail(updateDTO.getEmail());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateUser(user);

        refreshSessionUser(request, currentUser.getId());
        log.info("更新用户资料，userId={}", currentUser.getId());
    }

    /**
     * 从数据库刷新 Session 中的用户快照
     */
    private void refreshSessionUser(HttpServletRequest request, Long userId) {
        User user = userMapper.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "登录状态已失效，请重新登录");
        }
        request.getSession(true).setAttribute(USER_LOGIN_STATE, BeanUtil.copyProperties(user, UserVO.class));
    }

    /**
     * BCrypt 加密（每次生成随机盐）
     */
    private String encodePassword(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt());
    }

    private boolean isLegacyHash(String password) {
        return password != null && LEGACY_MD5.matcher(password).matches();
    }

    /**
     * 兼容校验：32 位 MD5 走旧逻辑，其余按 BCrypt 校验
     */
    private boolean matchesPassword(String rawPassword, String storedPassword) {
        if (!StringUtils.hasText(storedPassword)) {
            return false;
        }
        if (isLegacyHash(storedPassword)) {
            String legacyHash = DigestUtil.md5Hex(LEGACY_SALT + rawPassword);
            return MessageDigest.isEqual(
                    legacyHash.getBytes(StandardCharsets.UTF_8),
                    storedPassword.toLowerCase().getBytes(StandardCharsets.UTF_8));
        }
        try {
            return BCrypt.checkpw(rawPassword, storedPassword);
        } catch (IllegalArgumentException e) {
            log.warn("密码哈希格式不合法");
            return false;
        }
    }

    private void ensureLoginAllowed(String username) {
        String value = stringRedisTemplate.opsForValue().get(LOGIN_FAIL + username);
        int failCount = 0;
        if (value != null) {
            try {
                failCount = Integer.parseInt(value);
            } catch (NumberFormatException ignored) {
                // 计数异常时按未锁定处理
            }
        }
        if (failCount >= MAX_LOGIN_FAIL) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS.getCode(), "密码错误次数过多，请15分钟后再试");
        }
    }

    private void recordLoginFailure(String username) {
        String key = LOGIN_FAIL + username;
        Long count = stringRedisTemplate.opsForValue().increment(key);
        if (count != null && (count == 1L || count >= MAX_LOGIN_FAIL)) {
            stringRedisTemplate.expire(key, LOGIN_FAIL_WINDOW);
        }
    }

    private void clearLoginFailure(String username) {
        stringRedisTemplate.delete(LOGIN_FAIL + username);
    }
}
