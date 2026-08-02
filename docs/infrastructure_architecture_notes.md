# Infrastructure Layer Architecture: High-Concurrency Ticket Platform

A technical deep-dive into the Infrastructure Layer (`xxxx-infrastructure`), covering Dynamic Table Sharding, Idempotency Gates, Multi-Mode Kafka Messaging, VNPAY Cryptographic Security, and Distributed Lock Safety.

---

## 📐 1. System Architecture & Component Interaction

```mermaid
graph TD
    App[Application Layer Service] -->|1. Try Lock| Lock[Redisson Distributed Lock]
    App -->|2. Check Idempotency| Idem[Idempotency Gate - MySQL INSERT IGNORE]
    App -->|3. Dynamic Write| ShardDB[(PostgreSQL/MySQL Dynamic Monthly Shards)]
    App -->|4. Record Event| Outbox[Outbox Event Store]
    
    OutboxPublisher[Outbox Publisher Job] -->|5. Read Pending Events| Outbox
    OutboxPublisher -->|6. Blocking Send & Await ACK| Kafka[Apache Kafka Broker]
    
    App -->|7. Generate Signed URL| Gateway[VNPAY Gateway Service]
```

---

## ⚡ 2. Core Infrastructure Patterns

### Pattern 1: Dynamic Monthly Table Sharding with JIT RAM Cache
> [!NOTE]
> Monolithic tables with over 100M rows degrade index tree depth ($O(\log N)$) and slow down write throughput. Partitioning by month (`ticket_order_YYYYMM`) isolates data per timeframe.

#### Implementation Architecture:
- **Naming Convention:** `ticket_order_202608`, `ticket_order_202609`.
- **Just-In-Time (JIT) Auto-Creation:** `ensureTableExists(yearMonth)` automatically runs DDL `CREATE TABLE IF NOT EXISTS` when a new month begins.
- **CCU Optimization via Double-Checked RAM Locking:** Uses a `ConcurrentHashMap` (`tableCreatedCache`) in JVM RAM. Under 10,000 requests/sec, table existence checks hit RAM in $< 0.1\text{ ms}$, eliminating DB metadata query overhead.

```java
// Fast-path RAM check eliminating DB round-trips
if (tableCreatedCache.containsKey(tableName)) {
    return;
}
synchronized (tableCreatedCache) {
    if (tableCreatedCache.containsKey(tableName)) return;
    entityManager.createNativeQuery(sql).executeUpdate();
    tableCreatedCache.put(tableName, true);
}
```

---

### Pattern 2: Multi-Mode Kafka Producer
> [!IMPORTANT]
> Messaging needs differ between real-time events and transactional outbox jobs. The producer provides both asynchronous callbacks and synchronous blocking ACKs.

| Mode | Method | Behavior | Primary Use Case |
| :--- | :--- | :--- | :--- |
| **Async Non-Blocking** | `sendOrderMessage()` | Returns `CompletableFuture`, non-blocking callback | Real-time notifications & fire-and-forget metrics |
| **Blocking ACK** | `sendAndAwaitAck()` | `.get(5, TimeUnit.SECONDS)` blocks thread until Broker ACK | Outbox Row-by-Row publisher (Guarantees zero message loss) |
| **Batch Async** | `sendAsync()` | Collects futures for bulk `markPublishedBatch` | High-throughput batch outbox publisher |

---

### Pattern 3: Database Level Idempotency Gate
> [!WARNING]
> Kafka guarantees **At-Least-Once Delivery**. Network retries or rebalances can deliver duplicate messages. The Consumer enforces single-execution invariants.

#### Atomic Gate Mechanism:
- Uses `INSERT IGNORE INTO idempotency_key (token, created_at, expires_at) VALUES (...)`.
- If `affected == 1`: Message is new $\rightarrow$ Proceed to process.
- If `affected == 0`: Message was already processed $\rightarrow$ Early return / Skip.

$$\text{Execution Status} = \begin{cases} \text{Process Order}, & \text{if } \text{affected\_rows} = 1 \\ \text{Skip Execution}, & \text{if } \text{affected\_rows} = 0 \end{cases}$$

---

### Pattern 4: Thread-Guarded Distributed Lock
> [!CAUTION]
> Releasing a Redisson Lock held by another thread or releasing an expired lock throws `IllegalMonitorStateException`.

#### Guard Implementation:
```java
@Override
public void unlock() {
    if (isLocked() && isHeldByCurrentThread()) {
        rLock.unlock();
    }
}
```

---

### Pattern 5: VNPAY Cryptographic Signature Generation
- **Parameter Normalization:** Uses `TreeMap<String, String>` to guarantee lexicographical A-Z key sorting.
- **HMAC-SHA512 Hash:** Computes signature over canonical query string using SHA-512 with a shared secret key.
- **Security Impact:** Prevents client-side parameter tampering (e.g., modifying `vnp_Amount` or `vnp_TxnRef`).

---

## 📊 3. Trade-off Analysis & Production Recommendations

| Architectural Concern | Current Approach | Production Recommendation |
| :--- | :--- | :--- |
| **Table Sharding Cache** | `ConcurrentHashMap` in single JVM | Multi-instance setups should retain RAM cache (table DDL `IF NOT EXISTS` is idempotent across nodes) |
| **Redis Connection** | Single Server / Sentinel | Use Redis Cluster with Key Hash Tags `{ticket:100}:stock` for cross-slot Lua scripts |
| **Date Serialization** | `JavaTimeModule` with ISO-8601 | Configured properly in `RedisConfig` for human-readable Redis JSON |

---

## 🚀 4. Summary & Verification Matrix

- **Dual-Write Safety:** Guaranteed by Transactional Outbox + Blocking Kafka ACK.
- **Concurrency Protection:** Redisson Locks + DB Optimistic Versioning.
- **Idempotency:** Native MySQL `INSERT IGNORE` gate.
- **Throughput:** $O(1)$ Cursor-Based Pagination + Monthly Table Sharding.
