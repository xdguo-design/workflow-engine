package com.workflow.service.task;

import com.workflow.entity.NodeDefinition;
import java.util.Map;

/**
 * 任务节点执行器接口
 */
public interface TaskExecutor {

    /**
     * 执行任务节点
     * @param node 节点定义
     * @param context 执行上下文
     * @return 更新后的上下文
     */
    Map<String, Object> execute(NodeDefinition node, Map<String, Object> context);

    /**
     * 获取支持的任务类型
     */
    String getType();
}
