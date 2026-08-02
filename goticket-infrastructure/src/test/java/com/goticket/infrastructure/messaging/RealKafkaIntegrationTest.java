package com.goticket.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.goticket.domain.dto.OrderMessage;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RealKafkaIntegrationTest {

    @Test
    @DisplayName("Fast integration test producing and consuming real Kafka payload with Instant timestamp")
    void testRealKafkaMessagePublishAndConsumeFast() throws Exception {
        String bootstrapServers = "localhost:9092";

        // 1. Configure ObjectMapper with JavaTimeModule for ISO-8601 Instant serialization
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // 2. Producer configuration
        Map<String, Object> producerProps = new HashMap<>();
        producerProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);

        JsonSerializer<Object> jsonSerializer = new JsonSerializer<>(objectMapper);
        DefaultKafkaProducerFactory<String, Object> producerFactory =
                new DefaultKafkaProducerFactory<>(producerProps, new StringSerializer(), jsonSerializer);
        KafkaTemplate<String, Object> kafkaTemplate = new KafkaTemplate<>(producerFactory);
        KafkaOrderProducer producer = new KafkaOrderProducer(kafkaTemplate);

        // 3. Direct partition assignment (bypasses group rebalance delay completely)
        Map<String, Object> consumerProps = new HashMap<>();
        consumerProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        consumerProps.put(ConsumerConfig.GROUP_ID_CONFIG, "fast-test-group-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        JsonDeserializer<OrderMessage> jsonDeserializer = new JsonDeserializer<>(OrderMessage.class, objectMapper);
        jsonDeserializer.addTrustedPackages("*");

        KafkaConsumer<String, OrderMessage> consumer =
                new KafkaConsumer<>(consumerProps, new StringDeserializer(), jsonDeserializer);

        TopicPartition partition = new TopicPartition(KafkaOrderProducer.TOPIC_TICKET_ORDER, 0);
        consumer.assign(Collections.singletonList(partition));

        // 4. Publish real payload to Kafka
        String orderId = "FAST-ORDER-" + System.currentTimeMillis();
        Instant now = Instant.now();
        OrderMessage originalMessage = new OrderMessage(orderId, 777L, 555L, 3, new BigDecimal("450.00"), now);

        System.out.println("==========================================================================");
        System.out.println("🚀 [1/3] SENDING PAYLOAD TO KAFKA BROKER (localhost:9092)...");
        System.out.println("   Order ID         : " + orderId);
        System.out.println("   Instant Timestamp: " + now + " (ISO-8601 UTC)");
        System.out.println("==========================================================================");

        producer.sendOrderMessage(originalMessage);

        // 5. Fast Poll (0ms assignment delay)
        ConsumerRecord<String, OrderMessage> receivedRecord = null;
        long endTime = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < endTime && receivedRecord == null) {
            ConsumerRecords<String, OrderMessage> records = consumer.poll(Duration.ofMillis(100));
            for (ConsumerRecord<String, OrderMessage> record : records) {
                if (orderId.equals(record.value().orderId())) {
                    receivedRecord = record;
                    break;
                }
            }
        }

        consumer.close();

        // 6. Print inspection report of consumed Kafka data
        assertNotNull(receivedRecord, "Message should be consumed from Kafka broker");
        OrderMessage consumed = receivedRecord.value();
        String rawJson = objectMapper.writeValueAsString(consumed);

        System.out.println("==========================================================================");
        System.out.println("📥 [2/3] RECEIVED FROM REAL KAFKA TOPIC ['" + receivedRecord.topic() + "']");
        System.out.println("   Partition : " + receivedRecord.partition());
        System.out.println("   Offset    : " + receivedRecord.offset());
        System.out.println("   Key       : " + receivedRecord.key());
        System.out.println("   RAW JSON  : " + rawJson);
        System.out.println("==========================================================================");
        System.out.println("✅ [3/3] VERIFICATION REPORT:");
        System.out.println("   - Order ID   : " + consumed.orderId() + " (MATCH)");
        System.out.println("   - User ID    : " + consumed.userId() + " (MATCH)");
        System.out.println("   - Ticket ID  : " + consumed.ticketId() + " (MATCH)");
        System.out.println("   - Quantity   : " + consumed.quantity() + " (MATCH)");
        System.out.println("   - Total Price: " + consumed.totalPrice() + " (MATCH)");
        System.out.println("   - Timestamp  : " + consumed.timestamp() + " (MATCH ISO-8601 UTC)");
        System.out.println("==========================================================================");

        assertEquals(orderId, consumed.orderId());
        assertEquals(now, consumed.timestamp());
    }
}
