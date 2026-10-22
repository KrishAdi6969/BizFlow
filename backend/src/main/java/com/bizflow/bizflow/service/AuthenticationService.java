package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.EmailAndPasswordSignUp;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthenticationService implements UserDetailsService {
    private AuthRepository authRepository;
    private StaffRepository staffRepository;
    private BusinessRepository businessRepository;
    private PasswordEncoder passwordEncoder;

    @Autowired
    public AuthenticationService(AuthRepository authRepository, StaffRepository staffRepository,
                                 BusinessRepository businessRepository, PasswordEncoder passwordEncoder) {
        this.authRepository = authRepository;
        this.staffRepository = staffRepository;
        this.businessRepository = businessRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public UserDetails loadUserByUsername(@NonNull String username) throws UsernameNotFoundException {
        User bizFlowUser = findActiveUserByEmail(username);
        return org.springframework.security.core.userdetails.User
                .builder()
                .username(bizFlowUser.getEmail())
                .password(bizFlowUser.getPassword())
                .accountLocked(bizFlowUser.getAccountLocked())
                .disabled(!bizFlowUser.getEnabled())
                .accountExpired(!bizFlowUser.getEnabled())
                .build();
    }

    @Transactional
    public void createUser(EmailAndPasswordSignUp userSignUp) {
        try {
            User user = User.builder()
                    .email(userSignUp.email())
                    .password(passwordEncoder.encode(userSignUp.password()))
                    .accountLocked(false)
                    .enabled(true)
                    .build();
            user = authRepository.save(user);

            Business business = saveBusiness();
            saveStaff(userSignUp.firstName(), userSignUp.lastName(), user.getId(), business.getId());
        }catch (Exception e) {
            log.debug("{}: {}", Instant.now(), e.getMessage());
            throw e;
        }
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

    private User findActiveUserByEmail(String email) {
        return authRepository.findUserByEmailAndEnabled(email, Boolean.TRUE)
                .orElseThrow(()->new UsernameNotFoundException(
                        String.format("No active user with email: %s was found", email)));
    }
}
