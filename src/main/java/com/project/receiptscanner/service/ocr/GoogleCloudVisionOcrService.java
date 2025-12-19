package com.project.receiptscanner.service.ocr;

import com.google.cloud.vision.v1.*;
import com.google.protobuf.ByteString;
import com.project.receiptscanner.dto.OcrResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

@Service
public class GoogleCloudVisionOcrService implements OcrService {

    private static final Logger log = LoggerFactory.getLogger(GoogleCloudVisionOcrService.class);

    @Value("${ocr.google-vision.enabled:false}")
    private boolean enabled;

    @Override
    public OcrResult performOcr(String imageUrl) throws OcrException {
        if (!enabled) {
            log.warn("Google Cloud Vision is disabled. Using mock OCR. Set ocr.google-vision.enabled=true to enable real OCR.");
            return getMockOcrResult();
        }

        long startTime = System.currentTimeMillis();

        try {
            log.info("Performing OCR with Google Cloud Vision for image: {}", imageUrl);

            // Download image from URL
            byte[] imageBytes = downloadImage(imageUrl);

            // Create Vision API client
            try (ImageAnnotatorClient vision = ImageAnnotatorClient.create()) {
                // Build the image request
                ByteString imgBytes = ByteString.copyFrom(imageBytes);
                Image image = Image.newBuilder().setContent(imgBytes).build();

                Feature feature = Feature.newBuilder().setType(Feature.Type.TEXT_DETECTION).build();
                AnnotateImageRequest request = AnnotateImageRequest.newBuilder()
                        .addFeatures(feature)
                        .setImage(image)
                        .build();

                // Perform text detection
                BatchAnnotateImagesResponse response = vision.batchAnnotateImages(List.of(request));
                List<AnnotateImageResponse> responses = response.getResponsesList();

                if (responses.isEmpty()) {
                    throw new OcrException("No response from Google Cloud Vision API");
                }

                AnnotateImageResponse imageResponse = responses.get(0);

                if (imageResponse.hasError()) {
                    throw new OcrException(
                            "Google Cloud Vision API error: " + imageResponse.getError().getMessage());
                }

                // Extract text annotations
                List<EntityAnnotation> annotations = imageResponse.getTextAnnotationsList();

                if (annotations.isEmpty()) {
                    log.warn("No text detected in image: {}", imageUrl);
                    return OcrResult.builder()
                            .fullText("")
                            .averageConfidence(0.0)
                            .textBlocks(new ArrayList<>())
                            .processingTimeMs(System.currentTimeMillis() - startTime)
                            .build();
                }

                // First annotation contains the full text
                String fullText = annotations.get(0).getDescription();

                // Calculate average confidence
                double totalConfidence = 0.0;
                int confidenceCount = 0;
                List<OcrResult.TextBlock> textBlocks = new ArrayList<>();

                for (EntityAnnotation annotation : annotations.subList(1, annotations.size())) {
                    double confidence = annotation.getConfidence();
                    totalConfidence += confidence;
                    confidenceCount++;

                    // Extract bounding box if available
                    OcrResult.BoundingBox bbox = null;
                    if (annotation.hasBoundingPoly()) {
                        BoundingPoly poly = annotation.getBoundingPoly();
                        if (!poly.getVerticesList().isEmpty()) {
                            Vertex firstVertex = poly.getVertices(0);
                            bbox = new OcrResult.BoundingBox(
                                    firstVertex.getX(),
                                    firstVertex.getY(),
                                    0, // Width calculation would require more vertices
                                    0 // Height calculation would require more vertices
                            );
                        }
                    }

                    textBlocks.add(new OcrResult.TextBlock(
                            annotation.getDescription(),
                            confidence,
                            bbox));
                }

                double averageConfidence = confidenceCount > 0 ? totalConfidence / confidenceCount : 0.0;

                long processingTime = System.currentTimeMillis() - startTime;
                log.info("OCR completed in {}ms with average confidence: {}", processingTime, averageConfidence);

                return OcrResult.builder()
                        .fullText(fullText)
                        .averageConfidence(averageConfidence)
                        .textBlocks(textBlocks)
                        .processingTimeMs(processingTime)
                        .build();
            }

        } catch (Exception e) {
            log.error("Error performing OCR on image: {}", imageUrl, e);
            throw new OcrException("Failed to perform OCR: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean isHealthy() {
        if (!enabled) {
            return true; // Mock is always healthy
        }

        try {
            // Try to create a client to check connectivity
            try (ImageAnnotatorClient vision = ImageAnnotatorClient.create()) {
                return true;
            }
        } catch (Exception e) {
            log.error("Google Cloud Vision health check failed", e);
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

    /**
     * Mock OCR result for when Google Cloud Vision is disabled
     */
    private OcrResult getMockOcrResult() {
        String mockText = "Walmart Supercenter\nDate 12/05/2024\nMilk 3.00\nEggs 4.00\nBread 2.50\nChicken 8.99\nApples 3.29\nOrange Juice 4.50\nCheese 5.75\nYogurt 4.00\nTax 2.50\nTotal: 44.53";

        List<OcrResult.TextBlock> mockBlocks = new ArrayList<>();
        mockBlocks.add(new OcrResult.TextBlock("Walmart Supercenter", 0.95, null));
        mockBlocks.add(new OcrResult.TextBlock("Date 12/05/2024", 0.92, null));
        mockBlocks.add(new OcrResult.TextBlock("Total: 44.53", 0.98, null));

        return OcrResult.builder()
                .fullText(mockText)
                .averageConfidence(0.95)
                .textBlocks(mockBlocks)
                .processingTimeMs(1000)
                .build();
    }
}
