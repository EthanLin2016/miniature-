package com.company.ems.module.project.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 叶子任务填报进度（仅叶子可填，父级由汇总算） */
@Data
public class ProgressDTO {
    @NotNull(message = "进度不能为空")
    @Min(0) @Max(100)
    private Integer progress;
    private Long reporterId;
}
