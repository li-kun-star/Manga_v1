package com.lizi.manga_v1.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;


public interface ComicService {

    String uploadCover(MultipartFile file);
}
