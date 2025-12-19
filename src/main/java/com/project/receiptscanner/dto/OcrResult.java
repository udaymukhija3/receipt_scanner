package com.project.receiptscanner.dto;

import java.util.ArrayList;
import java.util.List;

public class OcrResult {
    private String fullText;
    private double averageConfidence;
    private List<TextBlock> textBlocks;
    private long processingTimeMs;

    public OcrResult() {
        this.textBlocks = new ArrayList<>();
    }

    public OcrResult(String fullText, double averageConfidence, List<TextBlock> textBlocks, long processingTimeMs) {
        this.fullText = fullText;
        this.averageConfidence = averageConfidence;
        this.textBlocks = textBlocks != null ? textBlocks : new ArrayList<>();
        this.processingTimeMs = processingTimeMs;
    }

    public String getFullText() {
        return fullText;
    }

    public void setFullText(String fullText) {
        this.fullText = fullText;
    }

    public double getAverageConfidence() {
        return averageConfidence;
    }

    public void setAverageConfidence(double averageConfidence) {
        this.averageConfidence = averageConfidence;
    }

    public List<TextBlock> getTextBlocks() {
        return textBlocks;
    }

    public void setTextBlocks(List<TextBlock> textBlocks) {
        this.textBlocks = textBlocks;
    }

    public long getProcessingTimeMs() {
        return processingTimeMs;
    }

    public void setProcessingTimeMs(long processingTimeMs) {
        this.processingTimeMs = processingTimeMs;
    }

    public static OcrResultBuilder builder() {
        return new OcrResultBuilder();
    }

    public static class OcrResultBuilder {
        private String fullText;
        private double averageConfidence;
        private List<TextBlock> textBlocks;
        private long processingTimeMs;

        public OcrResultBuilder fullText(String fullText) {
            this.fullText = fullText;
            return this;
        }

        public OcrResultBuilder averageConfidence(double averageConfidence) {
            this.averageConfidence = averageConfidence;
            return this;
        }

        public OcrResultBuilder textBlocks(List<TextBlock> textBlocks) {
            this.textBlocks = textBlocks;
            return this;
        }

        public OcrResultBuilder processingTimeMs(long processingTimeMs) {
            this.processingTimeMs = processingTimeMs;
            return this;
        }

        public OcrResult build() {
            return new OcrResult(fullText, averageConfidence, textBlocks, processingTimeMs);
        }
    }

    public static class TextBlock {
        private String text;
        private double confidence;
        private BoundingBox boundingBox;

        public TextBlock() {
        }

        public TextBlock(String text, double confidence, BoundingBox boundingBox) {
            this.text = text;
            this.confidence = confidence;
            this.boundingBox = boundingBox;
        }

        public String getText() {
            return text;
        }

        public void setText(String text) {
            this.text = text;
        }

        public double getConfidence() {
            return confidence;
        }

        public void setConfidence(double confidence) {
            this.confidence = confidence;
        }

        public BoundingBox getBoundingBox() {
            return boundingBox;
        }

        public void setBoundingBox(BoundingBox boundingBox) {
            this.boundingBox = boundingBox;
        }
    }

    public static class BoundingBox {
        private int x;
        private int y;
        private int width;
        private int height;

        public BoundingBox() {
        }

        public BoundingBox(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        public int getX() {
            return x;
        }

        public void setX(int x) {
            this.x = x;
        }

        public int getY() {
            return y;
        }

        public void setY(int y) {
            this.y = y;
        }

        public int getWidth() {
            return width;
        }

        public void setWidth(int width) {
            this.width = width;
        }

        public int getHeight() {
            return height;
        }

        public void setHeight(int height) {
            this.height = height;
        }
    }
}
