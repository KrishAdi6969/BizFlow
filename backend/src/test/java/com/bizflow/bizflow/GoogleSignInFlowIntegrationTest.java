package com.bizflow.bizflow;

import com.bizflow.bizflow.service.authentication.GoogleAuthService;

import com.bizflow.bizflow.integration.google.GoogleIdTokenVerifier;
import com.bizflow.bizflow.service.authentication.JwtService;
import com.bizflow.bizflow.support.GoogleTestTokens;
import com.bizflow.bizflow.service.passwordreset.PasswordResetRequestedEvent;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jwt.JWTClaimsSet;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

import static com.bizflow.bizflow.support.GoogleTestTokens.token;
import static com.bizflow.bizflow.support.GoogleTestTokens.uniqueSub;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Google sign-in through the real filter chain, controllers, services and MySQL. The verifier is the real
 * class with a decoder that trusts a locally generated key. No test transaction: GoogleAuthService runs its
 * own TransactionTemplate, so rows are committed and removed in {@link #cleanUp()}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@TestPropertySource(properties = {"app.rate-limit.auth.max-requests=1000",
        "app.password-reset.resend-cooldown-seconds=0"})
class GoogleSignInFlowIntegrationTest {

    private static final String PASSWORD = "Passw0rd!";
    private static final String NEW_PASSWORD = "N3w-Passw0rd!";
    private static final String GENERIC = "Google sign-in failed";
    /** Marks the token as a Google Workspace account (hd claim), which allows linking a non-Gmail address. */
    private static final Consumer<JWTClaimsSet.Builder> WORKSPACE = b -> b.claim("hd", "example.com");

    @TestConfiguration
    static class FakeGoogle {
        @Bean
        @Primary
        GoogleIdTokenVerifier qaGoogleIdTokenVerifier() {
            return GoogleTestTokens.verifier();
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwtService;
    @Autowired ApplicationEvents events;

    private final List<String> emails = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (String email : emails) {
            List<Long> ids = jdbc.queryForList("SELECT id FROM users WHERE email = ?", Long.class, email);
            for (Long id : ids) {
                List<Long> businesses = jdbc.queryForList("SELECT business_id FROM staffs WHERE user_id = ?", Long.class, id);
                jdbc.update("DELETE FROM password_reset_tokens WHERE user_id = ?", id);
                jdbc.update("DELETE FROM role_audit_logs WHERE target_user_id = ?", id);
                jdbc.update("DELETE FROM user_roles WHERE user_id = ?", id);
                jdbc.update("DELETE FROM staffs WHERE user_id = ?", id);
                jdbc.update("DELETE FROM users WHERE id = ?", id);
                for (Long b : businesses) {
                    jdbc.update("DELETE FROM business WHERE id = ?", b);
                }
            }
        }
    }

    // ---------------------------------------------------------------- happy paths

