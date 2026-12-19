package com.company.ems.module.project.enums;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * 任务状态机（详细设计 2.3）：
 * 待规划 -> 未开始 -> 进行中 -> 已完成；进行中 <-> 已停滞；取消/重开需审批。
 *
 * 服务端校验「当前状态 + 触发事件 -> 目标状态」是否在白名单，禁止前端直接改 status。
 */
public enum TaskStatusEnum {
    PLANNING("待规划"),
    NOT_STARTED("未开始"),
    IN_PROGRESS("进行中"),
    DONE("已完成"),
    STALLED("已停滞"),
    CANCELLED("已取消");

    private final String label;

    TaskStatusEnum(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 允许的迁移白名单：from -> 允许的 to 集合 */
    private static final Map<TaskStatusEnum, Set<TaskStatusEnum>> ALLOWED = new EnumMap<>(TaskStatusEnum.class);

    static {
        ALLOWED.put(PLANNING, Set.of(NOT_STARTED, CANCELLED));          // 排期 / 取消(审批)
        ALLOWED.put(NOT_STARTED, Set.of(IN_PROGRESS, CANCELLED));        // 开始 / 取消(审批)
        ALLOWED.put(IN_PROGRESS, Set.of(DONE, STALLED, CANCELLED));      // 完成 / 停滞 / 取消(审批)
        ALLOWED.put(STALLED, Set.of(IN_PROGRESS, CANCELLED));            // 恢复 / 取消(审批)
        ALLOWED.put(DONE, Set.of(IN_PROGRESS));                          // 重新打开(审批)
        ALLOWED.put(CANCELLED, Collections.emptySet());                  // 终态
    }

    /** 是否需要审批的迁移：取消、重开 */
    public static boolean needApproval(TaskStatusEnum from, TaskStatusEnum to) {
        return to == CANCELLED || (from == DONE && to == IN_PROGRESS);
    }

    public static boolean canTransition(String fromCode, String toCode) {
        TaskStatusEnum from = fromCode == null ? null : valueOfSafe(fromCode);
        TaskStatusEnum to = toCode == null ? null : valueOfSafe(toCode);
        if (from == null || to == null) return false;
        return ALLOWED.getOrDefault(from, Collections.emptySet()).contains(to);
    }

    /** 完成态：进度计数只认 DONE（且 progress=100 在进度服务里再校验） */
    public static boolean isDone(String code) {
        return DONE.name().equals(code);
    }

    public static boolean contains(String code) {
        return code != null && Arrays.stream(values()).anyMatch(e -> e.name().equals(code));
    }

    private static TaskStatusEnum valueOfSafe(String code) {
        for (TaskStatusEnum e : values()) {
            if (e.name().equals(code)) return e;
        }
        return null;
    }
}
