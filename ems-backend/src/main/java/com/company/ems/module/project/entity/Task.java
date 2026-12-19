package com.company.ems.module.project.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.company.ems.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 任务表 pm_task。
 * progress 只存叶子填报值；父级/项目进度由 TaskProgressService 实时算，不落库（A6）。
 * version 乐观锁：DDL 原脚本缺此列，见 migrations/V1__add_version.sql。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("pm_task")
public class Task extends BaseEntity {
    private Long id;
    private String taskNo;
    private String name;
    /** REQ/PROTO/DEV/TEST/DEPLOY/BUG/IMPL/OPS/OTHER */
    private String taskType;
    private Long projectId;
    /** 父任务，NULL 为顶层；不限层级，须防环（A8） */
    private Long parentId;
    /** PLANNING/NOT_STARTED/IN_PROGRESS/DONE/STALLED/CANCELLED */
    private String status;
    /** P0/P1/P2/P3 */
    private String priority;
    private Long assigneeId;
    private LocalDate startDate;
    private LocalDate dueDate;
    /** 状态=DONE 时系统自动写入 */
    private LocalDate actualFinishDate;
    /** 叶子填报 0-100 */
    private Integer progress;
    /** 预估工时，仅用于成本/工时加权，不参与进度（A6） */
    private BigDecimal estimatedHours;
    /** 实际工时，来自工时登记，禁止手工改 */
    private BigDecimal actualHours;
    private String outputLinks;
    private String description;
    private Integer sortNo;
    private Long createdBy;

    @Version
    private Integer version;
}
