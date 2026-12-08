package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.LoginRequest;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.model.User;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.security.JwtService;
import com.vidzai.procurement.service.AuditService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

/** POST /api/auth/login -> returns {token, user}. The screen sends the token with every later request. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;
    private final AuditService audit;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwtService, AuditService audit) {
        this.users = users;
        this.encoder = encoder;
        this.jwtService = jwtService;
        this.audit = audit;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest req) {
        User user = users.findByEmail(req.getEmail())
                .filter(u -> encoder.matches(req.getPassword(), u.getPassword()))
                .orElseThrow(() -> new BadRequestException("Wrong email or password"));
        audit.logAs(user, "LOGIN", user.getEmail());
        return Map.of("token", jwtService.createToken(user), "user", user);
    }
}
