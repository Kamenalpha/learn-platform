package com.rag.edu.system.service;

import com.rag.edu.common.BizException;
import com.rag.edu.system.mapper.SysUserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class UserServiceTest {
    private final SysUserMapper users = mock(SysUserMapper.class);
    private final UserService service = new UserService(users, new BCryptPasswordEncoder(4));

    @Test
    void passwordResetRejectsShortAndOverlongUtf8InputsBeforeWriting() {
        assertThrows(BizException.class, () -> service.updatePassword(1L, "short"));
        assertThrows(BizException.class, () -> service.updatePassword(1L, " ".repeat(12)));
        assertThrows(BizException.class, () -> service.updatePassword(1L, "密".repeat(25)));
        verifyNoInteractions(users);
    }

    @Test
    void invalidRoleIsRejectedBeforeWriting() {
        assertThrows(BizException.class, () -> service.updateRole(1L, 2));
        verifyNoInteractions(users);
    }
}
