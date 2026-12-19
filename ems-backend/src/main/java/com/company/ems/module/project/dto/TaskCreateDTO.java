package com.company.ems.module.project.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 新建任务请求 */
@Data
public class TaskCreateDTO {
    @NotBlank(message = "任务名称不能为空")
    private String name;

    @NotBlank(message = "任务类型不能为空")
    private String taskType;

    @NotNull(message = "所属项目不能为空")
    private Long projectId;

    private Long parentId;

    private String priority = "P2";

    private Long assigneeId;

    private LocalDate startDate;

    private LocalDate dueDate;

    @Min(0) @Max(100)
    private Integer progress = 0;

    private BigDecimal estimatedHours;

    private String outputLinks;

    private String description;

    private Integer sortNo = 0;
}
