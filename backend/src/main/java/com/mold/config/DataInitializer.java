package com.mold.config;

import com.mold.entity.User;
import com.mold.entity.User.UserRole;
import com.mold.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        seedUser("admin", "admin123", "系统管理员", UserRole.ADMIN);
        seedUser("operator", "operator123", "车间操作员", UserRole.OPERATOR);
    }

    private void seedUser(String username, String rawPassword, String fullName, UserRole role) {
        if (!userRepository.existsByUsername(username)) {
            User user = new User();
            user.setUsername(username);
            user.setPassword(passwordEncoder.encode(rawPassword));
            user.setFullName(fullName);
            user.setRole(role);
            userRepository.save(user);
            log.info("Initialized default user: {} ({})", username, role);
        }
    }
}
