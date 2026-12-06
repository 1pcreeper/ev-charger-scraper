package project.domain.controller.common.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.ActionTokenPurpose;
import project.domain.model.entity.enums.UserRole;
import project.domain.repository.AuditEventRepository;
import project.domain.repository.AuthActionTokenRepository;
import project.domain.repository.AuthSessionRepository;
import project.domain.repository.UserRepository;
import project.domain.repository.UserSecurityRepository;
import project.domain.service.auth.ActionTokenAuthService;
import project.domain.service.cache.UserCacheService;
import project.domain.service.common.AuditEventService;
import project.domain.service.manager.UserManagerService;
import org.slf4j.MDC;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowIntegrationTest {
    private static final String API = "/api/v1";
    private static final String PASSWORD = "OldPassword1";
    private static final String NEW_PASSWORD = "NewPassword2";
    private static final EmbeddedPostgres POSTGRES = startPostgres();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", AuthFlowIntegrationTest::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.liquibase.contexts", () -> "no-postgis");
        registry.add("evboy.scraper.scheduling-enabled", () -> false);
        registry.add("bootstrap.predefined-users.enabled", () -> false);
        registry.add("jwt.secret", () -> "0123456789012345678901234567890123456789012345678901234567890123");
        registry.add("auth.cookie.secure", () -> false);
    }

    @AfterAll
    static void stopPostgres() throws Exception {
        POSTGRES.close();
    }

    private static EmbeddedPostgres startPostgres() {
        try {
            return EmbeddedPostgres.builder().start();
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static String jdbcUrl() {
        try (Connection connection = POSTGRES.getPostgresDatabase().getConnection()) {
            return connection.getMetaData().getURL();
        } catch (SQLException exception) {
            throw new IllegalStateException("Cannot determine test PostgreSQL URL", exception);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserSecurityRepository userSecurityRepository;

    @Autowired
    private AuthSessionRepository authSessionRepository;

    @Autowired
    private AuthActionTokenRepository actionTokenRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private ActionTokenAuthService actionTokenAuthService;

    @Autowired
    private AuditEventService auditEventService;

    @Autowired
    private UserManagerService userManagerService;

    @Autowired
    private UserCacheService userCacheService;

    @BeforeEach
    void cleanDatabase() {
        auditEventRepository.deleteAll();
        actionTokenRepository.deleteAll();
        authSessionRepository.deleteAll();
        userSecurityRepository.deleteAll();
        userRepository.deleteAll();
        userCacheService.clear();
    }

    @Test
    void browserLoginKeepsTokensOutOfJsonAndLogoutRevokesCopiedAccessToken() throws Exception {
        createUser("browser.user", UserRole.USER);

        MvcResult login = login("browser.user");
        Cookie access = cookie(login, "domain_access");
        Cookie refresh = cookie(login, "domain_refresh");
        String responseBody = login.getResponse().getContentAsString();

        assertThat(responseBody).doesNotContain("accessToken", "refreshToken");
        assertThat(access.isHttpOnly()).isTrue();
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(access.getPath()).isEqualTo("/");
        assertThat(refresh.getPath()).isEqualTo(API + "/auth/refresh");

        mockMvc.perform(get(API + "/auth/session").cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.name").value("browser.user"))
                .andExpect(jsonPath("$.data.roles[0]").value("USER"));

        mockMvc.perform(post(API + "/auth/logout").cookie(access))
                .andExpect(status().isOk());

        mockMvc.perform(get(API + "/auth/session").cookie(access))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesCredentialAndReuseRevokesSession() throws Exception {
        createUser("refresh.user", UserRole.USER);
        MvcResult login = login("refresh.user");
        Cookie originalRefresh = cookie(login, "domain_refresh");

        MvcResult refreshed = mockMvc.perform(post(API + "/auth/refresh").cookie(originalRefresh))
                .andExpect(status().isOk())
                .andReturn();
        Cookie rotatedRefresh = cookie(refreshed, "domain_refresh");
        Cookie rotatedAccess = cookie(refreshed, "domain_access");
        assertThat(rotatedRefresh.getValue()).isNotEqualTo(originalRefresh.getValue());

        mockMvc.perform(post(API + "/auth/refresh").cookie(originalRefresh))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(API + "/auth/session").cookie(rotatedAccess))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void bearerTokenUsesPersistedRolesRatherThanGrantingAdmin() throws Exception {
        createUser("ordinary.user", UserRole.USER);
        String accessToken = apiToken("ordinary.user");

        mockMvc.perform(get(API + "/auth/session").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("USER"));

        mockMvc.perform(get(API + "/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void cachedUserSnapshotReflectsRoleMutationAfterManagerSave() throws Exception {
        User user = createUser("cached.role.user", UserRole.USER);
        String accessToken = apiToken("cached.role.user");

        mockMvc.perform(get(API + "/auth/session").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("USER"));

        user.setRoles(Set.of(UserRole.ADMIN));
        userManagerService.save(user);

        mockMvc.perform(get(API + "/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());
    }

    @Test
    void passwordResetIsSingleUseAndRevokesExistingSession() throws Exception {
        User user = createUser("reset.user", UserRole.USER);
        String accessToken = apiToken("reset.user");
        String resetToken = actionTokenAuthService.issue(
                user,
                ActionTokenPurpose.PASSWORD_RESET,
                null,
                Duration.ofHours(1)
        );

        String request = objectMapper.writeValueAsString(new ResetRequest(resetToken, NEW_PASSWORD));
        mockMvc.perform(post(API + "/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk());

        mockMvc.perform(post(API + "/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(API + "/auth/session").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        assertThat(actionTokenRepository.findAll())
                .singleElement()
                .satisfies(token -> {
                    assertThat(token.getTokenHash()).isNotEqualTo(resetToken);
                    assertThat(token.getConsumedAt()).isNotNull();
                });
    }

    @Test
    void registrationCreatesOrdinaryUserWithoutSeedCredentials() throws Exception {
        mockMvc.perform(post(API + "/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest("new.user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("new.user"));

        assertThat(userRepository.findByName("new.user"))
                .isPresent()
                .get()
                .satisfies(user -> assertThat(user.getRoles()).containsExactly(UserRole.USER));
    }

    @Test
    void administratorReceivesRealPagination() throws Exception {
        createUser("admin.user", UserRole.ADMIN);
        String accessToken = apiToken("admin.user");

        mockMvc.perform(get(API + "/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].name").value("admin.user"));
    }

    @Test
    void auditEventPersistsJsonDetailsAndRequestId() {
        User user = createUser("audit.user", UserRole.USER);
        MDC.put("requestId", "audit-request-1");
        try {
            auditEventService.record(
                    user,
                    "USER_REVIEWED",
                    "User",
                    user.getId().toString(),
                    Map.of("reason", "integration-test")
            );
        } finally {
            MDC.remove("requestId");
        }

        assertThat(auditEventRepository.findAll())
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.getRequestId()).isEqualTo("audit-request-1");
                    assertThat(event.getDetails()).containsEntry("reason", "integration-test");
                });
    }

    @Test
    void missingUserDoesNotRevealAccountExistence() throws Exception {
        mockMvc.perform(post(API + "/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest("missing.user")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials"));
    }

    private User createUser(String name, UserRole role) {
        User user = User.builder()
                .name(name)
                .password(passwordEncoder.encode(PASSWORD))
                .active(true)
                .roles(Set.of(role))
                .build();
        return userRepository.saveAndFlush(user);
    }

    private MvcResult login(String name) throws Exception {
        return mockMvc.perform(post(API + "/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest(name)))
                .andExpect(status().isOk())
                .andReturn();
    }

    private String apiToken(String name) throws Exception {
        MvcResult result = mockMvc.perform(post(API + "/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest(name)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("accessToken").asText();
    }

    private String loginRequest(String name) throws Exception {
        return objectMapper.writeValueAsString(new LoginRequest(name, PASSWORD));
    }

    private Cookie cookie(MvcResult result, String name) {
        Cookie cookie = result.getResponse().getCookie(name);
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private static MockHttpServletRequestBuilder post(String path) {
        return MockMvcRequestBuilders.post(path).contextPath(API);
    }

    private static MockHttpServletRequestBuilder get(String path) {
        return MockMvcRequestBuilders.get(path).contextPath(API);
    }

    private record LoginRequest(String name, String password) {
    }

    private record ResetRequest(String token, String newPassword) {
    }
}
