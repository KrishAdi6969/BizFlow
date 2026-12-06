package com.bizflow.bizflow.config;

import com.bizflow.bizflow.equipment.EquipmentService;

import com.bizflow.bizflow.service.authentication.RoleService;

import com.bizflow.bizflow.service.authentication.JwtService;

import com.bizflow.bizflow.service.authentication.GoogleAuthService;

import com.bizflow.bizflow.service.authentication.AuthorizationService;

import com.bizflow.bizflow.service.authentication.AuthenticationService;

import com.bizflow.bizflow.service.inventory.InventoryService;
import com.bizflow.bizflow.service.analytics.ProcurementAnalysisService;
import com.bizflow.bizflow.service.analytics.ConsumptionAnalysisService;
import com.bizflow.bizflow.service.inventory.StockService;
import com.bizflow.bizflow.service.expense.OtherExpenseService;
import com.bizflow.bizflow.service.expense.ExpenseService;
import com.bizflow.bizflow.service.audit.AuditReportService;
import com.bizflow.bizflow.controller.*;
import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.enums.RoleName;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Exercises the real security filter chain (JWT filter, role rules, rate limiter, 401/403 handlers)
 * against the real controllers, with services mocked out. No database needed.
 */
@WebMvcTest(controllers = {AuthController.class, EquipmentController.class, AuditReportController.class, ExpenseController.class, OtherExpenseController.class,
        InventoryController.class, StockController.class, StockHistoryController.class, UserRoleController.class,
        ProcurementAnalysisController.class, ConsumptionAnalysisController.class})
@Import({SecurityConfig.class, JwtService.class, RestSecurityErrorHandler.class})
@TestPropertySource(properties = {"app.rate-limit.auth.max-requests=3", "app.rate-limit.auth.window-seconds=60"})
class SecurityAuthorizationTest {

    private static final String EMAIL = "alice@bizflow.com";
    private static final long BUSINESS_ID = 20L;
    private static final int TOKEN_VERSION = 3;
    private static final String PROCUREMENT = "/api/v1/analysis/procurement?start=2026-11-01&end=2026-11-30";

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Value("${app.jwt.secret}") private String jwtSecret;

    @MockitoBean private AuthenticationService authenticationService;
    @MockitoBean private AuthorizationService authorizationService;
    @MockitoBean private GoogleAuthService googleAuthService;
    @MockitoBean private EquipmentService equipmentService;
    @MockitoBean private AuditReportService auditReportService;
    @MockitoBean private OtherExpenseService otherExpenseService;
    @MockitoBean private ExpenseService expenseService;
    @MockitoBean private InventoryService inventoryService;
    @MockitoBean private StockService stockService;
    @MockitoBean private ProcurementAnalysisService procurementAnalysisService;
    @MockitoBean private ConsumptionAnalysisService consumptionAnalysisService;
    @MockitoBean private InventoryRepository inventoryRepository;
    @MockitoBean private InventoryCategoryRepository inventoryCategoryRepository;
    @MockitoBean private RoleService roleService;
    @MockitoBean private AuthRepository authRepository;

