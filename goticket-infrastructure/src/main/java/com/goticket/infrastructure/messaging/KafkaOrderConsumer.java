package com.goticket.infrastructure.messaging;

import com.goticket.domain.dto.OrderMessage;
import com.goticket.domain.model.Order;
import com.goticket.domain.repository.OrderRepository;
import com.goticket.domain.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaOrderConsumer {

    private final OrderRepository orderRepository;
    private final TicketRepository ticketRepository;

    @KafkaListener(topics = KafkaOrderProducer.TOPIC_TICKET_ORDER, groupId = "order_group")
    @Transactional
    public void consumeOrderMessage(OrderMessage message) {
        log.info("Received order message from Kafka: {}", message);
        try {
            // Save Order to PostgreSQL
            Order order = Order.builder()
                    .userId(message.userId())
                    .ticketId(message.ticketId())
                    .quantity(message.quantity())
                    .totalPrice(message.totalPrice())
                    .status("SUCCESS")
                    .createdAt(Instant.now())
                    .build();

            orderRepository.save(order);

            // Deduct DB stock asynchronously
            ticketRepository.findById(message.ticketId()).ifPresent(ticket -> {
                int newStock = Math.max(0, ticket.getStock() - message.quantity());
                ticket.setStock(newStock);
                ticketRepository.save(ticket);
            });

            log.info("Order successfully created in DB for userId={}, ticketId={}", message.userId(), message.ticketId());
        } catch (Exception e) {
            log.error("Failed to process order message for userId={}, ticketId={}", message.userId(), message.ticketId(), e);
        }
    }
}
