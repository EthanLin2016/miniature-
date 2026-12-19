package com.company.ems.common;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** 金额 BigDecimal 精度与含税拆分（A4 口径、TC-12 禁浮点） */
class MoneyUtilsTest {

    @Test
    void 金额统一两位小数_四舍五入() {
        assertEquals(new BigDecimal("3.14"), MoneyUtils.scale2(new BigDecimal("3.14159")));
        assertEquals(new BigDecimal("3.15"), MoneyUtils.scale2(new BigDecimal("3.145")));
        assertEquals(new BigDecimal("0.00"), MoneyUtils.scale2(null));
    }

    @Test
    void 安全加减乘_null视为零() {
        assertEquals(new BigDecimal("30.00"), MoneyUtils.add(new BigDecimal("10"), new BigDecimal("20")));
        assertEquals(new BigDecimal("10.00"), MoneyUtils.add(new BigDecimal("10"), null));
        assertEquals(new BigDecimal("5.00"), MoneyUtils.sub(new BigDecimal("10"), new BigDecimal("5")));
        assertEquals(new BigDecimal("200.00"), MoneyUtils.mul(new BigDecimal("10"), new BigDecimal("20")));
    }

    @Test
    void 含税拆分_含税等于不含税加税额() {
        // 含税 113，税率 13% -> 不含税 100，税额 13
        BigDecimal[] parts = MoneyUtils.splitTax(new BigDecimal("113.00"), new BigDecimal("0.13"));
        assertEquals(new BigDecimal("100.00"), parts[0]);
        assertEquals(new BigDecimal("13.00"), parts[1]);
        assertEquals(new BigDecimal("113.00"), parts[0].add(parts[1]));
    }

    @Test
    void 浮点精度陷阱_BigDecimal不丢精度() {
        // 验证用 String 构造的 BigDecimal 不会像 double 那样 0.1+0.2=0.30000000000000004
        BigDecimal sum = MoneyUtils.add(new BigDecimal("0.1"), new BigDecimal("0.2"));
        assertEquals(new BigDecimal("0.30"), sum);
    }
}
