package com.comp.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.entity.CompSystemConfig;
import com.comp.entity.CompUser;
import com.comp.mapper.CompSystemConfigMapper;
import com.comp.mapper.CompUserMapper;
import com.comp.service.PasswordService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@Profile("prod")
@RequiredArgsConstructor
public class ProdAdminBootstrap implements ApplicationRunner {

    private final CompUserMapper userMapper;
    private final CompSystemConfigMapper configMapper;
    private final PasswordService passwordService;

    @Value("${app.bootstrap.admin-username:}")
    private String adminUsername;
    @Value("${app.bootstrap.admin-password:}")
    private String adminPassword;
    @Value("${app.bootstrap.school-name:}")
    private String schoolName;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        long activeAdmins = userMapper.selectCount(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUserType, "SYS_ADMIN")
                .eq(CompUser::getStatus, 1));
        if (activeAdmins > 0) return;

        String username = trim(adminUsername);
        String password = adminPassword == null ? "" : adminPassword;
        String configuredSchoolName = trim(schoolName);
        if (username.isBlank() || password.length() < 8 || password.length() > 32
                || configuredSchoolName.isBlank()) {
            throw new IllegalStateException(
                    "生产库没有启用的系统管理员，请配置 BOOTSTRAP_ADMIN_USERNAME、"
                            + "BOOTSTRAP_ADMIN_PASSWORD（8-32 位）和 SCHOOL_NAME");
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUsername, username)) > 0) {
            throw new IllegalStateException("引导管理员账号已存在，但不是启用的系统管理员");
        }

        CompUser admin = new CompUser();
        admin.setUsername(username);
        admin.setPassword(passwordService.encode(password));
        admin.setRealName("系统管理员");
        admin.setUserType("SYS_ADMIN");
        admin.setStatus(1);
        admin.setTokenVersion(0);
        admin.setMustChangePassword(1);
        admin.setCreateTime(LocalDateTime.now());
        userMapper.insert(admin);

        if (configMapper.selectById("school_name") == null) {
            CompSystemConfig config = new CompSystemConfig();
            config.setConfigKey("school_name");
            config.setConfigValue(configuredSchoolName);
            config.setUpdateTime(LocalDateTime.now());
            configMapper.insert(config);
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
