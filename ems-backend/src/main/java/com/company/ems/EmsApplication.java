package com.company.ems;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;

/**
 * 启动类。
 * 本期为 P0 骨架，暂排除 Security 自动配置以便无库环境启动自检；
 * 接口联调阶段移除 exclude 并接入 JWT 过滤器即可。
 */
@SpringBootApplication(exclude = SecurityAutoConfiguration.class)
public class EmsApplication {
    public static void main(String[] args) {
        SpringApplication.run(EmsApplication.class, args);
    }
}
