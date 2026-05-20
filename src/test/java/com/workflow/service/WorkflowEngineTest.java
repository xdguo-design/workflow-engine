package com.workflow.service;

import com.workflow.dto.ConditionDto;
import com.workflow.dto.ConditionGroupDto;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WorkflowEngineTest {

    private final WorkflowEngine engine = new WorkflowEngine(null, null, null, null, null, null);

    @Test
    void evaluateOperatorEQ() {
        assertTrue(engine.evaluateOperator("hello", "EQ", "hello"));
        assertFalse(engine.evaluateOperator("hello", "EQ", "world"));
    }

    @Test
    void evaluateOperatorNE() {
        assertTrue(engine.evaluateOperator("hello", "NE", "world"));
        assertFalse(engine.evaluateOperator("hello", "NE", "hello"));
    }

    @Test
    void evaluateOperatorGT() {
        assertTrue(engine.evaluateOperator("10", "GT", "5"));
        assertFalse(engine.evaluateOperator("5", "GT", "10"));
        assertFalse(engine.evaluateOperator("5", "GT", "5"));
    }

    @Test
    void evaluateOperatorGE() {
        assertTrue(engine.evaluateOperator("10", "GE", "5"));
        assertTrue(engine.evaluateOperator("5", "GE", "5"));
        assertFalse(engine.evaluateOperator("5", "GE", "10"));
    }

    @Test
    void evaluateOperatorLT() {
        assertTrue(engine.evaluateOperator("5", "LT", "10"));
        assertFalse(engine.evaluateOperator("10", "LT", "5"));
    }

    @Test
    void evaluateOperatorLE() {
        assertTrue(engine.evaluateOperator("5", "LE", "10"));
        assertTrue(engine.evaluateOperator("5", "LE", "5"));
        assertFalse(engine.evaluateOperator("10", "LE", "5"));
    }

    @Test
    void evaluateOperatorCONTAINS() {
        assertTrue(engine.evaluateOperator("hello world", "CONTAINS", "world"));
        assertFalse(engine.evaluateOperator("hello", "CONTAINS", "world"));
    }

    @Test
    void evaluateOperatorNOT_CONTAINS() {
        assertTrue(engine.evaluateOperator("hello", "NOT_CONTAINS", "world"));
        assertFalse(engine.evaluateOperator("hello world", "NOT_CONTAINS", "world"));
    }

    @Test
    void evaluateOperatorIS_EMPTY() {
        assertTrue(engine.evaluateOperator(null, "IS_EMPTY", ""));
        assertTrue(engine.evaluateOperator("", "IS_EMPTY", ""));
        assertFalse(engine.evaluateOperator("hello", "IS_EMPTY", ""));
    }

    @Test
    void evaluateOperatorIS_NOT_EMPTY() {
        assertTrue(engine.evaluateOperator("hello", "IS_NOT_EMPTY", ""));
        assertFalse(engine.evaluateOperator("", "IS_NOT_EMPTY", ""));
    }

    @Test
    void evaluateConditionGroupAND_allTrue() {
        ConditionGroupDto group = new ConditionGroupDto();
        group.setLogic("AND");

        ConditionDto c1 = new ConditionDto();
        c1.setField("score");
        c1.setOperator("GE");
        c1.setValue("60");

        ConditionDto c2 = new ConditionDto();
        c2.setField("age");
        c2.setOperator("GE");
        c2.setValue("18");

        group.setConditions(List.of(c1, c2));

        Map<String, Object> context = Map.of("score", "80", "age", "25");
        assertTrue(engine.evaluateConditionGroup(group, context));
    }

    @Test
    void evaluateConditionGroupAND_oneFalse() {
        ConditionGroupDto group = new ConditionGroupDto();
        group.setLogic("AND");

        ConditionDto c1 = new ConditionDto();
        c1.setField("score");
        c1.setOperator("GE");
        c1.setValue("60");

        ConditionDto c2 = new ConditionDto();
        c2.setField("age");
        c2.setOperator("GE");
        c2.setValue("18");

        group.setConditions(List.of(c1, c2));

        Map<String, Object> context = Map.of("score", "80", "age", "15");
        assertFalse(engine.evaluateConditionGroup(group, context));
    }

    @Test
    void evaluateConditionGroupOR_oneTrue() {
        ConditionGroupDto group = new ConditionGroupDto();
        group.setLogic("OR");

        ConditionDto c1 = new ConditionDto();
        c1.setField("score");
        c1.setOperator("GE");
        c1.setValue("60");

        ConditionDto c2 = new ConditionDto();
        c2.setField("age");
        c2.setOperator("GE");
        c2.setValue("18");

        group.setConditions(List.of(c1, c2));

        Map<String, Object> context = Map.of("score", "30", "age", "25");
        assertTrue(engine.evaluateConditionGroup(group, context));
    }

    @Test
    void evaluateConditionGroupOR_allFalse() {
        ConditionGroupDto group = new ConditionGroupDto();
        group.setLogic("OR");

        ConditionDto c1 = new ConditionDto();
        c1.setField("score");
        c1.setOperator("GE");
        c1.setValue("60");

        ConditionDto c2 = new ConditionDto();
        c2.setField("age");
        c2.setOperator("GE");
        c2.setValue("18");

        group.setConditions(List.of(c1, c2));

        Map<String, Object> context = Map.of("score", "30", "age", "15");
        assertFalse(engine.evaluateConditionGroup(group, context));
    }

    @Test
    void evaluateConditionGroupEmpty() {
        ConditionGroupDto group = new ConditionGroupDto();
        group.setLogic("AND");
        group.setConditions(List.of());

        assertTrue(engine.evaluateConditionGroup(group, Map.of()));
    }

    @Test
    void evaluateOperatorUnknownReturnsFalse() {
        assertFalse(engine.evaluateOperator("hello", "UNKNOWN_OP", "hello"));
    }

    @Test
    void evaluateOperatorNullFieldValue() {
        assertFalse(engine.evaluateOperator(null, "EQ", "hello"));
        assertFalse(engine.evaluateOperator(null, "CONTAINS", "hello"));
        assertTrue(engine.evaluateOperator(null, "IS_EMPTY", ""));
    }

    @Test
    void evaluateOperatorNumericStringComparison() {
        assertTrue(engine.evaluateOperator("100", "GT", "50"));
        assertTrue(engine.evaluateOperator("3.14", "GT", "3.13"));
        assertFalse(engine.evaluateOperator("2.5", "GT", "10"));
    }

    @Test
    void evaluateOperatorNonNumericFallback() {
        assertTrue(engine.evaluateOperator("abc", "GT", "abb"));
        assertFalse(engine.evaluateOperator("abc", "GT", "abd"));
    }

    @Test
    void evaluateOperatorEQWithDifferentTypes() {
        assertTrue(engine.evaluateOperator(42, "EQ", "42"));
        assertFalse(engine.evaluateOperator(42, "EQ", "43"));
    }

    @Test
    void evaluateConditionGroupNullConditions() {
        ConditionGroupDto group = new ConditionGroupDto();
        group.setLogic("AND");
        group.setConditions(null);

        assertTrue(engine.evaluateConditionGroup(group, Map.of()));
    }

    @Test
    void evaluateConditionGroupOR_shortCircuit() {
        ConditionGroupDto group = new ConditionGroupDto();
        group.setLogic("OR");

        ConditionDto c1 = new ConditionDto();
        c1.setField("x");
        c1.setOperator("EQ");
        c1.setValue("1");

        ConditionDto c2 = new ConditionDto();
        c2.setField("y");
        c2.setOperator("EQ");
        c2.setValue("2");

        group.setConditions(List.of(c1, c2));

        Map<String, Object> ctx = new java.util.HashMap<>();
        ctx.put("x", "1");
        assertTrue(engine.evaluateConditionGroup(group, ctx));
    }

    @Test
    void evaluateConditionGroupAND_shortCircuit() {
        ConditionGroupDto group = new ConditionGroupDto();
        group.setLogic("AND");

        ConditionDto c1 = new ConditionDto();
        c1.setField("x");
        c1.setOperator("EQ");
        c1.setValue("1");

        ConditionDto c2 = new ConditionDto();
        c2.setField("y");
        c2.setOperator("EQ");
        c2.setValue("2");

        group.setConditions(List.of(c1, c2));

        Map<String, Object> ctx = new java.util.HashMap<>();
        ctx.put("x", "0");
        ctx.put("y", "2");
        assertFalse(engine.evaluateConditionGroup(group, ctx));
    }

    @Test
    void evaluateOperatorLE_equal() {
        assertTrue(engine.evaluateOperator("5", "LE", "5"));
    }

    @Test
    void evaluateOperatorLE_greater() {
        assertFalse(engine.evaluateOperator("10", "LE", "5"));
    }
}
