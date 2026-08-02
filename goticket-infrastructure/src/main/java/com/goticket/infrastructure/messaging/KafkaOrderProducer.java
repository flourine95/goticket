package com.goticket.infrastructure.messaging;

import com.goticket.domain.dto.OrderMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaOrderProducer {

    public static final String TOPIC_TICKET_ORDER = "ticket-order-topic";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void sendOrderMessage(OrderMessage message) {
        log.info("Publishing order message to Kafka topic '{}': {}", TOPIC_TICKET_ORDER, message);
        kafkaTemplate.send(TOPIC_TICKET_ORDER, message.orderId(), message);
    }
}
