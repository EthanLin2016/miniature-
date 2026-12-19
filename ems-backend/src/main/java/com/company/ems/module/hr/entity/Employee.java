package com.company.ems.module.hr.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.company.ems.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 人员主档 hr_employee */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("hr_employee")
public class Employee extends BaseEntity {
    private Long id;
    private String employeeNo;
    private String name;
    private String department;
    private String position;
    /** 标准工时费率（元/人时），项目成员可覆盖 */
    private BigDecimal hourlyRate;
    private String roleCode;
    private LocalDate hireDate;
    private LocalDate leaveDate;
    private Integer status;
}
