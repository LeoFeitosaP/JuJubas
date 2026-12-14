package com.br.lfp.jujubas.auth.controller;

import com.br.lfp.jujubas.auth.dto.AuthResponse;
import com.br.lfp.jujubas.auth.dto.LoginRequest;
import com.br.lfp.jujubas.auth.dto.RegisterRequest;
import com.br.lfp.jujubas.auth.dto.UsuarioProfileResponse;
import com.br.lfp.jujubas.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints públicos de autenticação stateless, cadastro controlado e consulta do perfil autenticado.
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UsuarioProfileResponse> getCurrentProfile() {
        return ResponseEntity.ok(authService.getCurrentProfile());
    }
}
