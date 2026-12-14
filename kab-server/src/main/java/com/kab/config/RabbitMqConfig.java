package com.kab.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kab.infra.mq.MessagingConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 配置：事件交换机、死信结构、JSON 消息转换器与消费者容器工厂。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.1（事件驱动异步）、§1.2 决策 D（消费者独立线程池）。
 */
@Configuration
public class RabbitMqConfig {

    @Bean
    public TopicExchange kabEventExchange() {
        return new TopicExchange(MessagingConstants.EVENT_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange kabDeadLetterExchange() {
        return new DirectExchange(MessagingConstants.DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue kabDeadLetterQueue() {
        return new Queue(MessagingConstants.DEAD_LETTER_QUEUE, true);
    }

    @Bean
    public Binding kabDeadLetterBinding(Queue kabDeadLetterQueue, DirectExchange kabDeadLetterExchange) {
        return BindingBuilder.bind(kabDeadLetterQueue).to(kabDeadLetterExchange)
                .with(MessagingConstants.DEAD_LETTER_ROUTING_KEY);
    }

    /* ==================== 导入管道队列 (M3) ==================== */

    @Bean
    public Queue importManifestCheckQueue() {
        return new Queue("kab.import.pipeline.manifest_check", true);
    }

    @Bean
    public Queue importCalibrationQueue() {
        return new Queue("kab.import.pipeline.calibration", true);
    }

    @Bean
    public Queue importAlignmentQueue() {
        return new Queue("kab.import.pipeline.alignment", true);
    }

    @Bean
    public Queue importPointCloudQueue() {
        return new Queue("kab.import.pipeline.pointcloud", true);
    }

    @Bean
    public Queue importMetadataQueue() {
        return new Queue("kab.import.pipeline.metadata", true);
    }

    @Bean
    public Queue importSplitQueue() {
        return new Queue("kab.import.pipeline.split", true);
    }

    @Bean
    public Binding importManifestCheckBinding(Queue importManifestCheckQueue, TopicExchange kabEventExchange) {
        return BindingBuilder.bind(importManifestCheckQueue).to(kabEventExchange)
                .with("import.pipeline.stage.manifest_check");
    }

    @Bean
    public Binding importCalibrationBinding(Queue importCalibrationQueue, TopicExchange kabEventExchange) {
        return BindingBuilder.bind(importCalibrationQueue).to(kabEventExchange)
                .with("import.pipeline.stage.calibration");
    }

    @Bean
    public Binding importAlignmentBinding(Queue importAlignmentQueue, TopicExchange kabEventExchange) {
        return BindingBuilder.bind(importAlignmentQueue).to(kabEventExchange)
                .with("import.pipeline.stage.alignment");
    }

    @Bean
    public Binding importPointCloudBinding(Queue importPointCloudQueue, TopicExchange kabEventExchange) {
        return BindingBuilder.bind(importPointCloudQueue).to(kabEventExchange)
                .with("import.pipeline.stage.pointcloud_convert");
    }

    @Bean
    public Binding importMetadataBinding(Queue importMetadataQueue, TopicExchange kabEventExchange) {
        return BindingBuilder.bind(importMetadataQueue).to(kabEventExchange)
                .with("import.pipeline.stage.metadata_write");
    }

    @Bean
    public Binding importSplitBinding(Queue importSplitQueue, TopicExchange kabEventExchange) {
        return BindingBuilder.bind(importSplitQueue).to(kabEventExchange)
                .with("import.pipeline.stage.split_assign");
    }

    @Bean
    public MessageConverter rabbitMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter rabbitMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(rabbitMessageConverter);
        template.setExchange(MessagingConstants.EVENT_EXCHANGE);
        return template;
    }

    /**
     * 消费者容器工厂：使用独立线程池（决策 D），失败消息进入死信队列而不无限重投。
     */
    @Bean
    public SimpleRabbitListenerContainerFactory kabRabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter rabbitMessageConverter,
            AsyncConsumerProperties consumerProperties) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(rabbitMessageConverter);
        factory.setConcurrentConsumers(consumerProperties.getCorePoolSize());
        factory.setMaxConcurrentConsumers(consumerProperties.getMaxPoolSize());
        factory.setPrefetchCount(1);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
