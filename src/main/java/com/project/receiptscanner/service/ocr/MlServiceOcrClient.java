package com.project.receiptscanner.service.ocr;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.receiptscanner.dto.ExtractionResult;
import com.project.receiptscanner.dto.OcrResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Client for ML Service (Python FastAPI)
 * Provides direct integration with custom-trained LayoutLMv3 model
 */
@Service
public class MlServiceOcrClient {

    private static final Logger log = LoggerFactory.getLogger(MlServiceOcrClient.class);

    @Value("${ml.service.url:http://localhost:8001}")
    private String mlServiceUrl;

    @Value("${ml.service.enabled:false}")
    private boolean enabled;

    @Value("${ml.service.timeout:10000}")
    private int timeoutMs;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public MlServiceOcrClient() {
        this.restTemplate = new RestTemplate();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Extract receipt data using ML service
     *
     * @param imageUrl URL to receipt image
     * @return Extraction result with confidence scores
     * @throws OcrException if extraction fails
     */
    public ExtractionResult extract(String imageUrl) throws OcrException {
        if (!enabled) {
            log.warn("ML Service is disabled. Set ml.service.enabled=true to enable.");
            throw new OcrException("ML Service is disabled");
        }

        long startTime = System.currentTimeMillis();

        try {
            log.info("Calling ML Service for image: {}", imageUrl);

            // Download image
            byte[] imageBytes = downloadImage(imageUrl);

            // Prepare multipart request
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new ByteArrayResource(imageBytes) {
                @Override
                public String getFilename() {
                    return "receipt.jpg";
                }
            });

            HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

            // Call ML service
            ResponseEntity<MlServiceResponse> response = restTemplate.postForEntity(
                    mlServiceUrl + "/extract",
                    requestEntity,
                    MlServiceResponse.class
            );

            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new OcrException("ML Service returned error: " + response.getStatusCode());
            }

            MlServiceResponse mlResponse = response.getBody();
            if (mlResponse == null) {
                throw new OcrException("Empty response from ML Service");
            }

            long processingTime = System.currentTimeMillis() - startTime;
            log.info("ML Service extraction completed in {}ms with model {}",
                    processingTime, mlResponse.modelVersion);

            // Convert to ExtractionResult
            return convertToExtractionResult(mlResponse, processingTime);

        } catch (Exception e) {
            log.error("ML Service extraction failed: {}", e.getMessage(), e);
            throw new OcrException("ML Service extraction failed: " + e.getMessage(), e);
        }
    }

    /**
     * Health check for ML service
     */
    public boolean isHealthy() {
        if (!enabled) {
            return false;
        }

        try {
            ResponseEntity<String> response = restTemplate.getForEntity(
                    mlServiceUrl + "/health",
                    String.class
            );
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.error("ML Service health check failed", e);
            return false;
        }
    }

    private byte[] downloadImage(String imageUrl) throws OcrException {
        try {
            URL url = new URL(imageUrl);
            try (InputStream inputStream = url.openStream()) {
                return inputStream.readAllBytes();
            }
        } catch (Exception e) {
            throw new OcrException("Failed to download image from URL: " + imageUrl, e);
        }
    }

    private ExtractionResult convertToExtractionResult(MlServiceResponse mlResponse, long processingTime) {
        ExtractionResult.ExtractionResultBuilder builder = ExtractionResult.builder();

        // Merchant
        builder.merchantName(mlResponse.merchantName);
        builder.merchantConfidence(mlResponse.merchantConfidence);

        // Total
        builder.totalAmount(mlResponse.totalAmount != null
                ? BigDecimal.valueOf(mlResponse.totalAmount)
                : null);
        builder.totalConfidence(mlResponse.totalConfidence);

        // Date
        if (mlResponse.purchaseDate != null) {
            try {
                LocalDate date = LocalDate.parse(mlResponse.purchaseDate, DateTimeFormatter.ISO_LOCAL_DATE);
                builder.date(date);
            } catch (Exception e) {
                log.warn("Failed to parse date: {}", mlResponse.purchaseDate);
            }
        }
        builder.dateConfidence(mlResponse.dateConfidence);

        // Tax
        builder.taxAmount(mlResponse.taxAmount != null
                ? BigDecimal.valueOf(mlResponse.taxAmount)
                : null);
        builder.taxConfidence(mlResponse.taxConfidence);

        // Line items
        List<ExtractionResult.LineItem> lineItems = new ArrayList<>();
        if (mlResponse.lineItems != null) {
            for (MlServiceLineItem mlItem : mlResponse.lineItems) {
                lineItems.add(new ExtractionResult.LineItem(
                        mlItem.description,
                        mlItem.unitPrice != null ? BigDecimal.valueOf(mlItem.unitPrice) : null,
                        mlItem.quantity,
                        BigDecimal.valueOf(mlItem.totalPrice),
                        mlItem.confidence
                ));
            }
        }
        builder.lineItems(lineItems);
        builder.lineItemsConfidence(
                lineItems.isEmpty() ? 0.0
                        : lineItems.stream().mapToDouble(ExtractionResult.LineItem::getConfidence).average()
                                .orElse(0.0)
        );

        // Validation issues (empty for now, validated by Java service)
        builder.validationIssues(new ArrayList<>());
        builder.requiresManualReview(false);

        builder.processingTimeMs(processingTime);

        return builder.build();
    }

    // Response model matching FastAPI response
    static class MlServiceResponse {
        @JsonProperty("merchant_name")
        public String merchantName;

        @JsonProperty("merchant_confidence")
        public double merchantConfidence;

        @JsonProperty("total_amount")
        public Double totalAmount;

        @JsonProperty("total_confidence")
        public double totalConfidence;

        @JsonProperty("purchase_date")
        public String purchaseDate;

        @JsonProperty("date_confidence")
        public double dateConfidence;

        @JsonProperty("tax_amount")
        public Double taxAmount;

        @JsonProperty("tax_confidence")
        public double taxConfidence;

        @JsonProperty("line_items")
        public List<MlServiceLineItem> lineItems;

        @JsonProperty("processing_time_ms")
        public int processingTimeMs;

        @JsonProperty("model_version")
        public String modelVersion;
    }

    static class MlServiceLineItem {
        public String description;
        public int quantity;

        @JsonProperty("unit_price")
        public Double unitPrice;

        @JsonProperty("total_price")
        public double totalPrice;

        public double confidence;
    }
}
