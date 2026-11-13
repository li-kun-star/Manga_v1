package com.lizi.manga_v1.service;


import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.model.dto.UserLoginDTO;
import com.lizi.manga_v1.model.dto.UserQueryDTO;
import com.lizi.manga_v1.model.dto.UserRegisterDTO;
import com.lizi.manga_v1.model.dto.UserUpdateDTO;
import com.lizi.manga_v1.model.vo.UserVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.multipart.MultipartFile;


public interface UserService {
    /**
     * 注册
     * @param userRegisterDTO
     */
    void register(@Valid UserRegisterDTO userRegisterDTO);

    /**
     * 登陆
     * @param userLoginDTO
     * @param request
     * @return
     */
    UserVO login(@Valid UserLoginDTO userLoginDTO, HttpServletRequest request);

    /**
     * 登出
     * @param request
     * @return
     */
    Boolean logout(HttpServletRequest request);

    /**
     * 预上传头像（注册前使用），仅上传对象存储并返回 URL，不落库
     * @param file
     * @return 头像访问 URL
     */
    String preUploadAvatar(MultipartFile file);

    /**
     * 修改当前登录用户头像，上传后并更新数据库
     * @param file
     * @param request
     * @return 头像访问 URL
     */
    String updateAvatar(MultipartFile file, HttpServletRequest request);



    /**
     * 获取当前登录用户信息
     * @param request
     * @return
     */
    UserVO getCurrentUser(HttpServletRequest request);

    /**
     * 根据 ID 查询用户
     * @param id
     * @return
     */
    UserVO getUserById(Long id);

    /**
     * 分页查询用户列表
     * @param queryDTO
     * @return
     */
    PageResult<UserVO> listUsers(UserQueryDTO queryDTO);

    /**
     * 根据 ID 更新用户信息
     * @param id
     * @param updateDTO
     */
    void updateUser(Long id, UserUpdateDTO updateDTO);

    /**
     * 更新当前登录用户信息
     * @param updateDTO
     * @param request
     */
    void updateCurrentUser(UserUpdateDTO updateDTO, HttpServletRequest request);

    /**
     * 根据 ID 删除用户
     * @param id
     */
    void deleteUser(Long id);
}
