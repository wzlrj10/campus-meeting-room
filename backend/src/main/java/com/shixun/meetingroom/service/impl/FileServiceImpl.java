package com.shixun.meetingroom.service.impl;

import com.shixun.meetingroom.exception.BusinessException;
import com.shixun.meetingroom.service.FileService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

@Service
public class FileServiceImpl implements FileService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "pdf", "doc", "docx");

    @Value("${app.upload.path}")
    private String uploadPath;

    @Value("${app.upload.url-prefix}")
    private String uploadUrlPrefix;

    @Override
    public String upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择上传文件");
        }
        String originalFilename = file.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase();
        }
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BusinessException("仅支持图片、PDF、Word 文件");
        }
        String dateDir = LocalDate.now().toString();
        String filename = UUID.randomUUID() + "." + extension;
        Path dir = Path.of(uploadPath, dateDir);
        try {
            Files.createDirectories(dir);
            file.transferTo(dir.resolve(filename));
            return uploadUrlPrefix + dateDir + "/" + filename;
        } catch (IOException exception) {
            throw new BusinessException("文件上传失败");
        }
    }
}
