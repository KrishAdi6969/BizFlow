package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.EmailAndPasswordLogin;
import com.bizflow.bizflow.dto.EmailAndPasswordSignUp;
import com.bizflow.bizflow.service.AuthenticationService;
import com.bizflow.bizflow.service.AuthorizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private AuthenticationService authenticationService;
    private AuthorizationService authorizationService;

    @Autowired
    public AuthController(AuthenticationService authenticationService,
                          AuthorizationService authorizationService) {
        this.authenticationService = authenticationService;
        this.authorizationService = authorizationService;
    }

    @PostMapping("/signup")
    public void basicSignUp(@Valid @RequestBody EmailAndPasswordSignUp userSignUp) {
        authenticationService.createUser(userSignUp);
    }

    @PostMapping("/login")
    public String login(@Valid @RequestBody EmailAndPasswordLogin userLogin) {
        return authorizationService.login(userLogin);
    }
}
