package com.company.ems.module.project.enums;

/** 项目状态（pm_project.status） */
public enum ProjectStatusEnum {
    PLANNING("规划中"), IN_PROGRESS("进行中"), ON_HOLD("暂停"), CLOSED("已结项"), CANCELLED("已取消");

    private final String label;

    ProjectStatusEnum(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static boolean contains(String code) {
        if (code == null) return false;
        for (ProjectStatusEnum e : values()) {
            if (e.name().equals(code)) return true;
        }
        return false;
    }
}
