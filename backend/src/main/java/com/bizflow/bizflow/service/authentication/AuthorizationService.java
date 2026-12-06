package com.bizflow.bizflow.service.authentication;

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

import java.util.EnumSet;
import java.util.Set;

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
        var credentials = new UsernamePasswordAuthenticationToken(userLogin.email(), userLogin.password());
        Authentication auth = authenticationManager.authenticate(credentials);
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
        var version = authRepository.findTokenVersionByEmail(email);
        int tokenVersion = version.orElseThrow(() -> new InternalAuthenticationServiceException("Authentication failed"));
        Long businessId = authRepository.findBusinessIdByUserEmail(email);
        var roleClaims = roles.stream().map(Enum::name).toList();
        String accessToken = jwtService.generateAccessToken(email, businessId, roleClaims, tokenVersion);
        String refreshToken = jwtService.generateRefreshToken(email, businessId, tokenVersion);
        long expiresIn = jwtService.getAccessTokenTtl().toSeconds();
        return new AuthTokenResponse(accessToken, refreshToken, "Bearer", expiresIn, businessId, roles);
    }

    // Keeps only authorities that are known roles, ignoring any others Spring may add.
    private static Set<RoleName> toRoleNames(Authentication auth) {
        EnumSet<RoleName> roles = EnumSet.noneOf(RoleName.class);
        for (GrantedAuthority authority : auth.getAuthorities()) {
            RoleName role = RoleName.fromAuthority(authority.getAuthority());
            if (role != null) {
                roles.add(role);
            }
        }
        return roles;
    }
}
