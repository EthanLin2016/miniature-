package com.company.ems.module.io.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 预校验/提交报告：总行数、可导入行、错误行、批次号 */
@Data
public class ImportReport {
    private String entityCode;
    private String batchNo;
    private int totalRows;
    private int validRows;
    private int errorRows;
    /** 资金类策略：ALL_OR_NOTHING（全部成功才提交）/ SKIP_ERROR（跳过错误行） */
    private String strategy;
    private List<ImportErrorRow> errors = new ArrayList<>();
}
