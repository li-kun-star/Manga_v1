package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.annotation.RequireAdmin;
import com.lizi.manga_v1.annotation.RequireLogin;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.ComicDTO;
import com.lizi.manga_v1.model.dto.ComicQueryDTO;
import com.lizi.manga_v1.model.vo.ComicVO;
import com.lizi.manga_v1.model.vo.EpisodeVO;
import com.lizi.manga_v1.service.ComicService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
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
    @RequireAdmin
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
    @RequireAdmin
    @PostMapping("/add")
    public Result<ComicVO> add(@RequestBody ComicDTO comicDTO){
        ComicVO vo = comicService.add(comicDTO);
        return Result.success(vo);
    }

    /**
     * 漫画分页查询
     * @param queryDTO 查询条件
     * @return 分页结果
     */
    @GetMapping("/list")
    public Result<PageResult<ComicVO>> listComics(@Valid ComicQueryDTO queryDTO){
        return Result.success(comicService.listComics(queryDTO));
    }


    /**
     * 漫画详情
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public Result<ComicVO> getComicById(@PathVariable Long id){
        return Result.success(comicService.getComicById(id));
    }

    /**
     * 话数查询
     * @param comicID
     * @return
     */
    @RequireLogin
    @GetMapping("/Episode")
    public Result<List<EpisodeVO>> getEpisode(@RequestParam Long comicID){
        List<EpisodeVO> res = comicService.getEpisode(comicID);

        if(res == null || res.isEmpty()){
            throw new BusinessException(ErrorCode.NOT_FOUND,"暂无内容，敬请期待");
        }
        return Result.success(res);
    }

}
