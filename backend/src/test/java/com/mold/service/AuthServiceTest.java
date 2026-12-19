package com.mold.service;

import com.mold.dto.AuthResponse;
import com.mold.dto.LoginRequest;
import com.mold.dto.RegisterRequest;
import com.mold.entity.User;
import com.mold.entity.User.UserRole;
import com.mold.exception.BusinessException;
import com.mold.repository.UserRepository;
import com.mold.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtUtil = new JwtUtil("MoldLeanManagementTestSecretKeyForJwtSigning2026!", 3600000L);
        authService = new AuthService(userRepository, passwordEncoder, jwtUtil);
    }

    @Test
    void register_encodesPasswordAndReturnsJwt() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("worker1");
        req.setPassword("secret123");
        req.setFullName("张工");

        when(userRepository.existsByUsername("worker1")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        AuthResponse res = authService.register(req);

        assertNotNull(res.getToken());
        assertEquals("worker1", res.getUser().getUsername());
        assertEquals(UserRole.OPERATOR, res.getUser().getRole());
        assertTrue(jwtUtil.isTokenValid(res.getToken(), "worker1"));
        assertEquals("OPERATOR", jwtUtil.extractRole(res.getToken()));
    }

    @Test
    void login_succeedsWithValidPasswordAndFailsWithWrongPassword() {
        User user = new User();
        user.setId(2L);
        user.setUsername("admin");
        user.setPassword(passwordEncoder.encode("admin123"));
        user.setFullName("系统管理员");
        user.setRole(UserRole.ADMIN);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));

        LoginRequest okReq = new LoginRequest();
        okReq.setUsername("admin");
        okReq.setPassword("admin123");

        AuthResponse okRes = authService.login(okReq);
        assertEquals("admin", okRes.getUser().getUsername());
        assertTrue(jwtUtil.isTokenValid(okRes.getToken(), "admin"));

        LoginRequest badReq = new LoginRequest();
        badReq.setUsername("admin");
        badReq.setPassword("wrong");

        assertThrows(BusinessException.class, () -> authService.login(badReq));
    }
}
