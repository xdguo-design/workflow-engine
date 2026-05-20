package com.workflow.dto;

import lombok.Data;

@Data
public class ConditionDto {
    private String field;
    private String operator;
    private String value;
}
