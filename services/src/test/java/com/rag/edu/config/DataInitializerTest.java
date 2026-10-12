package com.rag.edu.config;

import com.rag.edu.system.entity.SysUser;
import com.rag.edu.system.mapper.SysUserMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DataInitializerTest {
    private final SysUserMapper users = mock(SysUserMapper.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Test
    void emptyProductionDatabaseRequiresExplicitCredentials() {
        var environment = environment("prod");
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> new DataInitializer(users, encoder, environment).run());
        assertTrue(error.getMessage().contains("BOOTSTRAP_ADMIN_PASSWORD"));
        verify(users, never()).insert(any(SysUser.class));
    }

    @Test
    void bootstrapRejectsDemoPasswordAndBcryptByteOverflow() {
        var environment = environment("prod").withProperty("BOOTSTRAP_ADMIN_USERNAME", "operator");
        for (String password : new String[]{"admin123", " ".repeat(12), "密".repeat(25)}) {
            environment.setProperty("BOOTSTRAP_ADMIN_PASSWORD", password);
            assertThrows(IllegalStateException.class,
                    () -> new DataInitializer(users, encoder, environment).run());
        }
        verify(users, never()).insert(any(SysUser.class));
    }

    @Test
    void productionCreatesOnlyTheExplicitEnabledAdminWithBcrypt() {
        var environment = environment("prod")
                .withProperty("BOOTSTRAP_ADMIN_USERNAME", "operator")
                .withProperty("BOOTSTRAP_ADMIN_PASSWORD", "isolated-bootstrap-passphrase");
        new DataInitializer(users, encoder, environment).run();
        var captured = ArgumentCaptor.forClass(SysUser.class);
        verify(users).insert(captured.capture());
        SysUser admin = captured.getValue();
        assertEquals("operator", admin.getUsername());
        assertEquals(1, admin.getRole());
        assertEquals(1, admin.getStatus());
        assertTrue(encoder.matches("isolated-bootstrap-passphrase", admin.getPassword()));
    }

    @Test
    void existingProductionDatabaseDoesNotResetUsersOrNeedBootstrapSecrets() {
        when(users.selectCount(null)).thenReturn(1L);
        new DataInitializer(users, encoder, environment("prod")).run();
        verify(users, never()).insert(any(SysUser.class));
    }

    @Test
    void devKeepsTheTwoDemoAccounts() {
        new DataInitializer(users, encoder, environment("dev")).run();
        var captured = ArgumentCaptor.forClass(SysUser.class);
        verify(users, times(2)).insert(captured.capture());
        var accounts = captured.getAllValues();
        assertEquals("admin", accounts.get(0).getUsername());
        assertEquals("student", accounts.get(1).getUsername());
        assertTrue(encoder.matches("admin123", accounts.get(0).getPassword()));
        assertEquals(1, accounts.get(0).getStatus());
        assertEquals(1, accounts.get(1).getStatus());
    }

    @Test
    void prodNeverFallsBackToDemoWhenDevIsAlsoActive() {
        var environment = environment("prod", "dev");
        assertThrows(IllegalStateException.class,
                () -> new DataInitializer(users, encoder, environment).run());
        verify(users, never()).insert(any(SysUser.class));
    }

    private static MockEnvironment environment(String... profiles) {
        var environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        return environment;
    }
}
