package com.chiaramadera.manoamano.controller;

import com.chiaramadera.manoamano.dto.LoginRequest;
import com.chiaramadera.manoamano.dto.LoginResponse;
import com.chiaramadera.manoamano.dto.RegistroRequest;
import com.chiaramadera.manoamano.dto.UsuarioResponse;
import com.chiaramadera.manoamano.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse registrar(@Valid @RequestBody RegistroRequest pedido) {
        return authService.registrar(pedido);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest pedido) {
        return authService.login(pedido);
    }
}