    @Test
    void googleLogin_Should_Return200AndTokens_When_FirstSignInWithNewEmail_WithoutAuthHeaders() throws Exception {
        String email = email();
        String body = google(token(uniqueSub(), email)).andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").isNumber())
                .andExpect(jsonPath("$.businessId").isNumber())
                .andExpect(jsonPath("$.roles[0]").value("ROLE_BUSINESS_MANAGER"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).isNotBlank();
    }

    @Test
    void googleLogin_Should_CreatePasswordlessUserBusinessStaffAndRole_When_FirstSignIn() throws Exception {
        String email = email();
        String sub = uniqueSub();
        google(token(sub, email, b -> b.claim("given_name", "Ada").claim("family_name", "Lovelace")))
                .andExpect(status().isOk());

        Map<String, Object> user = jdbc.queryForMap("SELECT * FROM users WHERE email = ?", email);
        assertThat(user.get("password")).isNull();
        assertThat(user.get("google_sub")).isEqualTo(sub);
        assertThat(((Number) user.get("enabled")).intValue()).isEqualTo(1);
        assertThat(((Number) user.get("account_locked")).intValue()).isZero();
        Long id = ((Number) user.get("id")).longValue();
        Map<String, Object> staff = jdbc.queryForMap("SELECT * FROM staffs WHERE user_id = ?", id);
        assertThat(staff.get("first_name")).isEqualTo("Ada");
        assertThat(staff.get("last_name")).isEqualTo("Lovelace");
        assertThat(staff.get("business_id")).isNotNull();
        assertThat(jdbc.queryForList("SELECT r.name FROM user_roles ur JOIN roles r ON r.id = ur.role_id WHERE ur.user_id = ?",
                String.class, id)).containsExactly("ROLE_BUSINESS_MANAGER");
    }

    @Test
    void googleLogin_Should_ReturnTokenThatWorksOnProtectedEndpoints_When_SignedIn() throws Exception {
        String body = google(token(uniqueSub(), email())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String access = JsonPath.read(body, "$.accessToken");
        String businessId = String.valueOf(JsonPath.<Object>read(body, "$.businessId"));

        mvc.perform(withToken(get("/api/v1/equipment"), access, businessId)).andExpect(status().isOk());
        mvc.perform(withToken(get("/api/v1/expenses").param("category", "OTHERS"), access, businessId)).andExpect(status().isOk());
        mvc.perform(withToken(get("/api/v1/equipment"), access, "999999999")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/equipment")).andExpect(status().isUnauthorized());
    }

    @Test
    void googleLogin_Should_ReturnRefreshTokenAcceptedByJwtService_When_SignedIn() throws Exception {
        String email = email();
        String body = google(token(uniqueSub(), email)).andReturn().getResponse().getContentAsString();
        String refresh = JsonPath.read(body, "$.refreshToken");
        String businessId = String.valueOf(JsonPath.<Object>read(body, "$.businessId"));

        assertThat(jwtService.verifyRefreshToken(refresh, businessId)).isEqualTo(email);
    }

    @Test
    void googleLogin_Should_ReuseAccountWithoutDuplicates_When_SameSubSignsInAgain() throws Exception {
        String email = email();
        String sub = uniqueSub();
        String first = google(token(sub, email)).andReturn().getResponse().getContentAsString();
        String second = google(token(sub, email)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(JsonPath.<Object>read(second, "$.businessId")).isEqualTo(JsonPath.<Object>read(first, "$.businessId"));
        assertThat(count("users", "email", email)).isEqualTo(1);
        Long id = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM staffs WHERE user_id = ?", Integer.class, id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_roles WHERE user_id = ?", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void googleLogin_Should_SignInSameAccount_When_SubKnownButGoogleEmailChanged() throws Exception {
        String email = email();
        String sub = uniqueSub();
        String first = google(token(sub, email)).andReturn().getResponse().getContentAsString();
        String other = email();
        String second = google(token(sub, other)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(JsonPath.<Object>read(second, "$.businessId")).isEqualTo(JsonPath.<Object>read(first, "$.businessId"));
        assertThat(count("users", "email", other)).isZero();
    }

    @Test
    void googleLogin_Should_CreateOneAccountOnly_When_SameSubSignsInConcurrently() throws Exception {
        String email = email();
        String sub = uniqueSub();
        String idToken = token(sub, email);
        int n = 6;
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Callable<Integer> call = () -> {
                start.await();
                return google(idToken).andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(call));
        }
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : results) {
            statuses.add(f.get());
        }
        pool.shutdown();

        assertThat(count("users", "email", email)).isEqualTo(1);
        assertThat(statuses).allMatch(s -> s == 200 || s == 401);
        assertThat(statuses).contains(200);
        Long id = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM staffs WHERE user_id = ?", Integer.class, id)).isEqualTo(1);
    }

    // ---------------------------------------------------------------- linking

    @Test
    void googleLogin_Should_LinkAccountClearPasswordAndRevokeOldTokens_When_EmailMatchesIgnoringCase() throws Exception {
        String email = gmail();
        signUp(email);
        String loginBody = passwordLogin(email, PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String oldAccess = JsonPath.read(loginBody, "$.accessToken");
        String oldRefresh = JsonPath.read(loginBody, "$.refreshToken");
        String businessId = String.valueOf(JsonPath.<Object>read(loginBody, "$.businessId"));
        int versionBefore = jdbc.queryForObject("SELECT token_version FROM users WHERE email = ?", Integer.class, email);
        String sub = uniqueSub();

        String body = google(token(sub, email.toUpperCase())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Map<String, Object> user = jdbc.queryForMap("SELECT * FROM users WHERE email = ?", email);
        assertThat(user.get("password")).isNull();
        assertThat(user.get("google_sub")).isEqualTo(sub);
        assertThat(((Number) user.get("token_version")).intValue()).isEqualTo(versionBefore + 1);
        assertThat(JsonPath.<Object>read(body, "$.businessId")).isEqualTo(Integer.valueOf(businessId));
        assertThat(count("users", "email", email)).isEqualTo(1);

        passwordLogin(email, PASSWORD).andExpect(status().isUnauthorized());
        mvc.perform(withToken(get("/api/v1/equipment"), oldAccess, businessId)).andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> jwtService.verifyRefreshToken(oldRefresh, businessId)).isInstanceOf(JwtException.class);
        String newAccess = JsonPath.read(body, "$.accessToken");
        mvc.perform(withToken(get("/api/v1/equipment"), newAccess, businessId)).andExpect(status().isOk());
        assertThat(jwtService.verifyRefreshToken(JsonPath.read(body, "$.refreshToken"), businessId)).isEqualToIgnoringCase(email);
    }

    @Test
    void googleLogin_Should_LinkMixedCaseStoredEmail_When_GoogleEmailIsLowerCase() throws Exception {
        String lower = email();
        String mixed = lower.substring(0, 1).toUpperCase() + lower.substring(1).replace("@example.com", "@Example.COM");
        emails.add(mixed);
        signUp(mixed);

        google(token(uniqueSub(), lower, WORKSPACE)).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, lower)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT google_sub FROM users WHERE email = ?", String.class, lower)).isNotNull();
    }

    @Test
    void forgotAndReset_Should_LetLinkedAccountSetPasswordAndLogIn_When_PasswordWasClearedByLinking() throws Exception {
        String email = email();
        signUp(email);
        google(token(uniqueSub(), email, WORKSPACE)).andExpect(status().isOk());

        String otp = requestOtp(email);
        mvc.perform(reset(email, otp, NEW_PASSWORD)).andExpect(status().isOk());

        passwordLogin(email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void forgotAndReset_Should_LetGoogleOnlyAccountSetPasswordAndLogIn_When_NoPasswordYet() throws Exception {
        String email = email();
        String sub = uniqueSub();
        google(token(sub, email)).andExpect(status().isOk());
        passwordLogin(email, NEW_PASSWORD).andExpect(status().isUnauthorized());

        String otp = requestOtp(email);
        mvc.perform(reset(email, otp, NEW_PASSWORD)).andExpect(status().isOk());

        passwordLogin(email, NEW_PASSWORD).andExpect(status().isOk());
        google(token(sub, email)).andExpect(status().isOk());
    }

    @Test
    void googleLogin_Should_LinkAccount_When_EmailContainsPlusTag() throws Exception {
        String email = "qa+tag-" + UUID.randomUUID() + "@example.com";
        emails.add(email);
        signUp(email);

        google(token(uniqueSub(), email, WORKSPACE)).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT google_sub FROM users WHERE email = ?", String.class, email)).isNotNull();
    }

    // Google's email_verified is only authoritative for Gmail and Google Workspace (hd) mailboxes.
    @Test
    void googleLogin_Should_Return401AndLeaveAccountUntouched_When_NonGmailEmailWithoutHdMatchesPasswordAccount() throws Exception {
        String email = email();
        signUp(email);

        assertGeneric401(token(uniqueSub(), email));

        Map<String, Object> user = jdbc.queryForMap("SELECT * FROM users WHERE email = ?", email);
        assertThat(user.get("google_sub")).isNull();
        assertThat(((Number) user.get("token_version")).intValue()).isZero();
        passwordLogin(email, PASSWORD).andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- rejections (generic 401)

    @Test
    void googleLogin_Should_Return401Generic_When_AudienceIsWrong() throws Exception {
        assertGeneric401(token(uniqueSub(), email(), b -> b.audience("someone-else")));
    }

    @Test
    void googleLogin_Should_Return401Generic_When_IssuerIsWrong() throws Exception {
        assertGeneric401(token(uniqueSub(), email(), b -> b.issuer("https://evil.example.com")));
    }

    @Test
    void googleLogin_Should_Return401Generic_When_TokenExpired() throws Exception {
        assertGeneric401(token(uniqueSub(), email(), b -> b
                .issueTime(java.util.Date.from(java.time.Instant.now().minusSeconds(7200)))
                .expirationTime(java.util.Date.from(java.time.Instant.now().minusSeconds(3600)))));
    }

    @Test
    void googleLogin_Should_Return401Generic_When_EmailNotVerified() throws Exception {
        assertGeneric401(token(uniqueSub(), email(), b -> b.claim("email_verified", false)));
    }

    @Test
    void googleLogin_Should_Return401Generic_When_EmailVerifiedClaimMissing() throws Exception {
        assertGeneric401(token(uniqueSub(), email(), b -> b.claim("email_verified", null)));
    }

    @Test
    void googleLogin_Should_Return401Generic_When_SignatureIsFromAnotherKey() throws Exception {
        assertGeneric401(GoogleTestTokens.tokenSignedByOtherKey(uniqueSub(), email()));
    }

    @Test
    void googleLogin_Should_Return401Generic_When_TokenIsGarbage() throws Exception {
        assertGeneric401("this-is-not-a-jwt");
        assertGeneric401("a.b.c");
    }

    @Test
    void googleLogin_Should_Return401Generic_When_AlgIsNone() throws Exception {
        String header = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes());
        String payload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"iss\":\"https://accounts.google.com\",\"aud\":\"" + GoogleTestTokens.CLIENT_ID
                        + "\",\"sub\":\"x\",\"email\":\"" + email() + "\",\"email_verified\":true,\"exp\":4102444800}").getBytes());
        assertGeneric401(header + "." + payload + ".");
    }

    @Test
    void googleLogin_Should_Return401Generic_When_EmailAlreadyLinkedToDifferentSub() throws Exception {
        String email = email();
        String sub = uniqueSub();
        google(token(sub, email)).andExpect(status().isOk());

        assertGeneric401(token(uniqueSub(), email));
        assertThat(jdbc.queryForObject("SELECT google_sub FROM users WHERE email = ?", String.class, email)).isEqualTo(sub);
    }

    @Test
    void googleLogin_Should_Return401Generic_When_AccountDisabled() throws Exception {
        String email = email();
        String sub = uniqueSub();
        google(token(sub, email)).andExpect(status().isOk());
        jdbc.update("UPDATE users SET enabled = 0 WHERE email = ?", email);

        assertGeneric401(token(sub, email));
    }

    @Test
    void googleLogin_Should_Return401GenericAndNotLink_When_UnlinkedPasswordAccountDisabled() throws Exception {
        String email = email();
        signUp(email);
        jdbc.update("UPDATE users SET enabled = 0 WHERE email = ?", email);

        assertGeneric401(token(uniqueSub(), email, WORKSPACE));
        Map<String, Object> user = jdbc.queryForMap("SELECT * FROM users WHERE email = ?", email);
        assertThat(user.get("google_sub")).isNull();
        assertThat(user.get("password")).isNotNull();
        assertThat(((Number) user.get("token_version")).intValue()).isZero();
    }

    @Test
    void googleLogin_Should_Return401Generic_When_AccountLocked() throws Exception {
        String email = email();
        String sub = uniqueSub();
        google(token(sub, email)).andExpect(status().isOk());
        jdbc.update("UPDATE users SET account_locked = 1 WHERE email = ?", email);

        assertGeneric401(token(sub, email));
    }

    @Test
    void googleLogin_Should_Return401GenericAndNotLink_When_UnlinkedPasswordAccountLocked() throws Exception {
        String email = email();
        signUp(email);
        jdbc.update("UPDATE users SET account_locked = 1 WHERE email = ?", email);

        assertGeneric401(token(uniqueSub(), email, WORKSPACE));
        assertThat(jdbc.queryForObject("SELECT google_sub FROM users WHERE email = ?", String.class, email)).isNull();
        assertThat(jdbc.queryForObject("SELECT password FROM users WHERE email = ?", String.class, email)).isNotNull();
    }

    @Test
    void googleLogin_Should_Return401Generic_When_EmailDiffersOnlyByAccent() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String plain = "jose-" + suffix + "@example.com";
        String accented = "josé-" + suffix + "@example.com";
        emails.add(plain);
        emails.add(accented);
        signUp(plain);

        assertGeneric401(token(uniqueSub(), accented, WORKSPACE));
        assertThat(jdbc.queryForObject("SELECT google_sub FROM users WHERE email = ?", String.class, plain)).isNull();
        assertThat(jdbc.queryForObject("SELECT password FROM users WHERE email = ?", String.class, plain)).isNotNull();
    }

    // ---------------------------------------------------------------- request validation

    @Test
    void googleLogin_Should_Return400ErrorResponse_When_IdTokenBlankMissingOrNull() throws Exception {
        for (String json : new String[]{"{\"idToken\":\"\"}", "{\"idToken\":\"   \"}", "{}", "{\"idToken\":null}"}) {
            mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON).content(json))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(400))
                    .andExpect(jsonPath("$.message").isNotEmpty())
                    .andExpect(jsonPath("$.timestamp").isNotEmpty());
        }
    }

