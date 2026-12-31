package com.acme.workreport.web;

import com.acme.workreport.dto.ChangePasswordRequest;
import com.acme.workreport.dto.LoginRequest;
import com.acme.workreport.dto.LoginResponse;
import com.acme.workreport.dto.MeResponse;
import com.acme.workreport.security.CurrentUserService;
import com.acme.workreport.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final CurrentUserService currentUser;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public MeResponse me(Authentication auth) {
        return authService.me(currentUser.account(auth));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(Authentication auth, @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(currentUser.account(auth), request);
        return ResponseEntity.noContent().build();
    }
}
