package com.lizi.manga_v1.controller;

import com.lizi.manga_v1.common.Result;
import com.lizi.manga_v1.model.dto.ComicDTO;
import com.lizi.manga_v1.model.vo.ComicVO;
import com.lizi.manga_v1.service.ComicService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/comic")
public class ComicController {
    @Resource
    private ComicService comicService;

    @PostMapping("/uploadCover")
    public Result<String> uploadCover(@RequestParam("file") MultipartFile file){
        String url = comicService.uploadCover(file);
        return Result.success(url);
    }



    @PostMapping("/add")
    public Result<ComicVO> add(@RequestBody ComicDTO comicDTO){
        return null;
    }

}
