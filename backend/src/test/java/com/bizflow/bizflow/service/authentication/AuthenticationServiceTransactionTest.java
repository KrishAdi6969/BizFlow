package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Checks the transaction rules declared on {@link AuthenticationService} through a real Spring proxy,
 * with mocked repositories and an in-memory transaction manager (no database).
 */
class AuthenticationServiceTransactionTest {

    private AnnotationConfigApplicationContext context;
    private AuthenticationService authenticationService;
    private AuthRepository authRepository;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(TestConfig.class);
        authenticationService = context.getBean(AuthenticationService.class);
        authRepository = context.getBean(AuthRepository.class);
        BusinessRepository businessRepository = context.getBean(BusinessRepository.class);
        when(authRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(businessRepository.save(any(Business.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    // Saving the user, business, staff record and role separately could leave a half-registered account.
    @Test
    void registerUser_Should_Throw_When_CalledWithoutTransaction() {
        assertThatThrownBy(() -> authenticationService.registerUser(new User(), "Alice", "Smith"))
                .isInstanceOf(IllegalTransactionStateException.class);

        verifyNoInteractions(authRepository);
    }

    @Test
    void registerUser_Should_SaveUser_When_CalledInsideTransaction() {
        TransactionTemplate transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        User user = new User();

        User saved = transaction.execute(status -> authenticationService.registerUser(user, "Alice", "Smith"));

        assertThat(saved).isSameAs(user);
        verify(authRepository).save(user);
    }

    @Configuration
    @EnableTransactionManagement(proxyTargetClass = true) // like Spring Boot
    static class TestConfig {
        @Bean AuthRepository authRepository() { return mock(AuthRepository.class); }
        @Bean StaffRepository staffRepository() { return mock(StaffRepository.class); }
        @Bean BusinessRepository businessRepository() { return mock(BusinessRepository.class); }
        @Bean RoleService roleService() { return mock(RoleService.class); }

        @Bean
        AuthenticationService authenticationService(AuthRepository authRepository, StaffRepository staffRepository,
                                                    BusinessRepository businessRepository, RoleService roleService) {
            var registration = new BusinessRegistration(businessRepository, staffRepository);
            return new AuthenticationService(authRepository, registration, mock(PasswordEncoder.class), roleService);
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return new InMemoryTransactionManager();
        }
    }

    /** Knows only whether a transaction is open on the current thread; commits and rolls back nothing. */
    static class InMemoryTransactionManager extends AbstractPlatformTransactionManager {
        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected boolean isExistingTransaction(Object transaction) {
            return TransactionSynchronizationManager.isActualTransactionActive();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
        }
    }
}
