package com.lizi.manga_v1.service;

import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.model.dto.ComicDTO;
import com.lizi.manga_v1.model.dto.ComicQueryDTO;
import com.lizi.manga_v1.model.vo.ComicVO;
import com.lizi.manga_v1.model.vo.EpisodeVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;


public interface ComicService {

    /**
     * 封面上传
     * @param file
     * @return
     */
    String uploadCover(MultipartFile file);

    /**
     *漫画添加
     * @param comicDTO
     * @return
     */
    ComicVO add(ComicDTO comicDTO);

    /**
     * 分页查询漫画
     * @param queryDTO 查询条件
     * @return 分页结果
     */
    PageResult<ComicVO> listComics(ComicQueryDTO queryDTO);

    /**
     * 获取单部漫画详情
     * @param id 漫画 ID
     * @return 漫画详情
     */
    ComicVO getComicById(Long id);

    /**
     * 获取漫画的话数相关信息
     * @param comicID
     * @return
     */
    List<EpisodeVO> getEpisode(Long comicID);


}
