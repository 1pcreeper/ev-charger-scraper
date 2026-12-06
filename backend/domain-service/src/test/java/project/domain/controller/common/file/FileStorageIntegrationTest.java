package project.domain.controller.common.file;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import project.domain.model.entity.FileAsset;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.FileStatus;
import project.domain.model.entity.enums.UserRole;
import project.domain.repository.AuditEventRepository;
import project.domain.repository.AuthActionTokenRepository;
import project.domain.repository.AuthSessionRepository;
import project.domain.repository.FileAssetRepository;
import project.domain.repository.UserRepository;
import project.domain.service.common.RootUserService;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FileStorageIntegrationTest {
    private static final String API = "/api/v1";
    private static final String ROOT_PASSWORD = "RootPassword1";
    private static final String USER_PASSWORD = "UserPassword1";
    private static final byte[] PDF_BYTES = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.UTF_8);
    private static final EmbeddedPostgres POSTGRES = startPostgres();

    @TempDir
    static Path storageRoot;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", FileStorageIntegrationTest::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.liquibase.contexts", () -> "no-postgis");
        registry.add("evboy.scraper.scheduling-enabled", () -> false);
        registry.add("bootstrap.predefined-users.enabled", () -> false);
        registry.add("jwt.secret", () -> "0123456789012345678901234567890123456789012345678901234567890123");
        registry.add("auth.cookie.secure", () -> false);
        registry.add("bootstrap.root.password", () -> ROOT_PASSWORD);
        registry.add("file-storage.root", storageRoot::toString);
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
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FileAssetRepository fileAssetRepository;

    @Autowired
    private AuthSessionRepository authSessionRepository;

    @Autowired
    private AuthActionTokenRepository actionTokenRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private RootUserService rootUserService;

    @BeforeEach
    void cleanFilesAndSessions() throws Exception {
        auditEventRepository.deleteAll();
        fileAssetRepository.deleteAll();
        actionTokenRepository.deleteAll();
        authSessionRepository.deleteAll();
        try (var paths = Files.list(storageRoot)) {
            for (Path path : paths.toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    @Test
    void rootBootstrapIsIdempotentAndRestoresRequiredAdminState() {
        User root = userRepository.findById(RootUserService.ROOT_USER_ID).orElseThrow();
        assertThat(root.getName()).isEqualTo("root");
        assertThat(root.getRoles()).contains(UserRole.ADMIN);
        assertThat(root.isActive()).isTrue();
        assertThat(passwordEncoder.matches(ROOT_PASSWORD, root.getPassword())).isTrue();
        String originalPasswordHash = root.getPassword();

        root.setActive(false);
        root.setRoles(Set.of(UserRole.USER));
        userRepository.saveAndFlush(root);
        rootUserService.initialize();
        rootUserService.initialize();

        User restored = userRepository.findById(RootUserService.ROOT_USER_ID).orElseThrow();
        assertThat(restored.isActive()).isTrue();
        assertThat(restored.getRoles()).contains(UserRole.ADMIN);
        assertThat(restored.getPassword()).isEqualTo(originalPasswordHash);
        assertThat(userRepository.findByName("root")).isPresent();
    }

    @Test
    void uploadDownloadAndDeleteKeepMetadataAndBytesConsistent() throws Exception {
        String rootToken = apiToken("root", ROOT_PASSWORD);
        MvcResult upload = uploadPdf(rootToken);
        JsonNode body = objectMapper.readTree(upload.getResponse().getContentAsString()).path("data");
        long fileId = body.path("id").asLong();
        long version = body.path("version").asLong();

        assertThat(storedFileCount()).isEqualTo(1);
        FileAsset metadata = fileAssetRepository.findById(fileId).orElseThrow();
        assertThat(metadata.getSha256()).hasSize(64);
        assertThat(metadata.getOwner().getId()).isZero();

        mockMvc.perform(get(API + "/files/{id}/content", fileId)
                        .contextPath(API)
                        .header(HttpHeaders.AUTHORIZATION, bearer(rootToken)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(PDF_BYTES));

        User ordinary = User.builder()
                .name("file.reader")
                .password(passwordEncoder.encode(USER_PASSWORD))
                .active(true)
                .roles(Set.of(UserRole.USER))
                .build();
        userRepository.saveAndFlush(ordinary);
        String ordinaryToken = apiToken("file.reader", USER_PASSWORD);
        mockMvc.perform(get(API + "/files/{id}/content", fileId)
                        .contextPath(API)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ordinaryToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete(API + "/files/{id}", fileId)
                        .contextPath(API)
                        .header(HttpHeaders.AUTHORIZATION, bearer(rootToken))
                        .param("expectedVersion", String.valueOf(version)))
                .andExpect(status().isOk());

        assertThat(fileAssetRepository.findById(fileId).orElseThrow().getStatus())
                .isEqualTo(FileStatus.DELETED);
        assertThat(storedFileCount()).isZero();
        mockMvc.perform(get(API + "/files/{id}/content", fileId)
                        .contextPath(API)
                        .header(HttpHeaders.AUTHORIZATION, bearer(rootToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadRejectsContentThatDoesNotMatchItsDeclaredImageType() throws Exception {
        String rootToken = apiToken("root", ROOT_PASSWORD);
        MockMultipartFile upload = new MockMultipartFile(
                "file",
                "fake.png",
                MediaType.IMAGE_PNG_VALUE,
                "not-an-image".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(MockMvcRequestBuilders.multipart(API + "/files")
                        .file(upload)
                        .param("purpose", "PROFILE")
                        .contextPath(API)
                        .header(HttpHeaders.AUTHORIZATION, bearer(rootToken)))
                .andExpect(status().isBadRequest());

        assertThat(fileAssetRepository.count()).isZero();
        assertThat(storedFileCount()).isZero();
    }

    @Test
    void schemaUsesNativeEnumsExceptForUserRoles() {
        assertThat(columnType("auth_action_tokens", "purpose")).isEqualTo("USER-DEFINED");
        assertThat(columnType("file_assets", "media_kind")).isEqualTo("USER-DEFINED");
        assertThat(columnType("file_assets", "purpose")).isEqualTo("USER-DEFINED");
        assertThat(columnType("file_assets", "status")).isEqualTo("USER-DEFINED");
        assertThat(columnType("user_roles", "role")).isEqualTo("character varying");
    }

    private MvcResult uploadPdf(String accessToken) throws Exception {
        MockMultipartFile upload = new MockMultipartFile(
                "file",
                "report.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                PDF_BYTES
        );
        return mockMvc.perform(MockMvcRequestBuilders.multipart(API + "/files")
                        .file(upload)
                        .param("purpose", "DOCUMENT")
                        .contextPath(API)
                        .header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.originalFilename").value("report.pdf"))
                .andExpect(jsonPath("$.data.mediaKind").value("PDF"))
                .andExpect(jsonPath("$.data.status").value("READY"))
                .andReturn();
    }

    private String apiToken(String name, String password) throws Exception {
        MvcResult result = mockMvc.perform(post(API + "/auth/token")
                        .contextPath(API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(name, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data")
                .path("accessToken")
                .asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String columnType(String table, String column) {
        return jdbcTemplate.queryForObject(
                "SELECT data_type FROM information_schema.columns WHERE table_name = ? AND column_name = ?",
                String.class,
                table,
                column
        );
    }

    private int storedFileCount() throws Exception {
        try (var paths = Files.list(storageRoot)) {
            return (int) paths.count();
        }
    }

    private record LoginRequest(String name, String password) {
    }
}
