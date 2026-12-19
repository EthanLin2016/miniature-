package com.company.ems.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 金额工具：全系统金额用 BigDecimal，统一 2 位小数、四舍五入。
 * 严禁 double/float 参与金额计算（研发文档 TC-12）。
 */
public final class MoneyUtils {
    private MoneyUtils() {}

    /** 金额统一标度：2 位小数 */
    public static BigDecimal scale2(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2) : v.setScale(2, RoundingMode.HALF_UP);
    }

    /** 安全相加：null 视为 0 */
    public static BigDecimal add(BigDecimal a, BigDecimal b) {
        return scale2(nvl(a).add(nvl(b)));
    }

    /** 安全相减 */
    public static BigDecimal sub(BigDecimal a, BigDecimal b) {
        return scale2(nvl(a).subtract(nvl(b)));
    }

    /** 安全相乘 */
    public static BigDecimal mul(BigDecimal a, BigDecimal b) {
        return scale2(nvl(a).multiply(nvl(b)));
    }

    /** 含税拆分：不含税 + 税额 = 含税（A4 口径） */
    public static BigDecimal[] splitTax(BigDecimal amountIncludingTax, BigDecimal taxRate) {
        BigDecimal excl = scale2(nvl(amountIncludingTax).divide(nvl(taxRate).add(BigDecimal.ONE), 2, RoundingMode.HALF_UP));
        BigDecimal tax = scale2(nvl(amountIncludingTax).subtract(excl));
        return new BigDecimal[]{excl, tax};
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
