package com.company.ems.module.io.service;

import com.company.ems.module.io.dto.ExcelColumn;
import com.company.ems.module.project.enums.PriorityEnum;
import com.company.ems.module.project.enums.TaskStatusEnum;
import com.company.ems.module.project.enums.TaskTypeEnum;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 模板注册中心：各实体只在此声明列配置即可接入通用 IO 引擎，禁止逐页面重复开发。
 * 已支持编码见研发文档 2.6：TASK/CUSTOMER/SUPPLIER/... （本期先落地 TASK）。
 */
@Component
public class TemplateRegistry {

    private static final Map<String, List<ExcelColumn>> REGISTRY = new HashMap<>();
    private static final Map<String, String> STRATEGY = new HashMap<>();

    static {
        // TASK 任务模板 16 列（Excel导入导出能力设计 V1.0）
        List<ExcelColumn> task = new ArrayList<>();
        task.add(col("name", "任务名称", true, false, null, null));
        task.add(col("taskType", "任务类型", true, false,
                Arrays.stream(TaskTypeEnum.values()).map(TaskTypeEnum::getLabel).collect(Collectors.toList()), null));
        task.add(col("projectNo", "所属项目编号", true, false, null, "项目编号反查"));
        task.add(col("parentTaskNo", "父任务编号", false, false, null, "父任务编号反查"));
        task.add(col("status", "状态", false, false,
                Arrays.stream(TaskStatusEnum.values()).map(TaskStatusEnum::getLabel).collect(Collectors.toList()), null));
        task.add(col("priority", "优先级", false, false,
                Arrays.stream(PriorityEnum.values()).map(Enum::name).collect(Collectors.toList()), null));
        task.add(col("assigneeName", "执行人姓名", false, false, null, "人员姓名反查"));
        task.add(col("startDate", "开始时间", false, false, null, null));
        task.add(col("dueDate", "截止时间", false, false, null, null));
        task.add(col("progress", "进度(0-100)", false, false, null, null));
        task.add(col("estimatedHours", "预估工时", false, false, null, null));
        task.add(col("outputLinks", "产出物链接", false, false, null, null));
        task.add(col("description", "任务说明", false, false, null, null));
        task.add(col("sortNo", "排序号", false, false, null, null));
        // 派生列：禁导入，模板灰显
        task.add(col("actualHours", "实际工时(派生)", false, true, null, null));
        task.add(col("computedProgress", "汇总进度(派生)", false, true, null, null));
        REGISTRY.put("TASK", task);
        STRATEGY.put("TASK", "SKIP_ERROR"); // 台账类：跳过错误行
        // 资金类示例（本期未建实体，仅登记策略，接入时补列配置）
        STRATEGY.put("RECEIPT", "ALL_OR_NOTHING");
        STRATEGY.put("PAYMENT", "ALL_OR_NOTHING");
    }

    private static ExcelColumn col(String field, String header, boolean required, boolean derived,
                                   List<String> enumLabels, String refHint) {
        return ExcelColumn.builder().field(field).header(header).required(required)
                .derived(derived).enumLabels(enumLabels).refHint(refHint).build();
    }

    public List<ExcelColumn> columns(String entityCode) {
        List<ExcelColumn> cols = REGISTRY.get(entityCode);
        if (cols == null) throw new IllegalArgumentException("未注册的实体编码：" + entityCode);
        return cols;
    }

    public String strategy(String entityCode) {
        return STRATEGY.getOrDefault(entityCode, "SKIP_ERROR");
    }

    public Set<String> supported() {
        return REGISTRY.keySet();
    }
}
