package com.company.ems.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理：业务异常按码返回；参数校验返回首条错误；未知异常记录日志并统一返回。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public R<Void> handleBiz(BizException e) {
        return R.fail(e.getCode(), e.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public R<Void> handleValid(Exception e) {
        String msg;
        if (e instanceof MethodArgumentNotValidException m) {
            msg = m.getBindingResult().getFieldErrors().stream()
                    .findFirst().map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                    .orElse("参数校验失败");
        } else if (e instanceof BindException b) {
            msg = b.getBindingResult().getFieldErrors().stream()
                    .findFirst().map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                    .orElse("参数校验失败");
        } else {
            msg = "参数校验失败";
        }
        return R.fail(400, msg);
    }

    @ExceptionHandler(Exception.class)
    public R<Void> handleOther(Exception e) {
        log.error("未处理异常", e);
        return R.fail(500, "系统异常，请联系管理员");
    }
}
