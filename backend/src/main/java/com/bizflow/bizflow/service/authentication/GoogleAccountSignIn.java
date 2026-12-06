package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import com.bizflow.bizflow.integration.google.GoogleUser;
import com.bizflow.bizflow.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;

/** Resolves the verified Google identity and issues BizFlow tokens in the caller's transaction. */
@Component
@RequiredArgsConstructor
class GoogleAccountSignIn {

    private static final int STAFF_NAME_MAX_LENGTH = 100;
    private static final String GMAIL_SUFFIX = "@gmail.com";

    private final AuthRepository authRepository;
    private final AuthenticationService authenticationService;
    private final AuthorizationService authorizationService;

    AuthTokenResponse signIn(GoogleUser googleUser) {
        var linkedAccount = authRepository.findByGoogleSub(googleUser.sub());
        var matchingAccount = linkedAccount.or(() -> linkMatchingEmail(googleUser));
        User user = matchingAccount.orElseGet(() -> register(googleUser));
        ensureCanSignIn(user);
        return authorizationService.issueTokens(user.getEmail(), RoleService.roleNames(user));
    }

    private Optional<User> linkMatchingEmail(GoogleUser googleUser) {
        var existing = authRepository.findByEmailIgnoreCase(googleUser.email());
        return existing.map(user -> link(user, googleUser));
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
        String email = googleUser.email();
        User user = User.builder().email(email).googleSub(googleUser.sub()).enabled(true).accountLocked(false).build();
        String firstName = googleUser.givenName();
        if (isBlank(firstName)) {
            firstName = email.substring(0, email.indexOf('@'));
        }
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
