package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import com.bizflow.bizflow.repository.AuthRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Locale;

/** Signs users in with a Google ID token obtained by the mobile app. */
@Service
public class GoogleAuthService {

    private static final int STAFF_NAME_MAX_LENGTH = 100;
    private static final String GMAIL_SUFFIX = "@gmail.com";

    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final AuthRepository authRepository;
    private final AuthenticationService authenticationService;
    private final AuthorizationService authorizationService;
    private final TransactionTemplate transactionTemplate;

    public GoogleAuthService(GoogleIdTokenVerifier googleIdTokenVerifier, AuthRepository authRepository,
                             AuthenticationService authenticationService, AuthorizationService authorizationService,
                             PlatformTransactionManager transactionManager) {
        this.googleIdTokenVerifier = googleIdTokenVerifier;
        this.authRepository = authRepository;
        this.authenticationService = authenticationService;
        this.authorizationService = authorizationService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * Verifies the ID token, finds the BizFlow account for that Google account and issues BizFlow tokens.
     * Verification may download Google's keys, so it runs before the transaction and holds no DB connection.
     *
     * @throws GoogleAuthenticationException if the token is invalid or the account cannot sign in
     */
    public AuthTokenResponse loginWithGoogle(String idToken) {
        GoogleUser googleUser = googleIdTokenVerifier.verify(idToken);
        try {
            return signInTransactionally(googleUser);
        } catch (DataIntegrityViolationException concurrentSignIn) {
            // Another request created or linked this account first; a fresh attempt finds it.
            try {
                return signInTransactionally(googleUser);
            } catch (DataIntegrityViolationException e) {
                throw new GoogleAuthenticationException("Google account could not be stored", e);
            }
        }
    }

    private AuthTokenResponse signInTransactionally(GoogleUser googleUser) {
        return transactionTemplate.execute(status -> signIn(googleUser));
    }

    private AuthTokenResponse signIn(GoogleUser googleUser) {
        User user = authRepository.findByGoogleSub(googleUser.sub())
                .or(() -> authRepository.findByEmailIgnoreCase(googleUser.email())
                        .map(existing -> link(existing, googleUser)))
                .orElseGet(() -> register(googleUser));
        ensureCanSignIn(user);
        return authorizationService.issueTokens(user.getEmail(), RoleService.roleNames(user));
    }

    /*
     * The verifier only accepts verified emails. Google's email_verified is only authoritative when Google hosts
     * the mailbox (Gmail, or Google Workspace: hd claim), so only then does a matching email prove ownership of
     * the existing account. Whoever set its password may have registered someone else's email before them, so linking drops that
     * password and revokes every token issued so far; the owner can set a new password via forgot/reset.
     */
    private User link(User existing, GoogleUser googleUser) {
        if (existing.getGoogleSub() != null) {
            throw new GoogleAuthenticationException("Email is already linked to a different Google account");
        }
        if (!sameEmail(existing.getEmail(), googleUser.email())) {
            throw new GoogleAuthenticationException("Stored email matches the Google email only by collation");
        }
        if (!googleHostsMailbox(googleUser)) {
            throw new GoogleAuthenticationException("Email is neither Gmail nor Google Workspace; not linking");
        }
        ensureCanSignIn(existing);
        existing.setGoogleSub(googleUser.sub());
        existing.setPassword(null);
        existing.setTokenVersion(existing.getTokenVersion() + 1);
        return authRepository.save(existing);
    }

    // The database lookup ignores accents as well as case; only letter case may differ.
    private static boolean sameEmail(String stored, String fromGoogle) {
        return stored.toLowerCase(Locale.ROOT).equals(fromGoogle.toLowerCase(Locale.ROOT));
    }

    private static boolean googleHostsMailbox(GoogleUser googleUser) {
        return googleUser.email().toLowerCase(Locale.ROOT).endsWith(GMAIL_SUFFIX)
                || !isBlank(googleUser.hostedDomain());
    }

    // No password: the user can set one later through the forgot/reset password flow.
    private User register(GoogleUser googleUser) {
        User user = User.builder()
                .email(googleUser.email())
                .googleSub(googleUser.sub())
                .enabled(true)
                .accountLocked(false)
                .build();
        String firstName = isBlank(googleUser.givenName())
                ? googleUser.email().substring(0, googleUser.email().indexOf('@'))
                : googleUser.givenName();
        String lastName = isBlank(googleUser.familyName()) ? "" : googleUser.familyName();
        return authenticationService.registerUser(user, fitStaffName(firstName), fitStaffName(lastName));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    // staffs.first_name / last_name are VARCHAR(100)
    private static String fitStaffName(String name) {
        String trimmed = name.trim();
        return trimmed.length() <= STAFF_NAME_MAX_LENGTH ? trimmed : trimmed.substring(0, STAFF_NAME_MAX_LENGTH);
    }

    private static void ensureCanSignIn(User user) {
        if (!Boolean.TRUE.equals(user.getEnabled()) || Boolean.TRUE.equals(user.getAccountLocked())) {
            throw new GoogleAuthenticationException("Account is disabled or locked");
        }
    }
}
