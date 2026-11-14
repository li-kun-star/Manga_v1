package com.lizi.manga_v1.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.entity.User;
import com.lizi.manga_v1.mapper.UserMapper;
import com.lizi.manga_v1.model.dto.UserLoginDTO;
import com.lizi.manga_v1.model.dto.UserQueryDTO;
import com.lizi.manga_v1.model.dto.UserRegisterDTO;
import com.lizi.manga_v1.model.dto.UserUpdateDTO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static com.lizi.manga_v1.constant.RedisConstants.USER_LOGIN_STATE;


@Service
@Slf4j
public class UserServiceImpl implements UserService {
    @Resource
    UserMapper userMapper;
    @Autowired
    private RedisTemplate<Object, Object> redisTemplate;

    @Resource
    private S3Client s3Client;

    @Value("${rufs.url}")
    private String url;


    private static final String bucket = "avatar";
    public static Set<String> FILE_TYPE = Set.of("jpg", "jpeg", "png", "webp");


    /**
     * 注册
     * @param userRegisterDTO
     */
    @Override
    public void register(UserRegisterDTO userRegisterDTO) {

        User user = BeanUtil.copyProperties(userRegisterDTO, User.class);


        //密码加密
        String hash = encrypt(userRegisterDTO.getPassword());
        user.setPassword(hash);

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
        //用户查询
        String password = encrypt(userLoginDTO.getPassword());
        User user = userMapper.CountIsExist(userLoginDTO.getUsername(), password);

        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "账号或密码错误");
        }

        //仅存轻量登录态 VO（不包含 password 等敏感字段）
        UserVO userVO = BeanUtil.copyProperties(user, UserVO.class);
        request.getSession().setAttribute(USER_LOGIN_STATE, userVO);
        log.info("登陆成功");

        return userVO;
    }


    /**
     * 登出
     * @param request
     * @return
     */
    @Override
    public Boolean logout(HttpServletRequest request) {
        Object userObject = request.getSession().getAttribute(USER_LOGIN_STATE);

        if (userObject == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "用户未登录");
        }

        request.getSession().invalidate();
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
        return address;
    }

    /**
     * 上传文件到对象存储，返回访问 URL
     * @param file
     * @return
     */
    private String uploadToS3(MultipartFile file) {
        // 1. 空校验
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "文件为空");
        }

        // 2. 取原始文件名并做安全处理（可能为 null、可能带路径）
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.contains(".")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "文件名不合法");
        }
        // 去掉可能带上的路径（老浏览器会传 C:\xxx\a.jpg）
        originalName = new File(originalName).getName();
        String end = originalName.substring(originalName.lastIndexOf(".") + 1).toLowerCase();

        // 3. 类型校验
        if (!FILE_TYPE.contains(end)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "请上传图片类型文件");
        }

        // 4. 生成新文件名（UUID + 后缀）
        String fileName = IdUtil.randomUUID() + "." + end;

        // 5. 上传：用 MultipartFile 的输入流，而不是本地路径
        try (InputStream in = file.getInputStream()) {
            PutObjectRequest.Builder putBuilder = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(fileName);
            if (file.getContentType() != null) {
                putBuilder.contentType(file.getContentType());
            }
            s3Client.putObject(
                    putBuilder.build(),
                    RequestBody.fromInputStream(in, file.getSize())
            );
        } catch (IOException e) {
            log.error("头像上传失败", e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "头像上传失败");
        }

        return url + "/" + bucket + "/" + fileName;
    }




    /**
     * 获取当前登录用户信息
     * @param request
     * @return
     */
    @Override
    public UserVO getCurrentUser(HttpServletRequest request) {
        Object userObject = request.getSession().getAttribute(USER_LOGIN_STATE);
        if (userObject == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "用户未登录");
        }
        return (UserVO) userObject;
    }

    /**
     * 根据 ID 查询用户
     * @param id
     * @return
     */
    @Override
    public UserVO getUserById(Long id) {
        User user = userMapper.getById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "用户不存在");
        }
        return BeanUtil.copyProperties(user, UserVO.class);
    }

    /**
     * 分页查询用户列表
     * @param queryDTO
     * @return
     */
    @Override
    public PageResult<UserVO> listUsers(UserQueryDTO queryDTO) {
        int offset = (queryDTO.getPageNum() - 1) * queryDTO.getPageSize();
        List<User> users = userMapper.listUsers(queryDTO.getKeyword(), offset, queryDTO.getPageSize());
        Long total = userMapper.countUsers(queryDTO.getKeyword());

        List<UserVO> voList = BeanUtil.copyToList(users, UserVO.class);
        return new PageResult<>(voList, total, queryDTO.getPageNum(), queryDTO.getPageSize());
    }

    /**
     * 根据 ID 更新用户信息
     * @param id
     * @param updateDTO
     */
    @Override
    public void updateUser(Long id, UserUpdateDTO updateDTO) {
        User user = new User();
        user.setId(id);
        BeanUtil.copyProperties(updateDTO, user);
        user.setUpdateTime(LocalDateTime.now());

        userMapper.updateUser(user);
        log.info("更新用户信息，userId={}", id);
    }

    /**
     * 更新当前登录用户信息
     * @param updateDTO
     * @param request
     */
    @Override
    public void updateCurrentUser(UserUpdateDTO updateDTO, HttpServletRequest request) {
        UserVO currentUser = getCurrentUser(request);
        updateUser(currentUser.getId(), updateDTO);
    }

    /**
     * 根据 ID 删除用户
     * @param id
     */
    @Override
    public void deleteUser(Long id) {
        User user = userMapper.getById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "用户不存在");
        }
        userMapper.deleteById(id);
        log.info("删除用户，userId={}", id);
    }

    /**
     * 密码加密
     * @param password
     * @return
     */
    private String encrypt(String password) {
        String salt = "lizigao";
        return DigestUtil.md5Hex(salt + password);
    }
}
