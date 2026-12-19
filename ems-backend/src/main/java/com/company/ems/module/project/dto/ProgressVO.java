package com.company.ems.module.project.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 派生进度结果（不落库，实时算） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProgressVO {
    /** 目标对象类型：TASK / PROJECT */
    private String targetType;
    private Long targetId;
    /** 总数 */
    private int total;
    /** 已完成数（status=DONE 且 progress=100） */
    private int done;
    /** 进度百分比：done/total*100 四舍五入取整；total=0 时为 0 */
    private int progressPct;
}
