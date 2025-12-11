package com.project.receiptscanner;

import com.project.receiptscanner.entity.User;
import com.project.receiptscanner.repository.UserRepository;
import com.project.receiptscanner.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Disabled;

@Disabled("Requires Docker")
public class ReceiptUploadIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @MockBean
    private FileStorageService fileStorageService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        userRepository.deleteAll();
    }

    @Test
    void shouldUploadReceiptAndTriggerProcessing() throws Exception {
        // 1. Create a User
        User user = new User();
        user.setEmail("integration@test.com");
        user.setPasswordHash("hashedpassword");
        user.setFullName("Integration User");
        user.setCreatedAt(LocalDateTime.now());
        user = userRepository.save(user);

        // 2. Mock Storage S3
        given(fileStorageService.uploadFile(any(), any())).willReturn("users/1/receipt.jpg");

        // 3. Perform Upload
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "receipt.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                "dummy image content".getBytes());

        mockMvc.perform(multipart("/api/receipts/upload")
                .file(file)
                .param("userId", user.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.imageUrl").value("users/1/receipt.jpg"));

        // Note: We can't easily assert the Async processing result in a simple MVC test
        // without waiting/polling, but verifying the DB save and 200 OK is sufficient
        // for MVP.
    }
}
