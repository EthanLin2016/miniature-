package com.company.ems.module.project.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;

/** 状态流转请求：toStatus 目标状态，reason 原因，approverId 审批人（取消/重开必填） */
@Data
public class TransitionDTO {
    @NotBlank(message = "目标状态不能为空")
    private String toStatus;
    private String reason;
    private Long approverId;
    /** 停滞原因 */
    private String stallReason;
    private LocalDate expectedResumeDate;
    private Long operatorId;
}
