import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  stages: [
    { duration: '15s', target: 50 },   // Ramp-up to 50 VUs
    { duration: '30s', target: 200 },  // High concurrency spike to 200 VUs
    { duration: '15s', target: 0 },    // Ramp-down
  ],
  thresholds: {
    http_req_duration: ['p(95)<100'],  // 95% of requests must complete within 100ms
  },
};

const BASE_URL = __ENV.TARGET_URL || 'http://localhost:8080';

export default function () {
  const ticketId = 100;
  const userId = Math.floor(Math.random() * 100000) + 1;

  // 1. Read Ticket Detail (L1/L2 Cache Test)
  const getRes = http.get(`${BASE_URL}/api/v1/tickets/${ticketId}`);
  check(getRes, {
    'get ticket status is 200': (r) => r.status === 200,
  });

  // 2. High Concurrency Order Flash Sale (Redis Lua + Kafka Test)
  const payload = JSON.stringify({
    userId: userId,
    ticketId: ticketId,
    quantity: 1,
  });

  const params = {
    headers: {
      'Content-Type': 'application/json',
    },
  };

  const orderRes = http.post(`${BASE_URL}/api/v1/orders`, payload, params);
  check(orderRes, {
    'order status is 200 or 400': (r) => r.status === 200 || r.status === 400,
  });

  sleep(0.05); // 50ms pause between iterations per virtual user
}