    // JwtService rejects tokens whose version differs from the user's current one, so every test
    // starts from a user whose tokens are current; otherwise all tokens would fail as "revoked".
    @BeforeEach
    void setUp() {
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.of(TOKEN_VERSION));
    }

    // ------------------------------------------------------------------
    // 401: unauthenticated
    // ------------------------------------------------------------------

    @Test
    void protectedRoute_Should_Return401_When_NoToken() throws Exception {
        mvc.perform(get("/api/v1/equipment"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("Authentication is required"));
    }

    @Test
    void protectedRoute_Should_Return401_When_TokenIsGarbage() throws Exception {
        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer not.a.jwt").header("BUSINESS_ID", BUSINESS_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Access token is invalid or expired"));
    }

    @Test
    void protectedRoute_Should_Return401_When_TokenExpired() throws Exception {
        // Same signing key as the app, so expiry is the only thing wrong with this token
        JwtService expiredIssuer = new JwtService(jwtSecret, -5, 7, authRepository);
        String expired = expiredIssuer.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_PLATFORM_ADMIN"), TOKEN_VERSION);

        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer " + expired).header("BUSINESS_ID", BUSINESS_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Access token is invalid or expired"));
    }

    @Test
    void protectedRoute_Should_Return401_When_RefreshTokenUsedAsAccessToken() throws Exception {
        String refresh = jwtService.generateRefreshToken(EMAIL, BUSINESS_ID, TOKEN_VERSION);

        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer " + refresh).header("BUSINESS_ID", BUSINESS_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedRoute_Should_Return401_When_BusinessIdHeaderDoesNotMatchToken() throws Exception {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_BUSINESS_MANAGER"), TOKEN_VERSION);

        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer " + token).header("BUSINESS_ID", "999"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedRoute_Should_Return401_When_TokenRevokedByPasswordReset() throws Exception {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_PLATFORM_ADMIN"), TOKEN_VERSION);
        // a password reset bumps the user's token version after the token was issued
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.of(TOKEN_VERSION + 1));

        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer " + token).header("BUSINESS_ID", BUSINESS_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Access token is invalid or expired"));
    }

    @Test
    void protectedRoute_Should_Return401_When_UserNoLongerExists() throws Exception {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_PLATFORM_ADMIN"), TOKEN_VERSION);
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer " + token).header("BUSINESS_ID", BUSINESS_ID))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------
    // Role matrix: allowed (200) vs denied (403) for each role
    // ------------------------------------------------------------------

    @ParameterizedTest(name = "{0} -> {1} = {2}")
    @CsvSource({
            // PLATFORM_ADMIN: full access
            "ROLE_PLATFORM_ADMIN,    /api/v1/admin/users/5/roles,           200",
            "ROLE_PLATFORM_ADMIN,    /api/v1/equipment,                     200",
            "ROLE_PLATFORM_ADMIN,    /api/v1/audit/reports,                 200",
            "ROLE_PLATFORM_ADMIN,    /api/v1/expenses/others,               200",
            "ROLE_PLATFORM_ADMIN,    /api/v1/expenses/months,               200",
            "ROLE_PLATFORM_ADMIN,    /api/inventory/categories?businessId=1, 200",
            "ROLE_PLATFORM_ADMIN,    /api/inventory/transactions,           200",
            "ROLE_PLATFORM_ADMIN,    " + PROCUREMENT + ", 200",
            "ROLE_PLATFORM_ADMIN,    /api/v1/analysis/consumption?from=2026-11-01&to=2026-11-14, 200",
            // BUSINESS_MANAGER: business data, not role management
            "ROLE_BUSINESS_MANAGER,  /api/v1/admin/users/5/roles,           403",
            "ROLE_BUSINESS_MANAGER,  /api/v1/equipment,                     200",
            "ROLE_BUSINESS_MANAGER,  /api/v1/audit/reports,                 200",
            "ROLE_BUSINESS_MANAGER,  /api/v1/expenses/others,               200",
            "ROLE_BUSINESS_MANAGER,  /api/v1/expenses/months,               200",
            "ROLE_BUSINESS_MANAGER,  /api/inventory/categories?businessId=1, 200",
            "ROLE_BUSINESS_MANAGER,  /api/inventory/transactions,           200",
            "ROLE_BUSINESS_MANAGER,  " + PROCUREMENT + ", 200",
            "ROLE_BUSINESS_MANAGER,  /api/v1/analysis/consumption?from=2026-11-01&to=2026-11-14, 200",
            // INVENTORY_MANAGER: inventory only
            "ROLE_INVENTORY_MANAGER, /api/v1/admin/users/5/roles,           403",
            "ROLE_INVENTORY_MANAGER, /api/v1/equipment,                     403",
            "ROLE_INVENTORY_MANAGER, /api/v1/audit/reports,                 403",
            "ROLE_INVENTORY_MANAGER, /api/v1/expenses/others,               403",
            "ROLE_INVENTORY_MANAGER, /api/v1/expenses/months,               403",
            "ROLE_INVENTORY_MANAGER, /api/inventory/categories?businessId=1, 200",
            "ROLE_INVENTORY_MANAGER, /api/inventory/transactions,           200",
            "ROLE_INVENTORY_MANAGER, " + PROCUREMENT + ", 403",
            "ROLE_INVENTORY_MANAGER, /api/v1/analysis/consumption?from=2026-11-01&to=2026-11-14, 403",
            // Authenticated but no roles at all
            "NONE,                   /api/v1/admin/users/5/roles,           403",
            "NONE,                   /api/v1/equipment,                     403",
            "NONE,                   /api/v1/audit/reports,                 403",
            "NONE,                   /api/v1/expenses/months,               403",
            "NONE,                   /api/inventory/categories?businessId=1, 403",
            "NONE,                   /api/inventory/transactions,           403",
            "NONE,                   " + PROCUREMENT + ", 403",
            "NONE,                   /api/v1/analysis/consumption?from=2026-11-01&to=2026-11-14, 403",
    })
    void roleMatrix(String role, String path, int expectedStatus) throws Exception {
        String[] roles = "NONE".equals(role) ? new String[0] : new String[]{role};
        mvc.perform(withRoles(get(path), roles))
                .andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "{0} -> add category = {1}")
    @CsvSource({
            "ROLE_PLATFORM_ADMIN,    201",
            "ROLE_BUSINESS_MANAGER,  201",
            "ROLE_INVENTORY_MANAGER, 201",
            "NONE,                   403",
    })
    void addCategory_Should_BeLimitedToInventoryRoles(String role, int expectedStatus) throws Exception {
        String[] roles = "NONE".equals(role) ? new String[0] : new String[]{role};
        mvc.perform(withRoles(post("/api/inventory/categories?businessId=" + BUSINESS_ID), roles)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dry goods\"}"))
                .andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "{0} deletes audit report = {1}")
    @CsvSource({
            "ROLE_PLATFORM_ADMIN,    204",
            "ROLE_BUSINESS_MANAGER,  204",
            "ROLE_INVENTORY_MANAGER, 403",
            "NONE,                   403",
    })
    void deleteAuditReport_Should_BeLimitedToBusinessManagers(String role, int expectedStatus) throws Exception {
        String[] roles = "NONE".equals(role) ? new String[0] : new String[]{role};
        mvc.perform(withRoles(delete("/api/v1/audit/reports/5"), roles))
                .andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "{0} -> receive stock = {1}")
    @CsvSource({
            "ROLE_PLATFORM_ADMIN,    201",
            "ROLE_BUSINESS_MANAGER,  201",
            "ROLE_INVENTORY_MANAGER, 201",
            "NONE,                   403",
    })
    void receiveStock_Should_BeLimitedToInventoryRoles(String role, int expectedStatus) throws Exception {
        String[] roles = "NONE".equals(role) ? new String[0] : new String[]{role};
        mvc.perform(withRoles(post("/api/inventory/items/1/receive"), roles)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":5,\"transactionDate\":\"2026-01-01\",\"unitCost\":1.00}"))
                .andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "{0} -> remove stock = {1}")
    @CsvSource({
            "ROLE_PLATFORM_ADMIN,    201",
            "ROLE_BUSINESS_MANAGER,  201",
            "ROLE_INVENTORY_MANAGER, 201",
            "NONE,                   403",
    })
    void removeStock_Should_BeLimitedToInventoryRoles(String role, int expectedStatus) throws Exception {
        String[] roles = "NONE".equals(role) ? new String[0] : new String[]{role};
        mvc.perform(withRoles(post("/api/inventory/items/1/remove"), roles)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1,\"reason\":\"USED\"}"))
                .andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "{0} -> adjust stock = {1}")
    @CsvSource({
            "ROLE_PLATFORM_ADMIN,    201",
            "ROLE_BUSINESS_MANAGER,  201",
            "ROLE_INVENTORY_MANAGER, 201",
            "NONE,                   403",
    })
    void adjustStock_Should_BeLimitedToInventoryRoles(String role, int expectedStatus) throws Exception {
        String[] roles = "NONE".equals(role) ? new String[0] : new String[]{role};
        mvc.perform(withRoles(post("/api/inventory/items/1/adjust"), roles)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countedQuantity\":1,\"reason\":\"COUNT_CORRECTION\"}"))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void forbidden_Should_UseStandardErrorBody() throws Exception {
        mvc.perform(withRoles(get("/api/v1/admin/users/5/roles"), "ROLE_BUSINESS_MANAGER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action"));
    }

    // ------------------------------------------------------------------
    // Public auth endpoints + rate limiting
    // ------------------------------------------------------------------

    @Test
    void login_Should_BePublic_And_Return401_ForBadCredentials() throws Exception {
        when(authorizationService.login(any())).thenThrow(new BadCredentialsException("bad"));

        mvc.perform(login("10.0.0.1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void login_Should_Return429_AfterThresholdReached() throws Exception {
        when(authorizationService.login(any())).thenThrow(new BadCredentialsException("bad"));

        for (int i = 0; i < 3; i++) {
            mvc.perform(login("10.0.0.2")).andExpect(status().isUnauthorized());
        }
        mvc.perform(login("10.0.0.2"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value(429));
    }

    @Test
    void googleLogin_Should_BePublic() throws Exception {
        when(googleAuthService.loginWithGoogle("google-id-token")).thenReturn(new AuthTokenResponse(
                "access", "refresh", "Bearer", 900, BUSINESS_ID, Set.of(RoleName.ROLE_BUSINESS_MANAGER)));

        mvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"google-id-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access"));
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private MockHttpServletRequestBuilder withRoles(MockHttpServletRequestBuilder request, String... roles) {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, Arrays.asList(roles), TOKEN_VERSION);
        return request.header("Authorization", "Bearer " + token).header("BUSINESS_ID", BUSINESS_ID);
    }

    private MockHttpServletRequestBuilder login(String clientIp) {
        return post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"alice@bizflow.com\",\"password\":\"Passw0rd!\"}")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                });
    }
}