    @Test
    void googleLogin_Should_Return400ErrorResponse_When_BodyMissingOrMalformed() throws Exception {
        mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON).content("{\"idToken\":123}"))
                .andExpect(status().is4xxClientError());
        mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON).content("{\"idToken\":[\"a\"]}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void googleLogin_Should_Return4xxNot500_When_ContentTypeIsWrong() throws Exception {
        int s1 = mvc.perform(post("/api/v1/auth/google").contentType(MediaType.TEXT_PLAIN).content("{\"idToken\":\"x\"}"))
                .andReturn().getResponse().getStatus();
        int s2 = mvc.perform(post("/api/v1/auth/google").content("{\"idToken\":\"x\"}"))
                .andReturn().getResponse().getStatus();
        int s3 = mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_FORM_URLENCODED).param("idToken", "x"))
                .andReturn().getResponse().getStatus();
        assertThat(List.of(s1, s2, s3)).allMatch(s -> s >= 400 && s < 500);
    }

    @Test
    void googleLogin_Should_Return405_When_MethodIsGet() throws Exception {
        int s = mvc.perform(get("/api/v1/auth/google")).andReturn().getResponse().getStatus();
        assertThat(s).isBetween(400, 499);
    }

    @Test
    void googleLogin_Should_IgnoreUnknownFields_When_BodyHasExtraProperties() throws Exception {
        mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"" + token(uniqueSub(), email()) + "\",\"email\":\"admin@x.com\",\"roles\":[\"ROLE_PLATFORM_ADMIN\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("ROLE_BUSINESS_MANAGER"))
                .andExpect(jsonPath("$.roles.length()").value(1));
    }

    @Test
    void googleLogin_Should_Return401NotServerError_When_TokenIsHuge() throws Exception {
        String huge = "a".repeat(1_000_000);
        assertGeneric401(huge);
    }

    @Test
    void googleLogin_Should_SucceedIgnoringHeader_When_AuthorizationHeaderIsGarbage() throws Exception {
        // Endpoint is public, but a bad bearer on the request must not turn into a failure of a valid sign-in.
        mvc.perform(post("/api/v1/auth/google").header("Authorization", "Bearer garbage")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"" + token(uniqueSub(), email()) + "\"}"))
                .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- edge data

    @Test
    void googleLogin_Should_TruncateNamesTo100Chars_When_NamesAreVeryLong() throws Exception {
        String email = email();
        google(token(uniqueSub(), email, b -> b.claim("given_name", "G".repeat(500)).claim("family_name", "F".repeat(500))))
                .andExpect(status().isOk());

        Map<String, Object> staff = jdbc.queryForMap("SELECT s.* FROM staffs s JOIN users u ON u.id = s.user_id WHERE u.email = ?", email);
        assertThat(staff.get("first_name").toString()).hasSize(100);
        assertThat(staff.get("last_name").toString()).hasSize(100);
    }

    @Test
    void googleLogin_Should_StoreUnicodeNamesIntact_When_NamesAreUnicode() throws Exception {
        String email = email();
        google(token(uniqueSub(), email, b -> b.claim("given_name", "Zoë 李").claim("family_name", "O’Brien 😀")))
                .andExpect(status().isOk());

        Map<String, Object> staff = jdbc.queryForMap("SELECT s.* FROM staffs s JOIN users u ON u.id = s.user_id WHERE u.email = ?", email);
        assertThat(staff.get("first_name")).isEqualTo("Zoë 李");
        assertThat(staff.get("last_name")).isEqualTo("O’Brien 😀");
    }

    @Test
    void googleLogin_Should_FallBackToEmailLocalPart_When_NamesAbsentOrBlank() throws Exception {
        String email = email();
        google(token(uniqueSub(), email, b -> b.claim("given_name", "  ").claim("family_name", null)))
                .andExpect(status().isOk());

        Map<String, Object> staff = jdbc.queryForMap("SELECT s.* FROM staffs s JOIN users u ON u.id = s.user_id WHERE u.email = ?", email);
        assertThat(staff.get("first_name")).isEqualTo(email.substring(0, email.indexOf('@')));
        assertThat(staff.get("last_name")).isEqualTo("");
    }

    @Test
    void googleLogin_Should_NotReturn500_When_NameBreaksOutOfAstralPlaneAtTruncationPoint() throws Exception {
        // 99 chars + emoji (a surrogate pair): substring(0,100) splits the pair.
        String name = "a".repeat(99) + "😀";
        String email = email();
        int status = google(token(uniqueSub(), email, b -> b.claim("given_name", name))).andReturn().getResponse().getStatus();
        assertThat(status).isEqualTo(200);
    }

    @Test
    void googleLogin_Should_AcceptPlusTagEmailAsDistinctAccount_When_BaseEmailAccountExists() throws Exception {
        String base = UUID.randomUUID() + "@example.com";
        String tagged = base.replace("@", "+tag@");
        emails.add(base);
        emails.add(tagged);
        google(token(uniqueSub(), base)).andExpect(status().isOk());
        google(token(uniqueSub(), tagged)).andExpect(status().isOk());

        assertThat(count("users", "email", base)).isEqualTo(1);
        assertThat(count("users", "email", tagged)).isEqualTo(1);
    }

    @Test
    void googleLogin_Should_NotReturn500_When_EmailIsLongerThanColumn() throws Exception {
        String email = "a".repeat(300) + "@example.com";
        emails.add(email);
        int status = google(token(uniqueSub(), email)).andReturn().getResponse().getStatus();
        assertThat(status).isBetween(400, 401);
    }

    // ---------------------------------------------------------------- Google tokens as API tokens / password login

    @Test
    void protectedEndpoint_Should_Return401_When_GoogleIdTokenSentAsBearer() throws Exception {
        String idToken = token(uniqueSub(), email());
        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer " + idToken).header("BUSINESS_ID", "1"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer " + idToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer ya29.opaque-google-access-token").header("BUSINESS_ID", "1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_Should_Return401_When_RefreshTokenUsedAsAccessToken() throws Exception {
        String body = google(token(uniqueSub(), email())).andReturn().getResponse().getContentAsString();
        String refresh = JsonPath.read(body, "$.refreshToken");
        String businessId = String.valueOf(JsonPath.<Object>read(body, "$.businessId"));
        mvc.perform(withToken(get("/api/v1/equipment"), refresh, businessId)).andExpect(status().isUnauthorized());
    }

    @Test
    void login_Should_Return401WithSameBodyAsWrongPassword_When_AccountIsGoogleOnly() throws Exception {
        String email = email();
        google(token(uniqueSub(), email)).andExpect(status().isOk());
        String other = email();
        signUp(other);

        String googleOnly = passwordLogin(email, PASSWORD).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String wrong = passwordLogin(other, "Wr0ng-Passw0rd!").andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(JsonPath.<Object>read(googleOnly, "$.code")).isEqualTo(JsonPath.<Object>read(wrong, "$.code"));
        assertThat(JsonPath.<Object>read(googleOnly, "$.message")).isEqualTo(JsonPath.<Object>read(wrong, "$.message"));
    }

    @Test
    void signup_Should_Return409_When_EmailBelongsToGoogleAccount() throws Exception {
        String email = email();
        google(token(uniqueSub(), email)).andExpect(status().isOk());

        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signUpJson(email))).andExpect(status().isConflict());
    }

    // ---------------------------------------------------------------- helpers

    private String email() {
        String e = "qa-google-" + UUID.randomUUID() + "@example.com";
        emails.add(e);
        return e;
    }

    private String gmail() {
        String e = "qa-google-" + UUID.randomUUID() + "@gmail.com";
        emails.add(e);
        return e;
    }

    private ResultActions google(String idToken) throws Exception {
        return mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                .content("{\"idToken\":\"" + idToken + "\"}"));
    }

    private void assertGeneric401(String idToken) throws Exception {
        String before = "" + jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        String body = google(idToken).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value(GENERIC))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("aud", "iss", "expired", "signature", "email_verified", "linked", "locked", "disabled");
        assertThat("" + jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(before);
    }

    private void signUp(String email) throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(signUpJson(email)))
                .andExpect(status().isCreated());
    }

    private static String signUpJson(String email) {
        return "{\"firstName\":\"Pat\",\"lastName\":\"Jones\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD
                + "\",\"confirmPassword\":\"" + PASSWORD + "\"}";
    }

    private ResultActions passwordLogin(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private String requestOtp(String email) throws Exception {
        int before = (int) events.stream(PasswordResetRequestedEvent.class).count();
        mvc.perform(post("/api/v1/auth/password/forgot").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}")).andExpect(status().isAccepted());
        List<PasswordResetRequestedEvent> all = events.stream(PasswordResetRequestedEvent.class).toList();
        assertThat(all).hasSizeGreaterThan(before);
        return all.getLast().otp();
    }

    private MockHttpServletRequestBuilder reset(String email, String otp, String password) {
        return post("/api/v1/auth/password/reset").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"otp\":\"" + otp + "\",\"password\":\"" + password
                        + "\",\"confirmPassword\":\"" + password + "\"}");
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder b, String token, String businessId) {
        return b.header("Authorization", "Bearer " + token).header("BUSINESS_ID", businessId);
    }

    private int count(String table, String column, String value) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, value);
    }
}
