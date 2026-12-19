package com.company.ems.module.project.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.company.ems.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 任务状态变更留痕 pm_task_status_log */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("pm_task_status_log")
public class TaskStatusLog extends BaseEntity {
    private Long id;
    private Long taskId;
    private String fromStatus;
    private String toStatus;
    /** 审批人（取消/重开时必填） */
    private Long approverId;
    private String reason;
    private Long operatorId;
    private LocalDateTime operatedAt;
}
