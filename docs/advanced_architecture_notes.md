# Ghi Chú Kiến Trúc & Tính Năng Nâng Cao (`goticket`)

Tài liệu ghi chú tổng hợp các mô hình kiến trúc chịu tải cao (High Concurrency), các cơ chế bảo vệ nhất quán dữ liệu (Dual-Write Consistency, Outbox Pattern, Idempotency Gate) và lộ trình nâng cấp hệ thống `goticket` trong tương lai.

---

## 📌 1. So Sánh Hiện Trạng Dự Án & Các Tính Năng Nâng Cao

| Thành phần / Tính năng | Trạng thái hiện tại trong `goticket` | Đề xuất Nâng cấp Nâng cao (Advanced Note) |
| :--- | :--- | :--- |
| **Mô hình Kiến trúc** | Clean DDD 5-Module (Gradle, Java 21) | Giữ nguyên mô hình DDD hiện tại |
| **L1 Local Cache** | Caffeine `3.2.4` (TTL 10s) | Giữ nguyên |
| **L2 Distributed Cache** | Redis `7.x` + Redisson Mutex Lock | Giữ nguyên |
| **Atomic Stock Deduct** | Redis Lua Script `{ticket:ID}:stock` | Bổ sung `stock_restore.lua` để hoàn kho khi Hủy đơn / Rollback |
| **Async Order Queue** | Spring Kafka Producer & Consumer | Bổ sung **Idempotency Gate** ở Consumer bằng DB/Redis Key |
| **Lưu trữ Outbox Event** | Đã có bảng `outbox_events` ([V1__init_schema.sql](file:///c:/Users/flo/Documents/antigravity/peaceful-pascal/goticket-infrastructure/src/main/resources/db/migration/V1__init_schema.sql)) | Thêm **`OutboxPublisherJob`** quét định kỳ đẩy sang Kafka |
| **Hủy Đơn Hàng (Cancel Order)** | Chưa triển khai API | Thêm API `PUT /api/v1/orders/{id}/cancel` có **Redisson Lock** bảo vệ |
| **REST API Response** | `ApiResponse<T>` + `PaginationMeta` + `Instant` UTC | Giữ nguyên chuẩn hoá |

---

## 🛠️ 2. Chi Tiết Các Tính Năng Nâng Cao Cần Note

### 🌟 Tính năng 1: Transactional Outbox Pattern & `OutboxPublisherJob`

> [!IMPORTANT]
> **Bài toán giải quyết:** Khi ứng dụng vừa chèn dữ liệu vào DB vừa gửi Kafka Message, nếu Kafka sập hoặc ứng dụng bị ngắt nguồn ngay sau khi chèn DB, message sẽ bị mất vĩnh viễn (Dual-Write Problem).

#### Sơ đồ hoạt động:
```mermaid
sequenceDiagram
    participant App as App Service
    participant DB as PostgreSQL DB
    participant Job as OutboxPublisherJob
    participant Kafka as Apache Kafka Broker

    App->>DB: 1. Ghi đơn hàng + OutboxEvent (STATUS=PENDING) trong 1 Transaction
    DB-->>App: Commit thành công 100%
    loop Mỗi 1s (Cron Job)
        Job->>DB: 2. SELECT * FROM outbox_events WHERE status='PENDING' LIMIT 500
        Job->>Kafka: 3. Gửi Message & Chờ ACK từ Broker
        Kafka-->>Job: 4. Broker ACK thành công
        Job->>DB: 5. UPDATE outbox_events SET status='PUBLISHED'
    end
```

#### Code tham khảo cho `OutboxPublisherJob.java`:
```java
package com.goticket.infrastructure.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.goticket.domain.dto.OrderMessage;
import com.goticket.infrastructure.messaging.KafkaOrderProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisherJob {

    private final KafkaOrderProducer kafkaOrderProducer;
    // Inject OutboxEventRepository khi triển khai

    @Scheduled(fixedDelay = 1000)
    public void publishPendingOutboxEvents() {
        // 1. Query top 500 events có status = PENDING
        // 2. Với mỗi event:
        //    - Deserialize payload sang OrderMessage
        //    - Gửi vào Kafka và nhận ACK
        //    - Update status = 'PUBLISHED', processed_at = Instant.now()
        // 3. Nếu gửi lỗi: log error, để cycle sau retry tự động
    }
}
```

---

### 🔄 Tính năng 2: Lua Script Hoàn Tồn Kho Redis (`stock_restore.lua`)

> [!TIP]
> Khi người dùng hủy đơn hàng hoặc khi quá trình xử lý đơn ở DB thất bại, cần hoàn lại số lượng tồn kho nguyên tử trên Redis RAM.

#### File Lua Script: `goticket-infrastructure/src/main/resources/lua/stock_restore.lua`
```lua
local stockKey = KEYS[1]
local restoreQuantity = tonumber(ARGV[1])

local currentStock = tonumber(redis.call('get', stockKey))
if currentStock then
    redis.call('set', stockKey, currentStock + restoreQuantity)
    return 1
end

return 0
```

---

### 🛡️ Tính năng 3: Idempotent Consumer Gate (Chống Trùng Message Kafka)

> [!WARNING]
> Do Kafka tuân theo cơ chế **At-Least-Once Delivery** (Có thể phát trùng message khi rebalance hoặc timeout), Consumer **bắt buộc phải có Idempotency Gate**.

#### Giải pháp triển khai:
Trong `KafkaOrderConsumer.java`, trước khi chèn đơn hàng vào DB:

```java
// Giả sử dùng token/orderId làm khóa duy nhất
boolean isFirstProcessing = idempotencyRepository.tryInsert(message.orderId(), Instant.now().plusSeconds(86400));
if (!isFirstProcessing) {
    log.info("Duplicate Kafka message detected for orderId={}, skip processing.", message.orderId());
    return; // Thoát ngay, không trừ kho DB lần 2
}
```

---

### 🔒 Tính năng 4: API Hủy Đơn Hàng Khóa Phân Tấn (`cancelOrder`)

> [!CAUTION]
> Phòng trường hợp User mở 2 tab trình duyệt hoặc gửi cào API nhấp nút "Hủy đơn" 2 lần liên tiếp cùng lúc (Race Condition) làm hệ thống cộng trả tồn kho 2 lần.

#### Sơ đồ xử lý an toàn:
```
[Client Request: Cancel Order] 
         │
         ▼
[Redisson Distributed Lock: LOCK:CANCEL_ORDER:{orderId}]
         │
         ├─► [Không lấy được lock] ──► Trả về BAD_REQUEST "Request is being processed"
         │
         └─► [Lấy được lock thành công]
                  │
                  ├─► 1. Check DB: Đơn hàng đã Cancel chưa? (Nếu rồi -> Return Success)
                  ├─► 2. Update status đơn hàng trong DB = CANCELLED (2)
                  ├─► 3. Hoàn tồn kho DB (+ quantity)
                  └─► 4. Hoàn tồn kho Redis (Chạy `stock_restore.lua`)
```

---

## 🎯 3. Lộ Trình Triển Khai (Khi Cần Thực Hiện)

Khi bạn muốn kích hoạt và triển khai các tính năng này:

1. **Bước 1:** Viết file `stock_restore.lua` và thêm phương thức `increaseStockCache(ticketId, quantity)` vào `TicketOrderAppService`.
2. **Bước 2:** Viết `OutboxPublisherJob` kết nối với bảng `outbox_events` hiện có.
3. **Bước 3:** Bổ sung `IdempotencyKey` vào `KafkaOrderConsumer`.
4. **Bước 4:** Thêm API `PUT /api/v1/orders/{orderId}/cancel` trong `OrderController`.
