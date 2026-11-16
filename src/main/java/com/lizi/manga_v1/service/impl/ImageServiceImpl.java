package com.lizi.manga_v1.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import com.lizi.manga_v1.common.PageResult;
import com.lizi.manga_v1.entity.Image;
import com.lizi.manga_v1.entity.User;
import com.lizi.manga_v1.mapper.ImageMapper;
import com.lizi.manga_v1.mapper.UserMapper;
import com.lizi.manga_v1.model.dto.ImageQueryDTO;
import com.lizi.manga_v1.model.dto.ImageUpdateDTO;
import com.lizi.manga_v1.model.vo.CategoryVO;
import com.lizi.manga_v1.model.vo.ImageUploaderVO;
import com.lizi.manga_v1.model.vo.ImageVO;
import com.lizi.manga_v1.model.vo.UserVO;
import com.lizi.manga_v1.service.ImageCategoryService;
import com.lizi.manga_v1.service.ImageService;
import com.lizi.manga_v1.util.CategoryValidator;
import com.lizi.manga_v1.util.ImageValidator;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static com.lizi.manga_v1.constant.RedisConstants.USER_LOGIN_STATE;

@Service
@Slf4j
public class ImageServiceImpl implements ImageService {

    /** 图片对象存储 bucket */
    private static final String BUCKET = "image";

    @Resource
    private ImageMapper imageMapper;

    @Resource
    private ImageCategoryService imageCategoryService;

    @Resource
    private UserMapper userMapper;

    @Resource
    private S3Client s3Client;

    @Value("${rufs.url}")
    private String url;

    @Override
    public ImageVO add(MultipartFile file, String category, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        String safeCategory = CategoryValidator.validate(category);
        CategoryVO categoryVO = imageCategoryService.resolveOrCreate(safeCategory);
        String objectKey = uploadToS3(file, userId, categoryVO.getName());

        Image image = new Image();
        image.setCategoryId(categoryVO.getId());
        image.setUserId(userId);
        image.setUrl(buildUrl(objectKey));
        image.setCategoryName(categoryVO.getName());

        try {
            imageMapper.add(image);
        } catch (RuntimeException e) {
            // 落库失败时尽力清理已上传对象，避免产生无引用文件
            deleteObjectQuietly(objectKey);
            throw e;
        }
        return toVO(image);
    }

    @Override
    public ImageVO getById(Long id) {
        Image image = imageMapper.getById(id);
        if (image == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "图片不存在");
        }

        ImageVO vo = toVO(image);
        User user = userMapper.getById(image.getUserId());
        if (user != null) {
            vo.setUploader(BeanUtil.copyProperties(user, ImageUploaderVO.class));
        }
        return vo;
    }

    @Override
    public PageResult<ImageVO> list(ImageQueryDTO queryDTO) {
        long offset = ((long) queryDTO.getPageNum() - 1) * queryDTO.getPageSize();

        List<Image> images = imageMapper.list(queryDTO.getCategoryId(), offset, queryDTO.getPageSize());
        Long total = imageMapper.count(queryDTO.getCategoryId());
        List<ImageVO> list = images.stream().map(this::toVO).toList();

        return new PageResult<>(list, total, queryDTO.getPageNum(), queryDTO.getPageSize());
    }

    @Override
    public void update(Long id, ImageUpdateDTO updateDTO, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        CategoryVO category = imageCategoryService.resolveOrCreate(updateDTO.getCategory());

        int rows = imageMapper.updateCategory(id, userId, category.getId());
        if (rows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "图片不存在");
        }
    }

    @Override
    public void delete(Long id, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        Image image = imageMapper.getByIdAndUserId(id, userId);
        if (image == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "图片不存在");
        }

        // 先删对象，失败则中止，保留数据库记录
        String objectKey = resolveObjectKey(image.getUrl());
        if (objectKey != null) {
            deleteObject(objectKey);
        }
        imageMapper.deleteByIdAndUserId(id, userId);
    }

    /**
     * 上传图片到 image bucket
     *
     * @return 对象 key
     */
    private String uploadToS3(MultipartFile file, Long userId, String category) {
        // 1. 通过文件头魔数识别真实类型，不信任文件名与 Content-Type
        ImageValidator.ImageFile imageFile = ImageValidator.validate(file);

        // 2. objectKey：{userId}/{category}/{uuid}.{ext}
        String objectKey = userId + "/" + category + "/" + IdUtil.randomUUID() + "." + imageFile.extension();

        // 3. 流式上传
        try (InputStream in = file.getInputStream()) {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(BUCKET)
                            .key(objectKey)
                            .contentType(imageFile.contentType())
                            .build(),
                    RequestBody.fromInputStream(in, file.getSize())
            );
        } catch (IOException | SdkException e) {
            log.error("图片上传失败，userId={}, key={}", userId, objectKey, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "图片上传失败");
        }

        return objectKey;
    }

    /**
     * 删除 bucket 中的对象；对象不存在视为成功，其他失败抛业务异常
     */
    private void deleteObject(String objectKey) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(BUCKET)
                    .key(objectKey)
                    .build());
        } catch (NoSuchKeyException e) {
            log.info("对象不存在，跳过删除：bucket={}, key={}", BUCKET, objectKey);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                log.info("对象不存在，跳过删除：bucket={}, key={}", BUCKET, objectKey);
                return;
            }
            log.error("对象删除失败：bucket={}, key={}", BUCKET, objectKey, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "删除文件失败");
        }
    }

    /**
     * 尽力删除对象，仅记录日志，不向外抛异常
     */
    private void deleteObjectQuietly(String objectKey) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(BUCKET)
                    .key(objectKey)
                    .build());
        } catch (SdkException e) {
            log.warn("回滚删除对象失败：bucket={}, key={}", BUCKET, objectKey, e);
        }
    }

    /**
     * 从访问地址中解析出对象 key，无法解析返回 null
     */
    private String resolveObjectKey(String fileUrl) {
        String prefix = url + "/" + BUCKET + "/";
        if (fileUrl == null || !fileUrl.startsWith(prefix)) {
            return null;
        }
        return fileUrl.substring(prefix.length());
    }

    private String buildUrl(String objectKey) {
        return url + "/" + BUCKET + "/" + objectKey;
    }

    private ImageVO toVO(Image image) {
        ImageVO vo = BeanUtil.copyProperties(image, ImageVO.class);
        vo.setCategory(image.getCategoryName());
        return vo;
    }

    /**
     * 从 Session 中取当前登录用户 ID
     */
    private Long getCurrentUserId(HttpServletRequest request) {
        Object userObject = request.getSession().getAttribute(USER_LOGIN_STATE);
        if (!(userObject instanceof UserVO user)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.getCode(), "用户未登录");
        }
        return user.getId();
    }
}
