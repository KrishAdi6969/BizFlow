package com.bizflow.bizflow.service.authentication;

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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.bizflow.bizflow.dto.SignUpResponse;
import com.bizflow.bizflow.entity.auth.Role;
import com.bizflow.bizflow.enums.RoleName;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import java.util.Set;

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
    private static final EmailAndPasswordSignUp signUp = new EmailAndPasswordSignUp(
            "Alice", "Smith", EMAIL, RAW_PASSWORD, RAW_PASSWORD);

    @Mock private AuthRepository authRepository;
    @Mock private StaffRepository staffRepository;
    @Mock private BusinessRepository businessRepository;
    @Spy private BCryptPasswordEncoder passwordEncoder;
    @Mock private RoleService roleService;

    // Fake "saved" entities returned by the mocked repositories (they only need to give back an id)
    @Mock private User savedUser;
    @Mock private Business savedBusiness;
    @Mock private Staff savedStaff;

    private AuthenticationService service;

    @BeforeEach
    void setUp() {
        var registration = new BusinessRegistration(businessRepository, staffRepository);
        service = new AuthenticationService(authRepository, registration, passwordEncoder, roleService);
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
        assertThat(details.getAuthorities()).isEmpty(); // this user has no roles
        verify(authRepository).findUserByEmailAndEnabled(EMAIL, Boolean.TRUE);
    }

    @Test
    void loadUserByUsername_Should_MapRolesToAuthorities() {
        User user = user(true, false);
        user.setRoles(Set.of(new Role(1L, RoleName.ROLE_BUSINESS_MANAGER)));
        when(authRepository.findUserByEmailAndEnabled(EMAIL, Boolean.TRUE)).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername(EMAIL);

        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_BUSINESS_MANAGER");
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

    @Test
    void loadUserByUsername_Should_Throw_UsernameNotFound_When_UserHasNoPassword() {
        // Accounts created through Google sign-in have no password until they set one via password reset
        User googleOnly = user(true, false);
        googleOnly.setPassword(null);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, Boolean.TRUE)).thenReturn(Optional.of(googleOnly));

        assertThatThrownBy(() -> service.loadUserByUsername(EMAIL))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    // ------------------------------------------------------------------
    // createUser
    // ------------------------------------------------------------------

    @Test
    void createUser_Should_Pass_When_UserIsSavedWithEncodedPassword() {
        stubSuccessfulSaves();

        service.createUser(signUp);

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

        service.createUser(signUp);

        ArgumentCaptor<Business> captor = ArgumentCaptor.forClass(Business.class);
        verify(businessRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).startsWith("Business ");
    }

    @Test
    void successful_CreateUser_Should_LinkStaffToUserAndBusiness() {
        stubSuccessfulSaves();

        service.createUser(signUp);

        ArgumentCaptor<Staff> captor = ArgumentCaptor.forClass(Staff.class);
        verify(staffRepository).save(captor.capture());
        Staff staff = captor.getValue();
        assertThat(staff.getFirstName()).isEqualTo("Alice");
        assertThat(staff.getLastName()).isEqualTo("Smith");
        assertThat(staff.getUserId()).isEqualTo(USER_ID);
        assertThat(staff.getBusinessId()).isEqualTo(BUSINESS_ID);
    }

    @Test
    void createUser_Should_AssignDefaultRole_And_ReturnCreatedUser() {
        stubSuccessfulSaves();
        when(savedUser.getEmail()).thenReturn(EMAIL);

        SignUpResponse response = service.createUser(signUp);

        verify(roleService).assignDefaultRole(savedUser);
        assertThat(response.id()).isEqualTo(USER_ID);
        assertThat(response.email()).isEqualTo(EMAIL);
    }

    @Test
    void createUser_Should_Throw_409_When_EmailAlreadyRegistered() {
        when(authRepository.existsByEmailIgnoreCase(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> service.createUser(signUp))
                .isInstanceOfSatisfying(ResponseStatusException.class, ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getReason()).doesNotContain(EMAIL); // no account details leaked
                });

        verify(authRepository, never()).save(any());
        verifyNoInteractions(businessRepository, staffRepository, roleService);
    }

    @Test
    void createUser_Should_StoreSaltedHash_NotRawPassword() {
        // Real BCrypt (no stub): same password hashed twice gives different hashes because of the random salt.
        when(authRepository.save(any(User.class))).thenReturn(savedUser);
        when(businessRepository.save(any(Business.class))).thenReturn(savedBusiness);

        service.createUser(signUp);
        service.createUser(signUp);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(authRepository, times(2)).save(captor.capture());
        String firstHash = captor.getAllValues().get(0).getPassword();
        String secondHash = captor.getAllValues().get(1).getPassword();

        assertThat(firstHash).isNotEqualTo(RAW_PASSWORD).startsWith("$2");
        assertThat(firstHash).isNotEqualTo(secondHash);
        assertThat(passwordEncoder.matches(RAW_PASSWORD, firstHash)).isTrue();
        assertThat(passwordEncoder.matches(RAW_PASSWORD, secondHash)).isTrue();
    }

    @Test
    void createUser_Should_Throw_Error_When_UserCannotBeSaved() {
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASHED_PASSWORD);
        when(authRepository.save(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate email"));

        assertThatThrownBy(() -> service.createUser(signUp))
                .isInstanceOf(DataIntegrityViolationException.class);

        verifyNoInteractions(businessRepository, staffRepository, roleService);
    }

    @Test
    void createUser_Should_Throw_Error_When_BusinessCannotBeSaved() {
        when(authRepository.save(any(User.class))).thenReturn(savedUser);
        when(businessRepository.save(any(Business.class)))
                .thenThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> service.createUser(signUp))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(staffRepository, roleService);
    }

    // ------------------------------------------------------------------
    // registerUser
    // ------------------------------------------------------------------

    @Test
    void registerUser_Should_SaveUserWithBusinessStaffAndDefaultRole() {
        User newUser = User.builder().email(EMAIL).googleSub("google-sub").enabled(true).accountLocked(false).build();
        when(authRepository.save(newUser)).thenReturn(savedUser);
        when(savedUser.getId()).thenReturn(USER_ID);
        when(businessRepository.save(any(Business.class))).thenReturn(savedBusiness);
        when(savedBusiness.getId()).thenReturn(BUSINESS_ID);

        User registered = service.registerUser(newUser, "Alice", "Smith");

        assertThat(registered).isSameAs(savedUser);
        ArgumentCaptor<Staff> staff = ArgumentCaptor.forClass(Staff.class);
        verify(staffRepository).save(staff.capture());
        assertThat(staff.getValue().getFirstName()).isEqualTo("Alice");
        assertThat(staff.getValue().getLastName()).isEqualTo("Smith");
        assertThat(staff.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(staff.getValue().getBusinessId()).isEqualTo(BUSINESS_ID);
        verify(roleService).assignDefaultRole(savedUser);
        verifyNoInteractions(passwordEncoder);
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
}