package com.project.receiptscanner;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class ReceiptScannerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReceiptScannerApplication.class, args);
    }

}
