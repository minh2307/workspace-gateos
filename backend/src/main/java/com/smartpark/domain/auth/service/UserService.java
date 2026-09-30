package com.smartpark.domain.auth.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.auth.dto.AuthDto;
import com.smartpark.domain.auth.entity.Role;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.RoleRepository;
import com.smartpark.domain.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public Page<AuthDto.UserResponse> findAll(Pageable pageable) {
        return userRepository.findAll(pageable).map(this::mapToResponse);
    }

    @Transactional
    public AuthDto.UserResponse createStaff(AuthDto.RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException("ERR-USR-001", "Username already exists");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("ERR-USR-002", "Email already exists");
        }

        Role staffRole = roleRepository.findByCode("STAFF")
                .orElseThrow(() -> new ResourceNotFoundException("Role", "STAFF"));

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .status(User.UserStatus.ACTIVE)
                .roles(java.util.Set.of(staffRole))
                .build();

        return mapToResponse(userRepository.save(user));
    }

    @Transactional
    public AuthDto.UserResponse updateUserStatus(Long id, User.UserStatus status) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));
        user.setStatus(status);
        if (status == User.UserStatus.ACTIVE) {
            user.setLockedUntil(null);
            user.setFailedLoginAttempts(0);
        }
        return mapToResponse(userRepository.save(user));
    }

    private AuthDto.UserResponse mapToResponse(User user) {
        AuthDto.UserResponse response = new AuthDto.UserResponse();
        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setEmail(user.getEmail());
        response.setStatus(user.getStatus().name());
        
        if (user.getRoles() != null) {
            response.setRoles(user.getRoles().stream().map(r -> {
                AuthDto.RoleDto dto = new AuthDto.RoleDto();
                dto.setId(r.getId());
                dto.setCode(r.getCode());
                dto.setName(r.getName());
                return dto;
            }).collect(Collectors.toList()));
        }
        
        return response;
    }
}
