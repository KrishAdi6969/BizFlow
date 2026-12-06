package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.dto.EmailAndPasswordSignUp;
import com.bizflow.bizflow.dto.SignUpResponse;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthenticationService implements UserDetailsService {
    // Deliberately vague so the response does not echo back or confirm account details.
    static final String DUPLICATE_ACCOUNT_MESSAGE = "An account with these details already exists";

    private AuthRepository authRepository;
    private BusinessRegistration businessRegistration;
    private PasswordEncoder passwordEncoder;
    private RoleService roleService;

    @Autowired
    public AuthenticationService(AuthRepository authRepository, BusinessRegistration businessRegistration,
                                 PasswordEncoder passwordEncoder, RoleService roleService) {
        this.authRepository = authRepository;
        this.businessRegistration = businessRegistration;
        this.passwordEncoder = passwordEncoder;
        this.roleService = roleService;
    }

    /** Loads an active user for Spring Security's login check, mapping their roles to authorities. */
    @Override
    public UserDetails loadUserByUsername(@NonNull String username) throws UsernameNotFoundException {
        User bizFlowUser = findActiveUserByEmail(username);
        var roles = RoleService.roleNames(bizFlowUser);
        var authorities = roles.stream().map(role -> new SimpleGrantedAuthority(role.name())).toList();
        var details = org.springframework.security.core.userdetails.User.builder();
        details.username(bizFlowUser.getEmail()).password(bizFlowUser.getPassword());
        details.authorities(authorities).accountLocked(bizFlowUser.getAccountLocked());
        boolean disabled = !bizFlowUser.getEnabled();
        return details.disabled(disabled).accountExpired(disabled).build();
    }

    /**
     * Registers a user with a BCrypt-hashed password, creates their business and staff record,
     * and assigns the default {@code ROLE_BUSINESS_MANAGER} role, all in one transaction.
     *
     * @throws ResponseStatusException 409 if the email is already registered
     */
    @Transactional
    public SignUpResponse createUser(EmailAndPasswordSignUp userSignUp) {
        try {
            if (authRepository.existsByEmailIgnoreCase(userSignUp.email())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, DUPLICATE_ACCOUNT_MESSAGE);
            }

            String hash = passwordEncoder.encode(userSignUp.password());
            User user = User.builder()
                    .email(userSignUp.email())
                    .password(hash)
                    .accountLocked(false)
                    .enabled(true)
                    .build();
            user = registerUser(user, userSignUp.firstName(), userSignUp.lastName());

            return new SignUpResponse(user.getId(), user.getEmail(), RoleService.roleNames(user));
        }catch (Exception e) {
            log.debug("{}: {}", Instant.now(), e.getMessage());
            throw e;
        }
    }

    /**
     * Saves a new user, creates their business and staff record and grants the default role.
     * Shared by password sign-up and Google sign-in; must run in the caller's transaction so a failure
     * leaves no half-registered account.
     *
     * @return the saved user
     * @throws org.springframework.transaction.IllegalTransactionStateException if no transaction is active
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public User registerUser(User user, String firstName, String lastName) {
        User saved = authRepository.save(user);
        businessRegistration.createMembership(saved.getId(), firstName, lastName);
        roleService.assignDefaultRole(saved);
        return saved;
    }

    // Users created through Google sign-in have no password until they set one, so they cannot log in with one.
    private User findActiveUserByEmail(String email) {
        var activeUser = authRepository.findUserByEmailAndEnabled(email, Boolean.TRUE);
        var passwordUser = activeUser.filter(user -> user.getPassword() != null);
        if (passwordUser.isEmpty()) {
            throw new UsernameNotFoundException("No active user with email: " + email + " was found");
        }
        return passwordUser.get();
    }
}
