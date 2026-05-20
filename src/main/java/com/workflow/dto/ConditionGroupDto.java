package com.workflow.dto;

import lombok.Data;
import java.util.List;

@Data
public class ConditionGroupDto {
    private String logic;
    private List<ConditionDto> conditions;
}
