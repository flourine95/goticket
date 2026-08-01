# K6 load and performance testing for GoTicket

Run K6 load testing scripts to evaluate performance, throughput, latency, and error rates of the GoTicket application.

## Prerequisites

Install K6 on your local machine or run it inside a Docker container:

### Option A: Local installation

- **macOS**: `brew install k6`
- **Windows**: `winget install k6` or `choco install k6`
- **Linux**: `sudo apt-get install k6`

### Option B: Docker container

Run K6 with Docker:

```bash
docker run --rm -i grafana/k6 run - <benchmark/k6/load-test.js
```

---

## Run the benchmark

Execute the load test against your local application instance:

```bash
k6 run benchmark/k6/load-test.js
```

To override the target URL, set the `TARGET_URL` environment variable:

```bash
k6 run -e TARGET_URL=http://localhost:8080 benchmark/k6/load-test.js
```

---

## Observe metrics in Grafana and Prometheus

Follow these steps to view real-time performance metrics:

1. Open Grafana in your browser at `http://localhost:3000` (Default login: `admin` / `admin`).
2. Navigate to **Dashboards** to view real-time Java Virtual Machine (JVM) heap memory, thread counts, CPU usage, and HTTP request throughput while K6 runs.
