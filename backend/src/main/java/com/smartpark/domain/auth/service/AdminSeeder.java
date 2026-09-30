package com.smartpark.domain.auth.service;

import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.smartpark.domain.auth.entity.Role;
import com.smartpark.domain.auth.repository.RoleRepository;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
@org.springframework.context.annotation.Profile({"dev", "test"})
@RequiredArgsConstructor
public class AdminSeeder implements org.springframework.boot.CommandLineRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        seedUser("admin", "admin@smartpark.com", "Password123!", "ADMIN");
        seedUser("staff", "staff@smartpark.com", "Password123!", "STAFF");
        seedUser("customer", "customer@smartpark.com", "Password123!", "CUSTOMER");
        
        // Also reset zerotrust1 and admin123 if they exist
        resetPassword("admin123", "Password123!");
        resetPassword("zerotrust1", "Password123!");
    }

    private void seedUser(String username, String email, String password, String roleCode) {
        if (userRepository.findByUsername(username).isEmpty()) {
            roleRepository.findByCode(roleCode).ifPresent(role -> {
                User user = User.builder()
                        .username(username)
                        .email(email)
                        .passwordHash(passwordEncoder.encode(password))
                        .status(User.UserStatus.ACTIVE)
                        .roles(java.util.Set.of(role))
                        .build();
                userRepository.save(user);
                System.out.println(">>> SEEDED TEST ACCOUNT: " + username + " (Role: " + roleCode + ") <<<");
            });
        } else {
            resetPassword(username, password);
        }
    }

    private void resetPassword(String username, String password) {
        userRepository.findByUsername(username).ifPresent(user -> {
            user.setPasswordHash(passwordEncoder.encode(password));
            userRepository.save(user);
            System.out.println(">>> PASSWORD RESET FOR: " + username + " <<<");
        });
    }
}
