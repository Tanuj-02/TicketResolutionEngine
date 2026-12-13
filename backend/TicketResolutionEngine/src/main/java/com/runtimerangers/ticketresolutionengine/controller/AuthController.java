package com.runtimerangers.ticketresolutionengine.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;


import com.runtimerangers.ticketresolutionengine.dto.request.LoginRequestDto;
import com.runtimerangers.ticketresolutionengine.dto.request.RegisterRequestDto;
import com.runtimerangers.ticketresolutionengine.dto.response.LoginResponseDto;
import com.runtimerangers.ticketresolutionengine.dto.response.RegisterResponseDto;
import com.runtimerangers.ticketresolutionengine.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Authentication")
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    public AuthController(AuthService authService){
        this.authService=authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in and obtain a JWT access token")
    public ResponseEntity<LoginResponseDto> login(
            @Valid @RequestBody LoginRequestDto request){
        LoginResponseDto response = authService.login(request);
        return  ResponseEntity.ok(response);
    }
    @PostMapping("/register")
    @Operation(summary = "Register a USER account")
    public ResponseEntity<RegisterResponseDto> register(
            @Valid @RequestBody RegisterRequestDto request) {

        RegisterResponseDto response = authService.register(request);

        return ResponseEntity.ok(response);
    }
}
