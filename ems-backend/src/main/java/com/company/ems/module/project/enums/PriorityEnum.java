package com.company.ems.module.project.enums;

/** 优先级 P0-P3，默认 P2（详细设计 2.2） */
public enum PriorityEnum {
    P0, P1, P2, P3;

    public static boolean contains(String code) {
        if (code == null) return false;
        for (PriorityEnum e : values()) {
            if (e.name().equals(code)) return true;
        }
        return false;
    }
}
