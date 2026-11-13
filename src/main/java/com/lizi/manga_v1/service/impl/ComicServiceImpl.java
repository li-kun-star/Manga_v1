package com.lizi.manga_v1.service.impl;

import cn.hutool.core.util.IdUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.config.RufsFactory;
import com.lizi.manga_v1.service.ComicService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Paths;
import java.util.Set;

@Service
@Slf4j
public class ComicServiceImpl implements ComicService {
    @Resource
    private S3Client s3Client;

    @Value("${rufs.url}")
    private String url;

    public static Set<String> FILE_TYPE = Set.of("jpg", "jpeg", "png", "webp");

    private static  final String bucket = "cover";



    @Override
    public String uploadCover(MultipartFile file) {
        // 1. 空校验
        if (file == null || file.isEmpty()) {
            throw new BusinessException("文件为空");
        }

        // 2. 取原始文件名并做安全处理（可能为 null、可能带路径）
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.contains(".")) {
            throw new BusinessException("文件名不合法");
        }
        // 去掉可能带上的路径（老浏览器会传 C:\xxx\a.jpg）
        originalName = new File(originalName).getName();
        String end = originalName.substring(originalName.lastIndexOf(".") + 1).toLowerCase();

        // 3. 类型校验
        if (!FILE_TYPE.contains(end)) {
            throw new BusinessException("请上传图片类型文件");
        }

        // 4. 生成新文件名（UUID + 后缀），加目录前缀
        String fileName = IdUtil.randomUUID() + "." + end;

        // 5. 上传：用 MultipartFile 的输入流，而不是本地路径
        try (InputStream in = file.getInputStream()) {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(fileName)
                            .contentType(file.getContentType())   // 让浏览器/对象存储知道类型
                            .build(),
                    RequestBody.fromInputStream(in, file.getSize())   // 流式上传，避免全读进内存
            );
        } catch (IOException e) {
            throw new BusinessException("封面上传失败：" + e.getMessage());
        }

        // 6. 返回访问地址（按你的 rufs.url + bucket + key 拼）
        return url + "/" + bucket + "/" + fileName;
    }
}
