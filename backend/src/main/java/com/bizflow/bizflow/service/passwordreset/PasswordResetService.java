package com.bizflow.bizflow.service.passwordreset;

import com.bizflow.bizflow.dto.ResetPasswordRequest;
import com.bizflow.bizflow.entity.auth.PasswordResetToken;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;


@Service("passwordResetServiceImpl")
public class PasswordResetService {

    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetCodes codes;
    private final PasswordResetTiming timing;

    PasswordResetService(AuthRepository authRepository, PasswordEncoder passwordEncoder,
                         PasswordResetCodes codes, PasswordResetTiming timing) {
        this.authRepository = authRepository;
        this.passwordEncoder = passwordEncoder;
        this.codes = codes;
        this.timing = timing;
    }

    @Transactional
    public void requestReset(String email) {
        Instant now = now();
        var activeUser = authRepository.findUserByEmailAndEnabled(email, true);
        activeUser.ifPresent(user -> codes.issueIfEligible(user, now, timing));
    }

    // No rollback on a rejected code, so the failed attempt recorded before throwing is kept.
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void resetPassword(ResetPasswordRequest passwordRequest) {
        Instant now = now();
        var activeUser = authRepository.findUserByEmailAndEnabled(passwordRequest.email(), true);
        User user = activeUser.orElseThrow(PasswordResetCodes::invalidOtp);
        int maxAttempts = timing.maxAttempts();
        PasswordResetToken token = codes.verify(user.getId(), passwordRequest.otp(), now, maxAttempts);

        user.setPassword(passwordEncoder.encode(passwordRequest.password()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        authRepository.save(user);

        codes.consume(user.getId(), token, now);
    }

    // Whole seconds, matching the DATETIME columns; MySQL would otherwise round fractions, possibly into the future.
    private Instant now() {
        return timing.clock().instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
