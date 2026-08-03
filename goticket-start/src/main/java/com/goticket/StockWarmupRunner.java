package com.goticket;

import com.goticket.application.service.OrderService;
import com.goticket.infrastructure.persistence.repository.TicketJpaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Syncs DB ticket stock → Redis on startup.
 *
 * OrderService uses a Redis Lua script for atomic stock deduction via key
 * "{ticket:<id>}:stock". This runner ensures Redis is pre-loaded from DB
 * so orders work immediately without manual warmup API calls.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockWarmupRunner implements ApplicationRunner {

    private final TicketJpaRepository ticketJpaRepository;
    private final OrderService orderService;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Starting Redis stock warmup from DB...");

        long count = ticketJpaRepository.findAll().stream()
                .filter(t -> t.getStock() > 0)
                .peek(t -> orderService.warmUpStock(t.getId(), t.getStock()))
                .count();

        log.info("Redis stock warmup complete — {} tickets loaded into Redis.", count);
    }
}
