package com.goticket.infrastructure.config;

import com.goticket.infrastructure.messaging.KafkaOrderProducer;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;

import java.util.HashMap;
import java.util.Map;

/**
 * Kafka producer configuration.
 *
 * <p>Uses {@link JacksonJsonSerializer} which is the Jackson 3-based serializer
 * introduced in Spring Kafka 4.0, replacing the deprecated {@code JsonSerializer}.
 */
@Configuration
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    @Bean
    public NewTopic ticketOrderTopic() {
        return TopicBuilder.name(KafkaOrderProducer.TOPIC_TICKET_ORDER)
                .partitions(3)
                .replicas(1)
                .build();
    }

    /**
     * Producer factory using {@link JacksonJsonSerializer} (Spring Kafka 4, Jackson 3).
     * {@code noTypeInfo()} disables embedding the Java type header in the Kafka record,
     * keeping messages schema-agnostic and forward-compatible.
     */
    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        return new DefaultKafkaProducerFactory<>(
                props,
                new StringSerializer(),
                new JacksonJsonSerializer<>().noTypeInfo()
        );
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }
}
