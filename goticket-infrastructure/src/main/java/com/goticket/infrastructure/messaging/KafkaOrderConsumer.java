package com.goticket.infrastructure.messaging;

import com.goticket.domain.dto.OrderMessage;
import com.goticket.domain.model.Order;
import com.goticket.domain.repository.OrderRepository;
import com.goticket.domain.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.BackOff;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaOrderConsumer {

    private final OrderRepository orderRepository;
    private final TicketRepository ticketRepository;

    @RetryableTopic(
            attempts = "3",
            backOff = @BackOff(delay = 1000, multiplier = 2.0),
            dltTopicSuffix = ".DLT"
    )
    @KafkaListener(topics = KafkaOrderProducer.TOPIC_TICKET_ORDER, groupId = "order_group")
    @Transactional
    public void consumeOrderMessage(OrderMessage message) {
        log.debug("Consuming order message from Kafka: orderId={}", message.orderId());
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

        log.debug("Order successfully created in DB for orderId={}, userId={}, ticketId={}",
                message.orderId(), message.userId(), message.ticketId());
    }

    @DltHandler
    public void handleDltMessage(OrderMessage message, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
        log.error("Order message exhausted retries and moved to DLT [topic={}]: orderId={}, userId={}, ticketId={}",
                topic, message.orderId(), message.userId(), message.ticketId());
    }
}
