package com.goticket.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.goticket.domain.dto.OrderMessage;
import com.goticket.domain.dto.TicketDetailCache;
import com.goticket.domain.model.Ticket;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class SerializationConfigTest {

    @Test
    @DisplayName("Verify Instant serialization formats to ISO-8601 string instead of timestamp array")
    void testInstantIso8601Serialization() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        Instant now = Instant.parse("2026-08-02T13:00:00Z");

        Ticket ticket = Ticket.builder()
                .id(1L)
                .title("VIP Concert Ticket")
                .price(new BigDecimal("150.00"))
                .stock(100)
                .createdAt(now)
                .build();

        TicketDetailCache cache = TicketDetailCache.builder()
                .ticket(ticket)
                .version(1L)
                .cacheTime(now)
                .build();

        // 2. Serialize to JSON string
        String json = objectMapper.writeValueAsString(cache);

        // Verify JSON string contains ISO-8601 formatted date "2026-08-02T13:00:00Z"
        assertTrue(json.contains("2026-08-02T13:00:00Z"), "JSON output should contain ISO-8601 Instant string");
        assertFalse(json.contains("[2026"), "JSON output should not contain array representation of date");

        // 3. Deserialize back to Object and verify Instant equality
        TicketDetailCache deserialized = objectMapper.readValue(json, TicketDetailCache.class);
        assertEquals(now, deserialized.getCacheTime(), "Deserialized Instant must match original Instant");
    }

    @Test
    @DisplayName("Verify RedisSerializer.json() handles Instant fields properly")
    void testRedisSerializerWithInstant() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        RedisSerializer<Object> redisSerializer = RedisSerializer.json();

        Instant now = Instant.now();
        OrderMessage orderMessage = new OrderMessage("ORDER-100", 1L, 50L, 2, new BigDecimal("200.00"), now);

        byte[] serializedBytes = redisSerializer.serialize(orderMessage);
        assertNotNull(serializedBytes);
        assertTrue(serializedBytes.length > 0);

        OrderMessage deserialized = (OrderMessage) redisSerializer.deserialize(serializedBytes);
        assertNotNull(deserialized);
        assertEquals(orderMessage.orderId(), deserialized.orderId());
        assertEquals(orderMessage.timestamp(), deserialized.timestamp());
    }
}
