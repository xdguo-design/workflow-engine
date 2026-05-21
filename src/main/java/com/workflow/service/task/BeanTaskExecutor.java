package com.workflow.service.task;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.entity.NodeDefinition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.*;

/**
 * Bean 方法调用执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BeanTaskExecutor implements TaskExecutor {

    private final ApplicationContext applicationContext;
    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> execute(NodeDefinition node, Map<String, Object> context) {
        if (node.getConfig() == null || node.getConfig().isBlank()) {
            log.warn("Bean task node {} has no config", node.getNodeId());
            return context;
        }

        try {
            Map<String, Object> config = objectMapper.readValue(node.getConfig(), new TypeReference<>() {});
            String beanName = (String) config.get("beanName");
            String methodName = (String) config.get("methodName");

            if (beanName == null || methodName == null) {
                log.warn("Bean task node {} missing beanName or methodName", node.getNodeId());
                return context;
            }

            Object bean = applicationContext.getBean(beanName);

            // 查找接受 Map 参数的方法
            Method method = Arrays.stream(bean.getClass().getMethods())
                    .filter(m -> m.getName().equals(methodName))
                    .filter(m -> m.getParameterCount() == 1)
                    .filter(m -> m.getParameterTypes()[0].isAssignableFrom(Map.class))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException("Method not found: " + methodName + " with Map parameter"));

            Object result = method.invoke(bean, context);

            if (result instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> resultMap = (Map<String, Object>) result;
                context.putAll(resultMap);
            } else if (result != null) {
                context.put("result", result);
            }

        } catch (Exception e) {
            log.error("Bean task execution failed for node {}", node.getNodeId(), e);
            context.put("error", e.getMessage());
        }

        return context;
    }

    @Override
    public String getType() {
        return "BEAN";
    }
}
