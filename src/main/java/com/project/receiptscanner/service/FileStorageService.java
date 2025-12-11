package com.project.receiptscanner.service;

import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;

public interface FileStorageService {
    /**
     * Uploads a file and returns the public/access URL or key.
     */
    String uploadFile(MultipartFile file, String userId) throws IOException;
}
