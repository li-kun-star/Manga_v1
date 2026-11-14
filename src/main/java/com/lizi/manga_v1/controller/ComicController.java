package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.ComicDTO;
import com.lizi.manga_v1.model.vo.ComicVO;
import com.lizi.manga_v1.model.vo.EpisodeVO;
import com.lizi.manga_v1.service.ComicService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/comic")
public class ComicController {
    @Resource
    private ComicService comicService;

    /**
     * 封面上传
     * @param file
     * @return
     */
    @PostMapping("/uploadCover")
    public Result<String> uploadCover(@RequestParam("file") MultipartFile file){
        String url = comicService.uploadCover(file);
        return Result.success(url);
    }

    /**
     * 动漫添加
     * @param comicDTO
     * @return
     */
    @PostMapping("/add")
    public Result<ComicVO> add(@RequestBody ComicDTO comicDTO){
        ComicVO vo = comicService.add(comicDTO);
        return Result.success(vo);
    }

    /**
     * 漫画分页查询
     */
    @GetMapping("/list")
    public Result<List<ComicVO>> getComic(){
        List<ComicVO> res = comicService.getComic();

        if(res == null || res.isEmpty()){
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return Result.success(res);
    }


    /**
     * 话数查询
     * @param comicID
     * @return
     */
    @GetMapping("/Episode")
    public Result<List<EpisodeVO>> getEpisode(@RequestParam Long comicID){
        List<EpisodeVO> res = comicService.getEpisode(comicID);

        if(res == null || res.isEmpty()){
            throw new BusinessException(ErrorCode.NOT_FOUND,"暂无内容，敬请期待");
        }
        return Result.success(res);
    }

}
