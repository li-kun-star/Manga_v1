package com.lizi.manga_v1.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.entity.Comic;
import com.lizi.manga_v1.mapper.ComicMapper;
import com.lizi.manga_v1.model.dto.ComicDTO;
import com.lizi.manga_v1.model.dto.ComicQueryDTO;
import com.lizi.manga_v1.model.vo.ComicVO;
import com.lizi.manga_v1.model.vo.EpisodeVO;
import com.lizi.manga_v1.service.ComicService;
import com.lizi.manga_v1.util.ImageValidator;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;


@Service
@Slf4j
public class ComicServiceImpl implements ComicService {
    @Resource
    private ComicMapper comicMapper;
    @Resource
    private S3Client s3Client;

    @Value("${rufs.url}")
    private String url;

    private static final String BUCKET = "cover";



    @Override
    public String uploadCover(MultipartFile file) {
        // 通过文件头魔数识别真实类型，不信任客户端扩展名与 Content-Type
        ImageValidator.ImageFile image = ImageValidator.validate(file);

        // 生成新文件名（UUID + 服务端识别出的后缀）
        String fileName = IdUtil.randomUUID() + "." + image.extension();

        // 上传：用 MultipartFile 的输入流，而不是本地路径
        try (InputStream in = file.getInputStream()) {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(BUCKET)
                            .key(fileName)
                            .contentType(image.contentType())   // 让浏览器/对象存储知道类型
                            .build(),
                    RequestBody.fromInputStream(in, file.getSize())   // 流式上传，避免全读进内存
            );
        } catch (IOException | SdkException e) {
            log.error("封面上传失败", e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "封面上传失败");
        }

        // 返回访问地址（按你的 rufs.url + bucket + key 拼）
        return url + "/" + BUCKET + "/" + fileName;
    }

    @Override
    public ComicVO add(ComicDTO comicDTO) {
        if(comicDTO == null){
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }

        if (comicDTO.getTitle() == null || comicDTO.getTitle().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "漫画名不能为空");
        }

        Comic comic = BeanUtil.copyProperties(comicDTO, Comic.class);
        if (comic.getCover() == null) {
            comic.setCover("");
        }
        if (comic.getTotalChapters() == null) {
            comic.setTotalChapters(0);
        }
        if (comic.getSort() == null) {
            comic.setSort(1);
        }
        LocalDateTime now = LocalDateTime.now();

        comic.setCreateTime(now);
        comic.setUpdateTime(now);

        comicMapper.add(comic);
        // 主键已由 useGeneratedKeys 回填到 comic.id
        return BeanUtil.copyProperties(comic, ComicVO.class);
    }

    @Override
    public PageResult<ComicVO> listComics(ComicQueryDTO queryDTO) {
        Integer pageNum = queryDTO.getPageNum();
        Integer pageSize = queryDTO.getPageSize();
        int offset = (pageNum - 1) * pageSize;

        List<ComicVO> list = comicMapper.listComics(queryDTO.getKeyword(), queryDTO.getSortBy(), offset, pageSize);
        Long total = comicMapper.countComics(queryDTO.getKeyword());

        return new PageResult<>(list, total, pageNum, pageSize);
    }

    @Override
    public ComicVO getComicById(Long id) {
        ComicVO comic = comicMapper.getById(id);
        if (comic == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "漫画不存在");
        }
        return comic;
    }

    @Override
    public List<EpisodeVO> getEpisode(Long comicID) {
        List<EpisodeVO> res = comicMapper.getEpisode(comicID);

        if(res==null || res.isEmpty()){
            throw new BusinessException(ErrorCode.NOT_FOUND,"资源暂不存在，敬请期待");
        }

        return res;
    }
}
