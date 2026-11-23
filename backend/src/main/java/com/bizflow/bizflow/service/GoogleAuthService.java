package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GoogleAuthService {

    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final AuthRepository authRepository;
    private final AuthenticationService authenticationService;
    private final AuthorizationService authorizationService;

    public AuthTokenResponse loginWithGoogle(String idToken) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
