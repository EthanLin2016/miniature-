package com.company.ems.module.project.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 新建项目请求 */
@Data
public class ProjectCreateDTO {
    @NotBlank(message = "项目编号不能为空")
    private String projectNo;
    @NotBlank(message = "项目名称不能为空")
    private String name;
    private Long customerId;
    private Long salesOrderId;
    private Long managerId;
    private BigDecimal budgetAmount;
    private LocalDate startDate;
    private LocalDate endDate;
    private String projectType;
    private String status = "PLANNING";
}
