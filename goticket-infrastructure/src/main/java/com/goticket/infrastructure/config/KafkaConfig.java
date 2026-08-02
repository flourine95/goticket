package com.goticket.infrastructure.config;

import com.goticket.infrastructure.messaging.KafkaOrderProducer;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic ticketOrderTopic() {
        return TopicBuilder.name(KafkaOrderProducer.TOPIC_TICKET_ORDER)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
