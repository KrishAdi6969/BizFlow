package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.EmailAndPasswordSignUp;
import com.bizflow.bizflow.dto.SignUpResponse;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import jakarta.transaction.Transactional;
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
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthenticationService implements UserDetailsService {
    // Deliberately vague so the response does not echo back or confirm account details.
    static final String DUPLICATE_ACCOUNT_MESSAGE = "An account with these details already exists";

    private AuthRepository authRepository;
    private StaffRepository staffRepository;
    private BusinessRepository businessRepository;
    private PasswordEncoder passwordEncoder;
    private RoleService roleService;

    @Autowired
    public AuthenticationService(AuthRepository authRepository, StaffRepository staffRepository,
                                 BusinessRepository businessRepository, PasswordEncoder passwordEncoder,
                                 RoleService roleService) {
        this.authRepository = authRepository;
        this.staffRepository = staffRepository;
        this.businessRepository = businessRepository;
        this.passwordEncoder = passwordEncoder;
        this.roleService = roleService;
    }

    /** Loads an active user for Spring Security's login check, mapping their roles to authorities. */
    @Override
    public UserDetails loadUserByUsername(@NonNull String username) throws UsernameNotFoundException {
        User bizFlowUser = findActiveUserByEmail(username);
        return org.springframework.security.core.userdetails.User
                .builder()
                .username(bizFlowUser.getEmail())
                .password(bizFlowUser.getPassword())
                .authorities(RoleService.roleNames(bizFlowUser).stream()
                        .map(role -> new SimpleGrantedAuthority(role.name())).toList())
                .accountLocked(bizFlowUser.getAccountLocked())
                .disabled(!bizFlowUser.getEnabled())
                .accountExpired(!bizFlowUser.getEnabled())
                .build();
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

            User user = User.builder()
                    .email(userSignUp.email())
                    .password(passwordEncoder.encode(userSignUp.password()))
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
    @org.springframework.transaction.annotation.Transactional(
            propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public User registerUser(User user, String firstName, String lastName) {
        User saved = authRepository.save(user);
        Business business = saveBusiness();
        saveStaff(firstName, lastName, saved.getId(), business.getId());
        roleService.assignDefaultRole(saved);
        return saved;
    }

    private Business saveBusiness() {
        Business business = Business.builder()
                .name("Business "+System.currentTimeMillis()).build();
        return businessRepository.save(business);
    }

    private void saveStaff(String firstName, String lastName, Long userId, Long businessId) {
        Staff staff = Staff.builder()
                .firstName(firstName)
                .lastName(lastName)
                .userId(userId)
                .build();
        staff.setBusinessId(businessId);
        staffRepository.save(staff);
    }

    // Users created through Google sign-in have no password until they set one, so they cannot log in with one.
    private User findActiveUserByEmail(String email) {
        return authRepository.findUserByEmailAndEnabled(email, Boolean.TRUE)
                .filter(user -> user.getPassword() != null)
                .orElseThrow(()->new UsernameNotFoundException(
                        String.format("No active user with email: %s was found", email)));
    }
}
