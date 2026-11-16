package com.lizi.manga_v1.service;

import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.model.dto.ImageQueryDTO;
import com.lizi.manga_v1.model.dto.ImageUpdateDTO;
import com.lizi.manga_v1.model.vo.ImageVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.multipart.MultipartFile;

/**
 * 图片业务接口。
 */
public interface ImageService {

    /**
     * 上传图片到 image bucket 并写入数据库
     *
     * @param file     图片文件
     * @param category 类别名称，不存在时自动创建
     * @param request  当前请求（取登录用户）
     * @return 新增的图片信息
     */
    ImageVO add(MultipartFile file, String category, HttpServletRequest request);

    /**
     * 查询全站图片详情，并带上上传用户信息与当前用户点赞状态
     *
     * @param id      图片 ID
     * @param request 当前请求（取登录用户，游客可为空）
     * @return 图片信息
     */
    ImageVO getById(Long id, HttpServletRequest request);

    /**
     * 分页查询全站图片列表
     *
     * @param queryDTO 查询条件
     * @param request  当前请求（取登录用户，游客可为空）
     * @return 分页结果
     */
    PageResult<ImageVO> list(ImageQueryDTO queryDTO, HttpServletRequest request);

    /**
     * 修改当前用户图片的类别
     *
     * @param id        图片 ID
     * @param updateDTO 更新入参
     * @param request   当前请求（取登录用户）
     */
    void update(Long id, ImageUpdateDTO updateDTO, HttpServletRequest request);

    /**
     * 删除当前用户的图片，并同步删除 bucket 中的对象
     *
     * @param id      图片 ID
     * @param request 当前请求（取登录用户）
     */
    void delete(Long id, HttpServletRequest request);

    /**
     * 管理员修改任意图片的类别
     *
     * @param id        图片 ID
     * @param updateDTO 更新入参
     */
    void updateCategoryByAdmin(Long id, ImageUpdateDTO updateDTO);

    /**
     * 管理员删除任意图片，并同步删除 bucket 中的对象
     *
     * @param id 图片 ID
     */
    void deleteByAdmin(Long id);
}
