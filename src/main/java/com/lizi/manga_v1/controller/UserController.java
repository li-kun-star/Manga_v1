package com.lizi.manga_v1.controller;



import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.UserLoginDTO;
import com.lizi.manga_v1.model.dto.UserQueryDTO;
import com.lizi.manga_v1.model.dto.UserRegisterDTO;
import com.lizi.manga_v1.model.dto.UserUpdateDTO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.service.EmailService;
import com.lizi.manga_v1.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/user")
public class UserController {
    @Resource
    private UserService userService;

    @Resource
    private EmailService emailService;


    /**
     * 注册
     * @param userRegisterDTO
     * @return
     */
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody UserRegisterDTO userRegisterDTO) {
        //验证邮箱是否已经存在
        Integer count = emailService.getCount(userRegisterDTO.getEmail());

        if (count != null) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "该邮箱已经被注册");
        }

        //邮箱验证，验证成功放行注册
        boolean isPassed = emailService.check(userRegisterDTO.getEmail(), userRegisterDTO.getCode());

        if (!isPassed) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "验证码错误");
        }

        //邮箱校验通过，开始存入数据库
        userService.register(userRegisterDTO);

        return Result.success();
    }

    /**
     * 登陆
     * @param userLoginDTO
     * @param request
     * @return
     */
    @PostMapping("/login")
    public Result<UserVO> login(@Valid @RequestBody UserLoginDTO userLoginDTO, HttpServletRequest request) {
        UserVO userVO = userService.login(userLoginDTO, request);
        return Result.success(userVO);
    }

    /**
     * 登出
     * @param request
     * @return
     */
    @PostMapping("/logout")
    public Result<Boolean> logout(HttpServletRequest request) {
        Boolean result = userService.logout(request);
        return Result.success(result);
    }


    /**
     * 预上传头像（注册前使用），仅返回 URL，不落库
     * @param file
     * @return
     */
    @PostMapping("/avatar/pre-upload")
    public Result<String> preUploadAvatar(@RequestParam("file") MultipartFile file) {
        String address = userService.preUploadAvatar(file);
        return Result.success(address);
    }

    /**
     * 修改当前登录用户头像
     * @param file
     * @param request
     * @return
     */
    @PostMapping("/avatar")
    public Result<String> updateAvatar(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
        String address = userService.updateAvatar(file, request);
        return Result.success(address);
    }


    /**
     * 获取当前登录用户信息
     * @param request
     * @return
     */
    @GetMapping("/me")
    public Result<UserVO> getCurrentUser(HttpServletRequest request) {
        UserVO userVO = userService.getCurrentUser(request);
        return Result.success(userVO);
    }

    /**
     * 根据 ID 查询用户
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public Result<UserVO> getUserById(@PathVariable Long id) {
        UserVO userVO = userService.getUserById(id);
        return Result.success(userVO);
    }

    /**
     * 分页查询用户列表
     * @param queryDTO
     * @return
     */
    @GetMapping("/list")
    public Result<PageResult<UserVO>> listUsers(@Valid UserQueryDTO queryDTO) {
        PageResult<UserVO> pageResult = userService.listUsers(queryDTO);
        return Result.success(pageResult);
    }

    /**
     * 根据 ID 更新用户信息
     * @param id
     * @param updateDTO
     * @return
     */
    @PostMapping("/update/{id}")
    public Result<Void> updateUser(@PathVariable Long id, @Valid @RequestBody UserUpdateDTO updateDTO) {
        userService.updateUser(id, updateDTO);
        return Result.success();
    }

    /**
     * 更新当前登录用户信息
     * @param updateDTO
     * @param request
     * @return
     */
    @PostMapping("/update/me")
    public Result<Void> updateCurrentUser(@Valid @RequestBody UserUpdateDTO updateDTO, HttpServletRequest request) {
        userService.updateCurrentUser(updateDTO, request);
        return Result.success();
    }

    /**
     * 根据 ID 删除用户
     * @param id
     * @return
     */
    @PostMapping("/delete/{id}")
    public Result<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return Result.success();
    }
}
