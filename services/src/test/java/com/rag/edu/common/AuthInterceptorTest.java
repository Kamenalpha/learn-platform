package com.rag.edu.common;

import com.rag.edu.config.RagProperties;
import com.rag.edu.system.entity.SysUser;
import com.rag.edu.system.mapper.SysUserMapper;
import com.rag.edu.system.service.UserService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthInterceptorTest {

    private static final String TEST_SECRET = "isolated-auth-test-secret-at-least-32-characters";
    private final SysUserMapper userMapper = mock(SysUserMapper.class);
    private final JwtUtil jwtUtil = new JwtUtil(properties());
    private final AuthInterceptor interceptor = new AuthInterceptor(jwtUtil, userMapper);
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clearUserContext() {
        UserContext.clear();
    }

    @Test
    void ordinaryUserCallingAdminApiIsRejectedWith403() {
        SysUser account = account(0);
        BizException error = assertThrows(BizException.class,
                () -> authenticate("/api/admin/users", token(account, 0)));
        assertEquals(403, error.getCode());
        assertNull(UserContext.get());
    }

    @Test
    void adminCallingAdminApiPasses() {
        SysUser account = account(1);
        authenticate("/api/admin/users", token(account, 1));
        assertEquals(1, UserContext.get().getRole());
    }

    @Test
    void ordinaryUserCallingNonAdminApiPasses() {
        SysUser account = account(0);
        assertDoesNotThrow(() -> authenticate("/api/exam/mistakes", token(account, 0)));
    }

    @Test
    void tokenQueryParamAcceptedOnDocumentFilePreview() {
        SysUser account = account(0);
        var request = new MockHttpServletRequest("GET", "/api/docs/9/file");
        request.addParameter("token", token(account, 0));
        assertDoesNotThrow(() -> interceptor.preHandle(request, response, new Object()));
    }

    @Test
    void tokenQueryParamAcceptedOnPublicResourcePreview() {
        SysUser account = account(0);
        var request = new MockHttpServletRequest("GET", "/api/public/docs/9/preview");
        request.addParameter("token", token(account, 0));
        assertDoesNotThrow(() -> interceptor.preHandle(request, response, new Object()));
    }

    @Test
    void tokenQueryParamIgnoredOnNonPreviewPath() {
        var request = new MockHttpServletRequest("GET", "/api/exam/mistakes");
        request.addParameter("token", "unused-token");
        BizException error = assertThrows(BizException.class,
                () -> interceptor.preHandle(request, response, new Object()));
        assertEquals(401, error.getCode());
    }

    @Test
    void tokenCannotRetainAdminRoleAfterDemotion() {
        SysUser account = account(1);
        String token = token(account, 1);
        new UserService(userMapper, new BCryptPasswordEncoder(4)).updateRole(2L, 0);
        BizException error = assertThrows(BizException.class,
                () -> authenticate("/api/admin/users", token));
        assertEquals(403, error.getCode());
        assertNull(UserContext.get());
        authenticate("/api/auth/me", token);
        assertEquals(0, UserContext.get().getRole());
    }

    @Test
    void deletedOrDisabledAccountCannotUseAnExistingToken() {
        SysUser account = account(1);
        String token = token(account, 1);
        account.setStatus(0);
        assertEquals(401, assertThrows(BizException.class,
                () -> authenticate("/api/admin/users", token)).getCode());
        when(userMapper.selectById(2L)).thenReturn(null);
        assertEquals(401, assertThrows(BizException.class,
                () -> authenticate("/api/admin/users", token)).getCode());
        assertNull(UserContext.get());
    }

    @Test
    void passwordChangeInvalidatesExistingTokenAndStoresBcrypt() {
        SysUser account = account(1);
        String oldToken = token(account, 1);
        var encoder = new BCryptPasswordEncoder(4);
        new UserService(userMapper, encoder).updatePassword(2L, "fresh-passphrase-2026");
        assertTrue(encoder.matches("fresh-passphrase-2026", account.getPassword()));
        verify(userMapper).updateById(account);
        assertEquals(401, assertThrows(BizException.class,
                () -> authenticate("/api/admin/users", oldToken)).getCode());
        authenticate("/api/admin/users", token(account, 1));
        assertEquals(1, UserContext.get().getRole());
    }

    @Test
    void oldTokenWithoutPasswordFingerprintRequiresLogin() {
        account(1);
        String oldToken = Jwts.builder().subject("user").claim("uid", 2L).claim("role", 1)
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8))).compact();
        assertEquals(401, assertThrows(BizException.class,
                () -> authenticate("/api/admin/users", oldToken)).getCode());
    }

    @Test
    void mvcAsyncStartClearsIdentityBeforeTheThreadHandlesAPublicRequest() throws Exception {
        SysUser account = account(1);
        var mvc = MockMvcBuilders.standaloneSetup(new StreamController())
                .addMappedInterceptors(new String[]{"/api/chat/**"}, interceptor).build();
        var result = mvc.perform(get("/api/chat/test-stream")
                        .header("Authorization", "Bearer " + token(account, 1)))
                .andExpect(request().asyncStarted()).andReturn();
        assertNull(UserContext.get());
        mvc.perform(get("/api/public/test-context")).andExpect(content().string("anonymous"));
        result.getRequest().getAsyncContext().complete();
    }

    private void authenticate(String path, String token) {
        var request = new MockHttpServletRequest("GET", path);
        request.addHeader("Authorization", "Bearer " + token);
        interceptor.preHandle(request, response, new Object());
    }

    private SysUser account(int role) {
        SysUser account = new SysUser();
        account.setUserId(2L);
        account.setUsername("user");
        account.setPassword("isolated-stored-password-hash");
        account.setRole(role);
        account.setStatus(1);
        when(userMapper.selectById(2L)).thenReturn(account);
        return account;
    }

    private String token(SysUser account, int tokenRole) {
        return jwtUtil.createToken(new LoginUser(2L, "user", tokenRole), account.getPassword());
    }

    private static RagProperties properties() {
        var properties = new RagProperties();
        properties.setJwtSecret(TEST_SECRET);
        return properties;
    }

    @RestController
    static class StreamController {
        @GetMapping(value = "/api/chat/test-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
        public Flux<String> stream() {
            return Flux.never();
        }

        @GetMapping("/api/public/test-context")
        public String context() {
            return UserContext.get() == null ? "anonymous" : "authenticated";
        }
    }
}
