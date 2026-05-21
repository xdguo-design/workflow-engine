package com.workflow.service.task;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.entity.NodeDefinition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * MQ 消息发送执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MqTaskExecutor implements TaskExecutor {

    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> execute(NodeDefinition node, Map<String, Object> context) {
        if (node.getConfig() == null || node.getConfig().isBlank()) {
            log.warn("MQ task node {} has no config", node.getNodeId());
            return context;
        }

        try {
            Map<String, Object> config = objectMapper.readValue(node.getConfig(), new TypeReference<>() {});
            String queue = (String) config.get("queue");
            String exchange = (String) config.get("exchange");
            String routingKey = (String) config.get("routingKey");

            if (queue == null && exchange == null) {
                log.warn("MQ task node {} missing queue or exchange", node.getNodeId());
                context.put("error", "Queue or exchange must be specified");
                return context;
            }

            // 获取 AmqpTemplate（如果可用）
            Object amqpTemplate = getAmqpTemplate();
            if (amqpTemplate == null) {
                log.warn("MQ not configured, skipping message send");
                context.put("warning", "MQ not configured");
                return context;
            }

            // 构建消息
            Map<String, Object> message = new HashMap<>();
            message.put("context", context);
            message.put("nodeId", node.getNodeId());
            message.put("timestamp", System.currentTimeMillis());

            // 发送消息
            if (exchange != null && routingKey != null) {
                // 使用反射调用 convertAndSend(exchange, routingKey, message)
                try {
                    amqpTemplate.getClass().getMethod("convertAndSend", String.class, String.class, Object.class)
                            .invoke(amqpTemplate, exchange, routingKey, message);
                    log.info("Sent message to exchange {} with routing key {}", exchange, routingKey);
                } catch (Exception e) {
                    log.error("Failed to send message to exchange", e);
                    context.put("error", "Failed to send message: " + e.getMessage());
                    return context;
                }
            } else if (queue != null) {
                // 使用反射调用 convertAndSend(queue, message)
                try {
                    amqpTemplate.getClass().getMethod("convertAndSend", String.class, Object.class)
                            .invoke(amqpTemplate, queue, message);
                    log.info("Sent message to queue {}", queue);
                } catch (Exception e) {
                    log.error("Failed to send message to queue", e);
                    context.put("error", "Failed to send message: " + e.getMessage());
                    return context;
                }
            }

            context.put("messageSent", true);

        } catch (Exception e) {
            log.error("MQ task execution failed for node {}", node.getNodeId(), e);
            context.put("error", e.getMessage());
        }

        return context;
    }

    private Object getAmqpTemplate() {
        try {
            // 尝试从 Spring 容器获取 AmqpTemplate
            // 这里使用反射避免在没有 AMQP 依赖时编译失败
            Class<?> clazz = Class.forName("org.springframework.amqp.core.AmqpTemplate");
            org.springframework.context.ApplicationContext ctx = getApplicationContext();
            if (ctx != null) {
                return ctx.getBean(clazz);
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private org.springframework.context.ApplicationContext getApplicationContext() {
        // 这里需要通过某种方式获取 ApplicationContext
        // 实际实现时应该通过构造器注入
        // KNOWN ISSUE: Returns null, needs proper ApplicationContext injection
        return null;
    }

    @Override
    public String getType() {
        return "MQ";
    }
}
