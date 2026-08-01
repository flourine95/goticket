# GoTicket application guide

Build, run, and benchmark the GoTicket ticketing platform with Gradle, Docker, and K6.

## Architecture

GoTicket follows a clean domain-driven architecture split into modular Gradle subprojects:

- **`goticket-domain`**: Core domain entities, business logic, and repository interfaces
- **`goticket-application`**: Application use cases and business service orchestration
- **`goticket-infrastructure`**: Database persistence, messaging, and external service adapters
- **`goticket-controller`**: REST controllers and HTTP request handlers
- **`goticket-start`**: Spring Boot application entry point and configuration

---

## Prerequisites

Ensure you have the following installed on your system:

- **Java Development Kit (JDK)**: Version 17 or higher
- **Docker & Docker Compose**: For running PostgreSQL, Prometheus, and Grafana containers

---

## Run the application locally

Follow these steps to run GoTicket on your local environment:

1. Start required infrastructure services:

   ```bash
   docker-compose up -d
   ```

2. Build and run the Spring Boot application using Gradle:

   ```bash
   ./gradlew :goticket-start:bootRun
   ```

---

## Run performance benchmarks

Execute K6 load tests to measure request throughput and latency:

```bash
k6 run benchmark/k6/load-test.js
```

Refer to the [K6 README](benchmark/k6/README.md) for detailed load testing setup and Grafana dashboard instructions.
