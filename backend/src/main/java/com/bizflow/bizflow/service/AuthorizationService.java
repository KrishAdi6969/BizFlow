package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.EmailAndPasswordLogin;
import com.bizflow.bizflow.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthorizationService {

    private AuthenticationManager authenticationManager;
    private JwtService jwtService;
    private AuthRepository authRepository;


    @Autowired
    public AuthorizationService(AuthenticationManager authenticationManager, JwtService jwtService,
                                AuthRepository authRepository) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.authRepository = authRepository;
    }

    public String login(EmailAndPasswordLogin userLogin) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(userLogin.email(), userLogin.password()));
        Long businessId = authRepository.findBusinessIdByUserEmail(auth.getName());
        if (!auth.isAuthenticated()) {
            throw new InternalAuthenticationServiceException("Authentication failed");
        }
        return jwtService.generateToken(auth.getName(), businessId);
    }
}
