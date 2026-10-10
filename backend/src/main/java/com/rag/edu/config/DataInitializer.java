package com.rag.edu.config;

import com.rag.edu.system.entity.SysUser;
import com.rag.edu.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 空库初始化:dev 使用演示账号;其它环境必须显式配置首次管理员凭据。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    @Override
    public void run(String... args) {
        if (userMapper.selectCount(null) > 0) {
            return;
        }
        if (environment.acceptsProfiles(Profiles.of("prod"))
                || !environment.acceptsProfiles(Profiles.of("dev"))) {
            String username = environment.getProperty("BOOTSTRAP_ADMIN_USERNAME");
            String password = environment.getProperty("BOOTSTRAP_ADMIN_PASSWORD");
            if (username == null || username.isBlank() || username.length() < 3 || username.length() > 20
                    || password == null || password.isBlank() || password.length() < 12
                    || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException("非开发环境空库首次启动须设置 BOOTSTRAP_ADMIN_USERNAME(3-20字符)"
                        + " 和 BOOTSTRAP_ADMIN_PASSWORD(至少12字符、UTF-8最多72字节),已拒绝创建演示账号");
            }
            SysUser admin = new SysUser();
            admin.setUsername(username);
            admin.setPassword(passwordEncoder.encode(password));
            admin.setNickname("管理员");
            admin.setRole(1);
            admin.setStatus(1);
            userMapper.insert(admin);
            log.info("首次管理员初始化完成");
            return;
        }
        SysUser admin = new SysUser();
        admin.setUsername("admin");
        admin.setPassword(passwordEncoder.encode("admin123"));
        admin.setNickname("管理员");
        admin.setRole(1);
        admin.setStatus(1);

        SysUser student = new SysUser();
        student.setUsername("student");
        student.setPassword(passwordEncoder.encode("123456"));
        student.setNickname("测试学生");
        student.setRole(0);
        student.setStatus(1);

        userMapper.insert(admin);
        userMapper.insert(student);
        log.info("开发环境演示账号已创建");
    }
}
