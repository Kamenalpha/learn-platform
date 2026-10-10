package com.rag.edu.system.service;

import com.rag.edu.common.BizException;
import com.rag.edu.common.JwtUtil;
import com.rag.edu.system.dto.AuthDtos.LoginReq;
import com.rag.edu.system.dto.AuthDtos.RegisterReq;
import com.rag.edu.system.entity.SysUser;
import com.rag.edu.system.mapper.SysUserMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private final SysUserMapper users = mock(SysUserMapper.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final JwtUtil jwt = mock(JwtUtil.class);
    private final AuthService service = new AuthService(users, encoder, jwt);

    @Test
    void disabledAccountCannotLogInEvenWithTheCorrectPassword() {
        SysUser user = new SysUser();
        user.setUserId(1L);
        user.setPassword(encoder.encode("isolated-password"));
        user.setStatus(0);
        when(users.selectOne(any())).thenReturn(user);

        assertEquals(403, assertThrows(BizException.class,
                () -> service.login(new LoginReq("user", "isolated-password"))).getCode());
        verifyNoInteractions(jwt);
    }

    @Test
    void registrationCreatesAnEnabledOrdinaryAccount() {
        service.register(new RegisterReq("new-user", "isolated-password", "新用户"));
        var captured = ArgumentCaptor.forClass(SysUser.class);
        verify(users).insert(captured.capture());
        assertEquals(1, captured.getValue().getStatus());
        assertEquals(0, captured.getValue().getRole());
        assertTrue(encoder.matches("isolated-password", captured.getValue().getPassword()));
    }
}
