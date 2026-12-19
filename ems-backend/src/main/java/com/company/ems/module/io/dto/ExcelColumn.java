package com.company.ems.module.io.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 模板列配置：每个实体声明自己的列，通用引擎按此配置生成模板与校验导入。
 * derived=true 的列：服务端忽略导入值（禁止导入派生字段）；模板中灰显。
 * enumCodes 非空时：导入值必须为中文标签，反查编码。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExcelColumn {
    /** 对应实体字段名（下划线或驼峰，由接入方约定） */
    private String field;
    /** 表头中文 */
    private String header;
    private boolean required;
    /** 派生字段：禁导入 */
    private boolean derived;
    /** 枚举中文标签->编码，键为中文标签 */
    private List<String> enumLabels;
    /** 关联反查提示：如"执行人姓名"，查不到报行号 */
    private String refHint;
}
