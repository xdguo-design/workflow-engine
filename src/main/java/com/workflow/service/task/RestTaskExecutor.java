package com.workflow.service.task;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.entity.NodeDefinition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * REST 接口调用执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RestTaskExecutor implements TaskExecutor {

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public Map<String, Object> execute(NodeDefinition node, Map<String, Object> context) {
        if (node.getConfig() == null || node.getConfig().isBlank()) {
            log.warn("REST task node {} has no config", node.getNodeId());
            return context;
        }

        try {
            Map<String, Object> config = objectMapper.readValue(node.getConfig(), new TypeReference<>() {});
            String url = (String) config.get("url");
            String method = (String) config.getOrDefault("method", "POST");
            @SuppressWarnings("unchecked")
            Map<String, String> headers = (Map<String, String>) config.get("headers");
            String bodyTemplate = (String) config.get("bodyTemplate");

            if (url == null) {
                log.warn("REST task node {} missing url", node.getNodeId());
                return context;
            }

            // 替换 URL 中的变量
            url = replaceVariables(url, context);

            // 构建请求头
            HttpHeaders httpHeaders = new HttpHeaders();
            if (headers != null) {
                headers.forEach(httpHeaders::add);
            }
            httpHeaders.setContentType(MediaType.APPLICATION_JSON);

            // 构建请求体
            Object body = null;
            if (bodyTemplate != null && !bodyTemplate.isBlank()) {
                if ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method)) {
                    String bodyStr = replaceVariables(bodyTemplate, context);
                    try {
                        body = objectMapper.readValue(bodyStr, Object.class);
                    } catch (Exception e) {
                        body = bodyStr;
                    }
                }
            }

            HttpEntity<?> request = new HttpEntity<>(body, httpHeaders);

            // 发送请求
            ResponseEntity<Map> response = restTemplate.exchange(
                    url,
                    HttpMethod.valueOf(method),
                    request,
                    Map.class
            );

            if (response.getBody() != null) {
                context.put("response", response.getBody());
                context.put("statusCode", response.getStatusCode().value());
            }

        } catch (Exception e) {
            log.error("REST task execution failed for node {}", node.getNodeId(), e);
            context.put("error", e.getMessage());
        }

        return context;
    }

    private String replaceVariables(String template, Map<String, Object> context) {
        if (template == null) return null;

        String result = template;
        for (Map.Entry<String, Object> entry : context.entrySet()) {
            String placeholder = "${context." + entry.getKey() + "}";
            if (result.contains(placeholder)) {
                result = result.replace(placeholder, String.valueOf(entry.getValue()));
            }
        }
        return result;
    }

    @Override
    public String getType() {
        return "REST";
    }
}
