# Receipt Scanner & Spending Analytics Platform

[![Java CI with Maven](https://github.com/yourname/receipt-scanner/actions/workflows/maven.yml/badge.svg)](https://github.com/yourname/receipt-scanner/actions/workflows/maven.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.0-green)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-blue)

A production-grade, event-driven backend for analyzing personal finances via receipt OCR. Built to demonstrate **Scalable Architecture**, **Observability**, and **Cloud-Native patterns**.

---

## 🏗 High-Level Architecture

The system is designed as a **Modular Monolith** optimized for throughput and reliability.

```mermaid
graph TD
    Client[Mobile/Web Client] -->|Upload Image| API[API Gateway / Controller]
    API -->|Save Raw File| S3[MinIO / S3 Object Storage]
    API -->|Ack 202 Accepted| Client
    
    subgraph Async Processing Layer
        API -->|Trigger Event| Worker[Receipt Processor @Async]
        Worker -->|1. Extract Text| OCR[Google Vision API Interface]
        Worker -->|2. Parse & Normalize| Parser[Regex Engine]
        Worker -->|3. Persist Data| DB[(PostgreSQL)]
        Worker -->|4. Check Budgets| Alert[Alert Service]
    end
    
    Alert -->|Threshold Exceeded| Notification[Notification Engine]
```

## ✨ Key Features (The "Why")

### 1. Async Ingestion Pipeline (Scalability)
Instead of processing OCR synchronously (which blocks threads for 2-5 seconds), the system uses an **Event-Driven** approach.
- **Upload**: Returns `202 Accepted` immediately.
- **Worker**: Processes the heavy lifting via Spring's `@Async` executor.
- **Benefit**: Handles high-concurrency spikes without thread starvation.

### 2. Infrastructure as Code & Reliability
- **Testcontainers**: Integration tests run against *real* PostgreSQL containers, ensuring `PROD` parity. avoiding "it works on my machine" issues.
- **Flyway Migrations**: Database schema changes are version-controlled and reproducible.
- **Portable Storage**: The `FileStorageService` implements the **Ports & Adapters** pattern, allowing seamless switching between AWS S3 (Prod) and MinIO (Local).

### 3. Observability & Metrics (Production Readiness)
- **Spring Boot Actuator**: Exposes health checks (`/actuator/health`) and metrics (`/actuator/metrics`) for Prometheus scrapping.
- **Structured Logging**: Logs include transactional context for easy tracing in Kibana/Splunk.

## 🚀 Getting Started

### Prerequisites
- Docker & Docker Compose
- Java 21+

### 1. Start Infrastructure
```bash
docker-compose up -d
```
Spins up:
- **PostgreSQL**: Port `5432`
- **MinIO** (S3): Port `9000`

### 2. Run the Application
```bash
mvn spring-boot:run
```

### 3. Verify
Access the Health Endpoint to verify the system status:
```bash
curl http://localhost:8080/actuator/health
```

## 🧪 Testing
Run the full Integration Test suite (requires Docker):
```bash
mvn verify
```

## 🔮 Roadmap
- [x] Core Ingestion & Parsing
- [x] Analytics (Spending by Category)
- [x] Budget Alerts
- [ ] Connect Google Cloud Vision (currently mocked for cost-savings)
- [ ] Deploy to Kubernetes (K8s)
- [ ] Add Redis for Caching Aggregations

---
*Built by [Your Name] to track 2025 Spending Patterns.*
