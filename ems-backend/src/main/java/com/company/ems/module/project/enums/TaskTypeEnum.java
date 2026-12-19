package com.company.ems.module.project.enums;

/**
 * 任务类型 9 类（A7 确认）：REQ/PROTO/DEV/TEST/DEPLOY/BUG/IMPL/OPS/OTHER。
 * 字符串入库，不用数字（研发文档公共约定）。
 */
public enum TaskTypeEnum {
    REQ("需求"), PROTO("原型"), DEV("开发"), TEST("测试"),
    DEPLOY("部署"), BUG("缺陷"), IMPL("实施"), OPS("运维"), OTHER("其他");

    private final String label;

    TaskTypeEnum(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static boolean contains(String code) {
        if (code == null) return false;
        for (TaskTypeEnum e : values()) {
            if (e.name().equals(code)) return true;
        }
        return false;
    }
}
