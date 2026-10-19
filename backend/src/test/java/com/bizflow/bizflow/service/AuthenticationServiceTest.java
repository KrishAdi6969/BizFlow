package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.EmailAndPasswordSignUp;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    private static final String EMAIL = "alice@bizflow.com";
    private static final String RAW_PASSWORD = "Passw0rd!";
    private static final String HASHED_PASSWORD = "$2a$10$PFeSO0ie9eh/dZNH/KuRP.xMYosylNndw4isvP3NoO2oTInu3eLDW";
    private static final Long USER_ID = 10L;
    private static final Long BUSINESS_ID = 20L;

    @Mock private AuthRepository authRepository;
    @Mock private StaffRepository staffRepository;
    @Mock private BusinessRepository businessRepository;
    @Spy private BCryptPasswordEncoder passwordEncoder;

    // Fake "saved" entities returned by the mocked repositories (they only need to give back an id)
    @Mock private User savedUser;
    @Mock private Business savedBusiness;
    @Mock private Staff savedStaff;

    private AuthenticationService service;

    @BeforeEach
    void setUp() {
        service = new AuthenticationService(
                authRepository, staffRepository, businessRepository, passwordEncoder);
    }

    // ------------------------------------------------------------------
    // loadUserByUsername
    // ------------------------------------------------------------------

    @Test
    void loadUserByUsername_Should_Pass_When_ActiveUserExists() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, Boolean.TRUE))
                .thenReturn(Optional.of(user(true, false)));

        UserDetails details = service.loadUserByUsername(EMAIL);

        assertThat(details.getUsername()).isEqualTo(EMAIL);
        assertThat(details.getPassword()).isEqualTo(HASHED_PASSWORD);
        assertThat(details.isEnabled()).isTrue();
        assertThat(details.isAccountNonExpired()).isTrue();
        assertThat(details.isAccountNonLocked()).isTrue();
        assertThat(details.isCredentialsNonExpired()).isTrue();
        assertThat(details.getAuthorities()).isEmpty(); // no roles are mapped yet
        verify(authRepository).findUserByEmailAndEnabled(EMAIL, Boolean.TRUE);
    }

    @Test
    void loadUserByUsername_Should_Fail_When_AccountIsLocked() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, Boolean.TRUE))
                .thenReturn(Optional.of(user(true, true)));

        UserDetails details = service.loadUserByUsername(EMAIL);

        assertThat(details.isAccountNonLocked()).isFalse();
    }

    @Test
    void loadUserByUsername_Should_Throw_Error_When_NoActiveUserExists() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, Boolean.TRUE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername(EMAIL))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining(EMAIL);
    }

    // ------------------------------------------------------------------
    // createUser
    // ------------------------------------------------------------------

    @Test
    void createUser_Should_Pass_When_UserIsSavedWithEncodedPassword() {
        stubSuccessfulSaves();

        service.createUser(signUp());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(authRepository).save(captor.capture());

        User saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo(EMAIL);
        assertThat(saved.getPassword()).isEqualTo(HASHED_PASSWORD).isNotEqualTo(RAW_PASSWORD);
        assertThat(saved.getEnabled()).isTrue();
        assertThat(saved.getAccountLocked()).isFalse();
    }

    @Test
    void successful_CreateUser_Should_Create_BusinessWithGeneratedName() {
        stubSuccessfulSaves();

        service.createUser(signUp());

        ArgumentCaptor<Business> captor = ArgumentCaptor.forClass(Business.class);
        verify(businessRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).startsWith("Business ");
    }

    @Test
    void successful_CreateUser_Should_LinkStaffToUserAndBusiness() {
        stubSuccessfulSaves();

        service.createUser(signUp());

        ArgumentCaptor<Staff> captor = ArgumentCaptor.forClass(Staff.class);
        verify(staffRepository).save(captor.capture());
        Staff staff = captor.getValue();
        assertThat(staff.getFirstName()).isEqualTo("Alice");
        assertThat(staff.getLastName()).isEqualTo("Smith");
        assertThat(staff.getUserId()).isEqualTo(USER_ID);
        assertThat(staff.getBusinessId()).isEqualTo(BUSINESS_ID);
    }

    @Test
    void createUser_Should_Throw_Error_When_UserCannotBeSaved() {
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASHED_PASSWORD);
        when(authRepository.save(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate email"));

        assertThatThrownBy(() -> service.createUser(signUp()))
                .isInstanceOf(DataIntegrityViolationException.class);

        verifyNoInteractions(businessRepository, staffRepository);
    }

    @Test
    void createUser_Should_Throw_Error_When_BusinessCannotBeSaved() {
//        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASHED_PASSWORD);
        when(authRepository.save(any(User.class))).thenReturn(savedUser);
        when(businessRepository.save(any(Business.class)))
                .thenThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> service.createUser(signUp()))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(staffRepository);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private void stubSuccessfulSaves() {
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASHED_PASSWORD);
        when(authRepository.save(any(User.class))).thenReturn(savedUser);
        when(savedUser.getId()).thenReturn(USER_ID);
        when(businessRepository.save(any(Business.class))).thenReturn(savedBusiness);
        when(savedBusiness.getId()).thenReturn(BUSINESS_ID);
        when(staffRepository.save(any(Staff.class))).thenReturn(savedStaff);
    }

    private static User user(boolean enabled, boolean locked) {
        return User.builder()
                .email(EMAIL)
                .password(HASHED_PASSWORD)
                .enabled(enabled)
                .accountLocked(locked)
                .build();
    }

    private static EmailAndPasswordSignUp signUp() {
        return new EmailAndPasswordSignUp("Alice", "Smith", EMAIL, RAW_PASSWORD, RAW_PASSWORD);
    }

}