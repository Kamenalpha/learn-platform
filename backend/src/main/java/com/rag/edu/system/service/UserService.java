package com.rag.edu.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rag.edu.common.BizException;
import com.rag.edu.system.entity.SysUser;
import com.rag.edu.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 用户管理(管理员)
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public List<SysUser> list() {
        List<SysUser> users = userMapper.selectList(
                new LambdaQueryWrapper<SysUser>().orderByAsc(SysUser::getUserId));
        users.forEach(u -> u.setPassword(null));
        return users;
    }

    public void updateRole(Long userId, Integer role) {
        if (role == null || role < 0 || role > 1) {
            throw new BizException("角色仅支持用户(0)或管理员(1)");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        user.setRole(role);
        userMapper.updateById(user);
    }

    public void updatePassword(Long userId, String password) {
        if (password == null || password.isBlank() || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BizException("新密码至少12字符、UTF-8最多72字节");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        user.setPassword(passwordEncoder.encode(password));
        userMapper.updateById(user);
    }

    public void delete(Long userId) {
        if (userId.equals(com.rag.edu.common.UserContext.userId())) {
            throw new BizException("不能删除当前登录账号");
        }
        userMapper.deleteById(userId);
    }
}
