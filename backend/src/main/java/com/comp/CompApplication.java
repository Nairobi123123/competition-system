package com.comp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.comp.mapper")
@EnableScheduling
public class CompApplication {
    public static void main(String[] args) {
        SpringApplication.run(CompApplication.class, args);
        System.out.println("========================================");
        System.out.println("  高校大学生学科竞赛管理系统后端启动成功");
        System.out.println("  API 地址: http://localhost:8080");
        System.out.println("========================================");
    }
}
