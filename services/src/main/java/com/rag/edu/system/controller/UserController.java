package com.rag.edu.system.controller;

import com.rag.edu.common.Result;
import com.rag.edu.system.dto.AuthDtos.PasswordReq;
import com.rag.edu.system.entity.SysUser;
import com.rag.edu.system.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户管理(管理员)
 */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public Result<List<SysUser>> list() {
        return Result.ok(userService.list());
    }

    @PutMapping("/{userId}/role")
    public Result<Void> updateRole(@PathVariable Long userId, @RequestParam Integer role) {
        userService.updateRole(userId, role);
        return Result.ok();
    }

    /** 管理员修改自己或其它账号的密码;已有令牌会在后续请求失效。 */
    @PutMapping("/{userId}/password")
    public Result<Void> updatePassword(@PathVariable Long userId, @Valid @RequestBody PasswordReq req) {
        userService.updatePassword(userId, req.password());
        return Result.ok();
    }

    @DeleteMapping("/{userId}")
    public Result<Void> delete(@PathVariable Long userId) {
        userService.delete(userId);
        return Result.ok();
    }
}
