package com.lizi.manga_v1.util;

import com.lizi.manga_v1.Exception.BusinessException;
import com.lizi.manga_v1.common.ErrorCode;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

/**
 * 图片文件校验：通过文件头魔数识别真实类型，不信任客户端文件名与 Content-Type。
 */
public final class ImageValidator {

    private ImageValidator() {
    }

    /**
     * 校验上传文件是否为受支持的图片，并返回服务端识别的扩展名与 Content-Type。
     *
     * @param file 上传文件
     * @return 图片元信息
     */
    public static ImageFile validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "文件为空");
        }

        byte[] header = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(header, 0, header.length);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "文件读取失败");
        }

        if (isJpeg(header, read)) {
            return new ImageFile("jpg", "image/jpeg");
        }
        if (isPng(header, read)) {
            return new ImageFile("png", "image/png");
        }
        if (isWebp(header, read)) {
            return new ImageFile("webp", "image/webp");
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "仅支持 jpg / jpeg / png / webp 图片");
    }

    private static boolean isJpeg(byte[] header, int read) {
        return read >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF;
    }

    private static boolean isPng(byte[] header, int read) {
        byte[] signature = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        if (read < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (header[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean isWebp(byte[] header, int read) {
        if (read < 12) {
            return false;
        }
        return header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
    }

    /**
     * 服务端识别出的图片类型。
     *
     * @param extension   扩展名（不含点）
     * @param contentType MIME 类型
     */
    public record ImageFile(String extension, String contentType) {
    }
}
