package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.dto.EmailAndPasswordLogin;
import com.bizflow.bizflow.enums.RoleName;
import com.bizflow.bizflow.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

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

    /**
     * Verifies the credentials and issues an access token (with the user's roles) and a refresh token,
     * both stamped with the user's current token version so a later password reset revokes them.
     * Wrong email/password surfaces as {@code BadCredentialsException}, which is mapped to a generic 401.
     */
    public AuthTokenResponse login(EmailAndPasswordLogin userLogin) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(userLogin.email(), userLogin.password()));
        if (!auth.isAuthenticated()) {
            throw new InternalAuthenticationServiceException("Authentication failed");
        }
        return issueTokens(auth.getName(), toRoleNames(auth));
    }

    /**
     * Issues tokens for a user whose identity has already been proven (password login or Google sign-in).
     *
     * @throws InternalAuthenticationServiceException if the user is no longer active
     */
    public AuthTokenResponse issueTokens(String email, Set<RoleName> roles) {
        int tokenVersion = authRepository.findTokenVersionByEmail(email)
                .orElseThrow(() -> new InternalAuthenticationServiceException("Authentication failed"));
        Long businessId = authRepository.findBusinessIdByUserEmail(email);
        return new AuthTokenResponse(
                jwtService.generateAccessToken(email, businessId, roles.stream().map(Enum::name).toList(), tokenVersion),
                jwtService.generateRefreshToken(email, businessId, tokenVersion),
                "Bearer",
                jwtService.getAccessTokenTtl().toSeconds(),
                businessId,
                roles);
    }

    // Keeps only authorities that are known roles, ignoring any others Spring may add.
    private static Set<RoleName> toRoleNames(Authentication auth) {
        Set<String> known = Arrays.stream(RoleName.values()).map(Enum::name).collect(Collectors.toSet());
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(known::contains)
                .map(RoleName::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(RoleName.class)));
    }
}
