package com.goticket.infrastructure.config;

import com.goticket.infrastructure.messaging.KafkaOrderProducer;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Value("${spring.kafka.topic.partitions:3}")
    private int partitions;

    @Value("${spring.kafka.topic.replicas:1}")
    private int replicas;

    @Bean
    public NewTopic ticketOrderTopic() {
        return TopicBuilder.name(KafkaOrderProducer.TOPIC_TICKET_ORDER)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }
}
