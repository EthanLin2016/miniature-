package com.company.ems.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一返回结构。
 * code=0 成功，非 0 失败；金额字段一律用 String/BigDecimal，禁止浮点。
 */
@Data
public class R<T> implements Serializable {
    private int code;
    private String msg;
    private T data;

    public static <T> R<T> ok(T data) {
        R<T> r = new R<>();
        r.setCode(0);
        r.setMsg("success");
        r.setData(data);
        return r;
    }

    public static <T> R<T> ok() {
        return ok(null);
    }

    public static <T> R<T> fail(int code, String msg) {
        R<T> r = new R<>();
        r.setCode(code);
        r.setMsg(msg);
        return r;
    }
}
