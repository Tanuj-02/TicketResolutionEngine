package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.config.CustomUserDetails;
import com.runtimerangers.ticketresolutionengine.dto.request.LoginRequestDto;
import com.runtimerangers.ticketresolutionengine.dto.request.RegisterRequestDto;
import com.runtimerangers.ticketresolutionengine.dto.response.LoginResponseDto;
import com.runtimerangers.ticketresolutionengine.dto.response.RegisterResponseDto;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.exception.DuplicateResourceException;
import com.runtimerangers.ticketresolutionengine.exception.ResourceNotFoundException;
import com.runtimerangers.ticketresolutionengine.filters.JwtService;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Transactional
    public RegisterResponseDto register(RegisterRequestDto request) {
        String email = request.getEmail().trim().toLowerCase();
        String username = request.getUsername().trim();

        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account with this email already exists");
        }
        if (userRepository.existsByUsername(username)) {
            throw new DuplicateResourceException("Username is already taken");
        }

        User user = User.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER)
                .enabled(true)
                .build();

        User saved = userRepository.save(user);

        return RegisterResponseDto.builder()
                .message("User registered successfully")
                .userId(saved.getId())
                .username(saved.getUsername())
                .email(saved.getEmail())
                .role(saved.getRole().name())
                .build();
    }

    public LoginResponseDto login(LoginRequestDto request) {
        String email = request.getEmail().trim().toLowerCase();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.getPassword())
        );

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        String token = jwtService.generateToken(userDetails);

        return LoginResponseDto.builder()
                .message("Login successful")
                .accessToken(token)
                .tokenType("Bearer")
                .expiresIn(jwtService.getExpirationSeconds())
                .userId(userDetails.getId())
                .username(userDetails.getDisplayUsername())
                .email(userDetails.getEmail())
                .role(userDetails.getRole().name())
                .build();
    }

    @Transactional(readOnly = true)
    public RegisterResponseDto getCurrentUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
        return RegisterResponseDto.builder()
                .message("Authenticated user")
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole().name())
                .build();
    }
}
