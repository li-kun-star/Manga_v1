package com.lizi.manga_v1.service;

import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.model.dto.FreehandQueryDTO;
import com.lizi.manga_v1.model.dto.FreehandUpdateDTO;
import com.lizi.manga_v1.model.vo.FreehandVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.multipart.MultipartFile;

/**
 * 手绘图业务接口。
 */
public interface FreehandService {

    /**
     * 上传手绘图到 freehand bucket 并写入数据库
     *
     * @param file     图片文件
     * @param category 类别名称，不存在时自动创建
     * @param request  当前请求（取登录用户）
     * @return 新增的手绘图信息
     */
    FreehandVO add(MultipartFile file, String category, HttpServletRequest request);

    /**
     * 查询手绘图详情（任意登录用户可查看），并带上上传用户信息与当前用户点赞状态
     *
     * @param id      手绘图 ID
     * @param request 当前请求（取登录用户，游客可为空）
     * @return 手绘图信息
     */
    FreehandVO getById(Long id, HttpServletRequest request);

    /**
     * 分页查询全站手绘图列表
     *
     * @param queryDTO 查询条件
     * @param request  当前请求（取登录用户，游客可为空）
     * @return 分页结果
     */
    PageResult<FreehandVO> list(FreehandQueryDTO queryDTO, HttpServletRequest request);

    /**
     * 修改当前用户手绘图的类别
     *
     * @param id        手绘图 ID
     * @param updateDTO 更新入参
     * @param request   当前请求（取登录用户）
     */
    void update(Long id, FreehandUpdateDTO updateDTO, HttpServletRequest request);

    /**
     * 删除当前用户的手绘图，并同步删除 bucket 中的对象
     *
     * @param id      手绘图 ID
     * @param request 当前请求（取登录用户）
     */
    void delete(Long id, HttpServletRequest request);

    /**
     * 管理员修改任意手绘图的类别
     *
     * @param id        手绘图 ID
     * @param updateDTO 更新入参
     */
    void updateCategoryByAdmin(Long id, FreehandUpdateDTO updateDTO);

    /**
     * 管理员删除任意手绘图，并同步删除 bucket 中的对象
     *
     * @param id 手绘图 ID
     */
    void deleteByAdmin(Long id);
}
