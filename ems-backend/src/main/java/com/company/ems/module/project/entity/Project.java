package com.company.ems.module.project.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.company.ems.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 项目主档 pm_project */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("pm_project")
public class Project extends BaseEntity {
    private Long id;
    private String projectNo;
    private String name;
    private Long customerId;
    private Long salesOrderId;
    private Long managerId;
    /** 项目预算金额（BigDecimal，禁止浮点） */
    private BigDecimal budgetAmount;
    private LocalDate startDate;
    private LocalDate endDate;
    private String projectType;
    /** PLANNING/IN_PROGRESS/ON_HOLD/CLOSED/CANCELLED */
    private String status;
}
