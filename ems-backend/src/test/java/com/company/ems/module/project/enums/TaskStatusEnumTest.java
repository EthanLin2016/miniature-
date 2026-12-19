package com.company.ems.module.project.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 状态机白名单与审批判定（详细设计 2.3 / 研发文档第三节） */
class TaskStatusEnumTest {

    @Test
    void 允许的正常流转() {
        assertTrue(TaskStatusEnum.canTransition("PLANNING", "NOT_STARTED"));
        assertTrue(TaskStatusEnum.canTransition("NOT_STARTED", "IN_PROGRESS"));
        assertTrue(TaskStatusEnum.canTransition("IN_PROGRESS", "DONE"));
        assertTrue(TaskStatusEnum.canTransition("IN_PROGRESS", "STALLED"));
        assertTrue(TaskStatusEnum.canTransition("STALLED", "IN_PROGRESS"));
    }

    @Test
    void 禁止的跨级流转_未开始不能直接完成() {
        assertFalse(TaskStatusEnum.canTransition("NOT_STARTED", "DONE"));
        assertFalse(TaskStatusEnum.canTransition("PLANNING", "IN_PROGRESS"));
    }

    @Test
    void 已取消是终态() {
        assertFalse(TaskStatusEnum.canTransition("CANCELLED", "IN_PROGRESS"));
        assertFalse(TaskStatusEnum.canTransition("CANCELLED", "PLANNING"));
    }

    @Test
    void 取消与重开需要审批() {
        assertTrue(TaskStatusEnum.needApproval(TaskStatusEnum.IN_PROGRESS, TaskStatusEnum.CANCELLED));
        assertTrue(TaskStatusEnum.needApproval(TaskStatusEnum.DONE, TaskStatusEnum.IN_PROGRESS));
        // 正常完成不需审批
        assertFalse(TaskStatusEnum.needApproval(TaskStatusEnum.IN_PROGRESS, TaskStatusEnum.DONE));
        // 进行中->停滞不需审批
        assertFalse(TaskStatusEnum.needApproval(TaskStatusEnum.IN_PROGRESS, TaskStatusEnum.STALLED));
    }

    @Test
    void 完成态判定() {
        assertTrue(TaskStatusEnum.isDone("DONE"));
        assertFalse(TaskStatusEnum.isDone("IN_PROGRESS"));
    }
}
