package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.integration.google.GoogleIdTokenVerifier;
import com.bizflow.bizflow.integration.google.GoogleUser;
import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Signs users in with a Google ID token obtained by the mobile app. */
@Service
public class GoogleAuthService {

    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final GoogleAccountSignIn accountSignIn;
    private final TransactionTemplate transactionTemplate;

    GoogleAuthService(GoogleIdTokenVerifier googleIdTokenVerifier, GoogleAccountSignIn accountSignIn,
                      PlatformTransactionManager transactionManager) {
        this.googleIdTokenVerifier = googleIdTokenVerifier;
        this.accountSignIn = accountSignIn;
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
        return transactionTemplate.execute(status -> accountSignIn.signIn(googleUser));
    }
}
