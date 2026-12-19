package com.mold.config;

import com.mold.controller.ProcessController;
import com.mold.entity.User;
import com.mold.repository.UserRepository;
import com.mold.security.JwtUtil;
import com.mold.service.ProcessService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProcessController.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {
    @Autowired
    private MockMvc mvc;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private UserRepository users;

    @MockBean
    private ProcessService processes;

    private void authenticate(User.UserRole role) {
        User user = new User();
        user.setUsername("tester");
        user.setRole(role);
        when(jwtUtil.extractUsername("token")).thenReturn("tester");
        when(jwtUtil.isTokenValid("token", "tester")).thenReturn(true);
        when(users.findByUsername("tester")).thenReturn(Optional.of(user));
    }

    @Test
    void anonymousCannotReadSchedule() throws Exception {
        mvc.perform(get("/processes/schedule")).andExpect(status().isUnauthorized());
    }

    @Test
    void operatorCanReportButCannotChangeScheduleOrDelete() throws Exception {
        authenticate(User.UserRole.OPERATOR);
        mvc.perform(post("/processes/1/start").header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
        mvc.perform(put("/processes/schedule").header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/processes/1").header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(403));
        mvc.perform(delete("/processes/1").header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden());
        verify(processes).startProcess(1L);
        verifyNoMoreInteractions(processes);
    }

    @Test
    void adminCanDelete() throws Exception {
        authenticate(User.UserRole.ADMIN);
        mvc.perform(delete("/processes/1").header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
        verify(processes).deleteProcess(1L);
    }
}
