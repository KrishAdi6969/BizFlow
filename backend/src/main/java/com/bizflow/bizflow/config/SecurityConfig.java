package com.bizflow.bizflow.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_AUTH_POSTS = {"/api/v1/auth/signup", "/api/v1/auth/login", "/api/v1/auth/google",
                "/api/v1/auth/password/forgot", "/api/v1/auth/password/reset"};
    private static final String[] BUSINESS_MANAGER_ROUTES = {"/api/v1/equipment/**", "/api/v1/expenses/**", "/api/v1/expense/**",
                "/api/v1/analysis/**", "/api/v1/audit/**"};

    @Autowired
    private JwtFilter jwtFilter;

    @Autowired
    private RateLimitFilter rateLimitFilter;

    @Autowired
    private RestSecurityErrorHandler restSecurityErrorHandler;

    /**
     * Route-level authorization. Keep in sync with SecurityAuthorizationTest (one case per rule) and with the
     * "Roles required" column of the endpoint table in README.md, section "Google sign-in".
     * Thanks to {@link #roleHierarchy()}, a rule for a lower role also admits every higher role.
     */
    @Bean
    public SecurityFilterChain usernameAndPasswordAuth(HttpSecurity httpSecurity) {
        httpSecurity.csrf(AbstractHttpConfigurer::disable);
        httpSecurity.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        httpSecurity.authorizeHttpRequests(SecurityConfig::authorizeRoutes);
        httpSecurity.exceptionHandling(exceptions -> {
            exceptions.authenticationEntryPoint(restSecurityErrorHandler);
            exceptions.accessDeniedHandler(restSecurityErrorHandler);
        });
        httpSecurity.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        httpSecurity.addFilterBefore(rateLimitFilter, JwtFilter.class);
        return httpSecurity.build();
    }

    private static void authorizeRoutes(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry access) {
        access.requestMatchers(HttpMethod.POST, PUBLIC_AUTH_POSTS).permitAll();
        access.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
        // Lets error responses from public endpoints through instead of turning them into 401.
        access.requestMatchers("/error").permitAll();
        access.requestMatchers("/api/v1/admin/**").hasRole("PLATFORM_ADMIN");
        access.requestMatchers(BUSINESS_MANAGER_ROUTES).hasRole("BUSINESS_MANAGER");
        access.requestMatchers("/api/inventory/**").hasRole("INVENTORY_MANAGER");
        access.anyRequest().authenticated();
    }

    /** PLATFORM_ADMIN can do everything a BUSINESS_MANAGER can, who can do everything an INVENTORY_MANAGER can. */
    @Bean
    static RoleHierarchy roleHierarchy() {
        var roles = RoleHierarchyImpl.withDefaultRolePrefix();
        roles.role("PLATFORM_ADMIN").implies("BUSINESS_MANAGER");
        roles.role("BUSINESS_MANAGER").implies("INVENTORY_MANAGER");
        return roles.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService) {
        DaoAuthenticationProvider daoAuthenticationProvider = new DaoAuthenticationProvider(userDetailsService);
        daoAuthenticationProvider.setPasswordEncoder(passwordEncoder());
        return new ProviderManager(daoAuthenticationProvider);
    }

    // BCrypt generates a random salt per password and stores it inside the hash.
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
