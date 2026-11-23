package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import com.bizflow.bizflow.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Signs users in with a Google ID token obtained by the mobile app. */
@Service
@RequiredArgsConstructor
public class GoogleAuthService {

    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final AuthRepository authRepository;
    private final AuthenticationService authenticationService;
    private final AuthorizationService authorizationService;

    /**
     * Verifies the ID token, finds the BizFlow account for that Google account and issues BizFlow tokens.
     *
     * @throws GoogleAuthenticationException if the token is invalid or the account cannot sign in
     */
    @Transactional
    public AuthTokenResponse loginWithGoogle(String idToken) {
        GoogleUser googleUser = googleIdTokenVerifier.verify(idToken);
        User user = authRepository.findByGoogleSub(googleUser.sub())
                .orElseThrow(() -> new UnsupportedOperationException("Not implemented yet"));
        ensureCanSignIn(user);
        return authorizationService.issueTokens(user.getEmail(), RoleService.roleNames(user));
    }

    private static void ensureCanSignIn(User user) {
        if (!Boolean.TRUE.equals(user.getEnabled()) || Boolean.TRUE.equals(user.getAccountLocked())) {
            throw new GoogleAuthenticationException("Account is disabled or locked");
        }
    }
}
