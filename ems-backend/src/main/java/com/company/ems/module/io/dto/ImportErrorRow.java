package com.company.ems.module.io.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 导入错误回执行：定位到具体行、列、原因 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImportErrorRow {
    private int row;
    private String column;
    private String value;
    private String reason;
}
