package com.bizflow.bizflow.service;

import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;

public class GoogleIdTokenVerifier {

    public GoogleIdTokenVerifier(JwtDecoder decoder, List<String> clientIds) {
    }

    public GoogleUser verify(String idToken) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
