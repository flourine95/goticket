package com.goticket.application.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.goticket.domain.dto.TicketDetailCache;
import com.goticket.domain.model.Ticket;
import com.goticket.domain.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketDetailCacheService {

    private static final String REDIS_TICKET_KEY_PREFIX = "PRO_TICKET:";
    private static final String LOCK_TICKET_KEY_PREFIX = "LOCK_TICKET:";

    private final Cache<Long, TicketDetailCache> localCache;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RedissonClient redissonClient;
    private final TicketRepository ticketRepository;

    private final tools.jackson.databind.ObjectMapper objectMapper = tools.jackson.databind.json.JsonMapper.shared();

    public TicketDetailCache getTicketDetail(Long ticketId, Long versionUser) {
        // 1. Check L1 Local Cache (Caffeine)
        TicketDetailCache localData = localCache.getIfPresent(ticketId);
        if (localData != null) {
            if (versionUser == null || versionUser <= localData.getVersion()) {
                log.debug("L1 Cache Hit for ticketId={}", ticketId);
                return localData;
            }
        }

        // 2. Check L2 Redis Cache & Mutex Lock if Missed
        return getTicketDetailFromRedisOrDB(ticketId);
    }

    private TicketDetailCache getTicketDetailFromRedisOrDB(Long ticketId) {
        String redisKey = REDIS_TICKET_KEY_PREFIX + ticketId;

        // Check L2 Redis
        Object rawData = redisTemplate.opsForValue().get(redisKey);
        if (rawData != null) {
            TicketDetailCache redisData = (rawData instanceof TicketDetailCache)
                    ? (TicketDetailCache) rawData
                    : objectMapper.convertValue(rawData, TicketDetailCache.class);
            localCache.put(ticketId, redisData);
            log.debug("L2 Redis Cache Hit for ticketId={}", ticketId);
            return redisData;
        }

        // Cache Miss -> Acquire Redisson Mutex Lock (Double-Checked Locking)
        String lockKey = LOCK_TICKET_KEY_PREFIX + ticketId;
        RLock lock = redissonClient.getLock(lockKey);
        try {
            if (lock.tryLock(1, 5, TimeUnit.SECONDS)) {
                // Double-check L2 Redis
                rawData = redisTemplate.opsForValue().get(redisKey);
                if (rawData != null) {
                    TicketDetailCache redisData = (rawData instanceof TicketDetailCache)
                            ? (TicketDetailCache) rawData
                            : objectMapper.convertValue(rawData, TicketDetailCache.class);
                    localCache.put(ticketId, redisData);
                    return redisData;
                }

                // Query PostgreSQL DB
                Ticket dbTicket = ticketRepository.findById(ticketId).orElse(null);
                if (dbTicket == null) {
                    return null;
                }

                // Populate Cache with timestamp & version
                TicketDetailCache redisData = TicketDetailCache.builder()
                        .ticket(dbTicket)
                        .version(dbTicket.getVersion() != null ? dbTicket.getVersion() : System.currentTimeMillis())
                        .cacheTime(Instant.now())
                        .build();

                redisTemplate.opsForValue().set(redisKey, redisData, 30, TimeUnit.MINUTES);
                localCache.put(ticketId, redisData);
                log.info("Loaded ticket details from DB for ticketId={}", ticketId);
                return redisData;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Lock acquisition interrupted for ticketId={}", ticketId, e);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
        return null;
    }
}
