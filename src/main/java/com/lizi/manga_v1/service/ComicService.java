package com.lizi.manga_v1.service;

import com.lizi.manga_v1.model.dto.ComicDTO;
import com.lizi.manga_v1.model.vo.ComicVO;
import com.lizi.manga_v1.model.vo.EpisodeVO;
import org.springframework.stereotype.Service;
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
     * 获取漫画
     * @return
     */
    List<ComicVO> getComic();

    /**
     * 获取漫画的话数相关信息
     * @param comicID
     * @return
     */
    List<EpisodeVO> getEpisode(Long comicID);


}
