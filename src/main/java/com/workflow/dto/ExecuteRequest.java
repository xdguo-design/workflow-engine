package com.workflow.dto;

import lombok.Data;
import java.util.Map;

@Data
public class ExecuteRequest {
    private Map<String, Object> context;
}
