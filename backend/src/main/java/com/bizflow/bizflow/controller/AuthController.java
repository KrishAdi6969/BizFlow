package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.EmailAndPasswordSignUp;
import com.bizflow.bizflow.service.AuthenticationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
    private AuthenticationService authenticationService;

    @Autowired
    public AuthController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @PostMapping("/signup")
    public void basicSignUp(@Valid @RequestBody EmailAndPasswordSignUp userSignUp) {
        authenticationService.createUser(userSignUp);
    }

}
