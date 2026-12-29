package com.hirenexus.notification.config;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;
@Configuration
public class KafkaConfig {
    @Bean NewTopic notificationTopic(@Value("${app.kafka.topic}") String topic) {
        return TopicBuilder.name(topic).partitions(1).replicas(1).build();
    }
    @Bean NewTopic deadLetterTopic(@Value("${app.kafka.topic}") String topic) {
        return TopicBuilder.name(topic+".DLT").partitions(1).replicas(1).build();
    }
    @Bean DefaultErrorHandler errorHandler(KafkaTemplate<String,String> template) {
        var recoverer=new DeadLetterPublishingRecoverer(template,(record,ex)->{ if(record.topic().endsWith(".DLT")) throw new IllegalStateException("DLT persistence must be retried"); return new TopicPartition(record.topic()+".DLT",record.partition()); });
        recoverer.setFailIfSendResultIsError(true);
        var handler=new DefaultErrorHandler(recoverer,new FixedBackOff(3000L,2L));
        handler.addNotRetryableExceptions(IllegalArgumentException.class);
        return handler;
    }
}
