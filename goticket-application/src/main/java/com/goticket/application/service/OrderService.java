package com.goticket.application.service;

import com.goticket.domain.dto.OrderMessage;
import com.goticket.domain.exception.OutOfStockException;
import com.goticket.domain.model.Ticket;
import com.goticket.domain.repository.TicketRepository;
import com.goticket.infrastructure.messaging.KafkaOrderProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final StringRedisTemplate stringRedisTemplate;
    private final KafkaOrderProducer kafkaOrderProducer;
    private final TicketRepository ticketRepository;

    private DefaultRedisScript<Long> stockDeductScript;

    @PostConstruct
    public void init() {
        stockDeductScript = new DefaultRedisScript<>();
        stockDeductScript.setResultType(Long.class);
        stockDeductScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/stock_deduct.lua")));
    }

    public void warmUpStock(Long ticketId, int initialStock) {
        // Redis Cluster Key Tag format to avoid CROSSSLOT errors
        String redisStockKey = "{ticket:" + ticketId + "}:stock";
        stringRedisTemplate.opsForValue().set(redisStockKey, String.valueOf(initialStock));
        log.info("Warmed up stock for key '{}' with initial stock {}", redisStockKey, initialStock);

        // Synchronize or create DB ticket record
        Ticket ticket = ticketRepository.findById(ticketId).orElseGet(() -> Ticket.builder()
                .id(ticketId)
                .title("Ticket #" + ticketId)
                .price(BigDecimal.valueOf(100.00))
                .stock(initialStock)
                .status("AVAILABLE")
                .build());

        ticket.setStock(initialStock);
        ticketRepository.save(ticket);
    }

    public String orderTicket(Long userId, Long ticketId, int quantity) {
        String redisStockKey = "{ticket:" + ticketId + "}:stock";

        // 1. Run Redis Lua Script for atomic stock deduction
        Long result = stringRedisTemplate.execute(
                stockDeductScript,
                Collections.singletonList(redisStockKey),
                String.valueOf(quantity)
        );

        if (result == null || result < 0) {
            log.warn("Stock deduction failed for ticketId={}, userId={}. Remaining stock is insufficient.", ticketId, userId);
            throw new OutOfStockException("Ticket is out of stock or insufficient quantity");
        }

        log.info("Atomic stock deduction succeeded on Redis for ticketId={}, userId={}, remaining={}", ticketId, userId, result);

        // 2. Publish async OrderMessage to Kafka
        String orderId = UUID.randomUUID().toString();
        Ticket ticket = ticketRepository.findById(ticketId).orElse(null);
        BigDecimal price = (ticket != null) ? ticket.getPrice() : BigDecimal.valueOf(100.00);
        BigDecimal totalPrice = price.multiply(BigDecimal.valueOf(quantity));

        OrderMessage orderMessage = new OrderMessage(orderId, userId, ticketId, quantity, totalPrice, Instant.now());

        kafkaOrderProducer.sendOrderMessage(orderMessage);

        return orderId;
    }
}
