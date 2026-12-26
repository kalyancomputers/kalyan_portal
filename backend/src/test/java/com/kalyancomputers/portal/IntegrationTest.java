package com.kalyancomputers.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.kalyancomputers.portal.auth.AdminAccountService;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/" + TestDatabaseGuard.TEST_DATABASE
                + "?createDatabaseIfNotExist=true",
        "portal.auth.jwt-secret=only-for-tests-0123456789-0123456789",
        "portal.log-dir=" + IntegrationTest.LOG_DIR})
@AutoConfigureMockMvc
abstract class IntegrationTest {

    static final String LOG_DIR = "target/test-logs";
    static final String PASSWORD = "Correct-Horse-91";
    /** One for all tests, because they share one running portal. */
    static final FakeGoogleDrive drive = new FakeGoogleDrive();
    static final String NEW_PASSWORD = "Battery-Staple-37";

    /** Also keeps the settings in application-local.yml from being used. */
    @DynamicPropertySource
    static void useFakeGoogleDrive(DynamicPropertyRegistry registry) {
        registry.add("portal.google-drive.client-id", () -> "test-client");
        registry.add("portal.google-drive.client-secret", () -> FakeGoogleDrive.CLIENT_SECRET);
        registry.add("portal.google-drive.refresh-token", () -> FakeGoogleDrive.REFRESH_TOKEN);
        registry.add("portal.google-drive.api-url", drive::url);
        registry.add("portal.google-drive.token-url", () -> drive.url() + "/token");
    }

    @TestConfiguration
    static class Config {

        @Bean
        static TestDatabaseGuard testDatabaseGuard() {
            return new TestDatabaseGuard();
        }
    }

    /** Stands in for an admin screen. Found by component scanning. */
    @RestController
    static class AdminOnlyController {

        @GetMapping("/api/test/admin")
        @PreAuthorize("hasRole('ADMIN')")
        String admin() {
            return "ok";
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    JsonMapper json;
    @Autowired
    PasswordEncoder passwordEncoder;
    @Autowired
    AdminAccountService adminAccounts;

    /** A new user, and so a new lockout counter, for every test. */
    String username;

    @BeforeEach
    void createUser() {
        assertThat(jdbc.queryForObject("select database()", String.class)).isEqualTo(TestDatabaseGuard.TEST_DATABASE);
        drive.reset();
        jdbc.update("delete from audit_log");
        jdbc.update("delete from refresh_tokens");
        jdbc.update("delete from document_links");
        jdbc.update("delete from documents");
        jdbc.update("delete from project_stages");
        jdbc.update("delete from projects");
        jdbc.update("delete from officer_areas");
        jdbc.update("delete from users");
        username = "u" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("insert into users (username, password_hash, full_name, role) values (?, ?, 'Test User', 'ADMIN')",
                username, passwordEncoder.encode(PASSWORD));
    }

    record Login(String accessToken, Cookie cookie) {
    }

    Login loggedIn() throws Exception {
        return loginFrom(login(username, PASSWORD));
    }

    Login loginFrom(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(200);
        return new Login(json.readTree(response.getContentAsString()).get("accessToken").asString(),
                response.getCookie("refresh_token"));
    }

    MockHttpServletResponse login(String name, String password) throws Exception {
        return send(body(post("/api/auth/login"), Map.of("username", name, "password", password)));
    }

    MockHttpServletResponse refresh(Login login) throws Exception {
        return send(post("/api/auth/refresh").cookie(login.cookie));
    }

    MockHttpServletResponse me(Login login) throws Exception {
        return send(authorized(get("/api/auth/me"), login));
    }

    MockHttpServletResponse changePassword(Login login) throws Exception {
        return send(authorized(body(post("/api/auth/change-password"),
                Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD)), login));
    }

    MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Map<String, ?> body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    static AbstractMockHttpServletRequestBuilder<?> authorized(
            AbstractMockHttpServletRequestBuilder<?> request, Login login) {
        return request.header("Authorization", "Bearer " + login.accessToken);
    }

    MockHttpServletResponse send(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    void updateUser(String assignment) {
        jdbc.update("update users set " + assignment + " where username = ?", username);
    }

    List<String> auditEvents() {
        return jdbc.queryForList("select event from audit_log order by id", String.class);
    }

    static String allLogs() throws IOException {
        StringBuilder all = new StringBuilder();
        try (Stream<Path> files = Files.list(Path.of(LOG_DIR))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".log")).toList()) {
                all.append(Files.readString(file));
            }
        }
        return all.toString();
    }
}
