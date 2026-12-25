package com.kalyancomputers.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/" + TestDatabaseGuard.TEST_DATABASE
                + "?createDatabaseIfNotExist=true",
        "portal.auth.jwt-secret=only-for-tests-0123456789-0123456789",
        "portal.log-dir=" + AuthTest.LOG_DIR})
@AutoConfigureMockMvc
class AuthTest {

    static final String LOG_DIR = "target/test-logs";
    private static final String PASSWORD = "Correct-Horse-91";
    private static final String NEW_PASSWORD = "Battery-Staple-37";

    @TestConfiguration
    static class Config {

        @Bean
        static TestDatabaseGuard testDatabaseGuard() {
            return new TestDatabaseGuard();
        }

        @Bean
        AdminOnlyController adminOnlyController() {
            return new AdminOnlyController();
        }
    }

    /** Stands in for the admin screens that come in later steps. */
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
        jdbc.update("delete from audit_log");
        jdbc.update("delete from refresh_tokens");
        jdbc.update("delete from users");
        username = "u" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("insert into users (username, password_hash, full_name, role) values (?, ?, 'Test User', 'ADMIN')",
                username, passwordEncoder.encode(PASSWORD));
    }

    // 1. Login

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "OFFICER", "ENGINEER"})
    void everyRoleCanLogIn(String role) throws Exception {
        updateUser("role = '" + role + "'");
        Login login = loggedIn();
        MockHttpServletResponse me = me(login);
        assertThat(me.getStatus()).isEqualTo(200);
        assertThat(json.readTree(me.getContentAsString()).get("role").asString()).isEqualTo(role);
        assertThat(login.cookie.isHttpOnly()).isTrue();
        assertThat(login.cookie.getSecure()).isTrue();
        assertThat(login.cookie.getAttribute("SameSite")).isEqualTo("Strict");
        assertThat(auditEvents()).containsExactly("LOGIN_SUCCEEDED");
    }

    @Test
    void wrongPasswordAndDisabledUserAreRefused() throws Exception {
        assertThat(login(username, "Wrong-Password-1").getStatus()).isEqualTo(401);
        updateUser("enabled = false");
        assertThat(login(username, PASSWORD).getStatus()).isEqualTo(401);
        assertThat(auditEvents()).containsExactly("LOGIN_FAILED", "LOGIN_FAILED");
    }

    @Test
    void fiveFailuresBlockTheUser() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(login(username, "Wrong-Password-1").getStatus()).isEqualTo(401);
        }
        assertThat(login(username, PASSWORD).getStatus()).isEqualTo(429);
    }

    // 2. Tokens

    @Test
    void refreshRotatesAndReuseEndsTheLogin() throws Exception {
        Login first = loggedIn();
        MockHttpServletResponse refreshed = refresh(first);
        assertThat(refreshed.getStatus()).isEqualTo(200);
        Login second = loginFrom(refreshed);
        assertThat(second.cookie.getValue()).isNotEqualTo(first.cookie.getValue());
        assertThat(me(second).getStatus()).isEqualTo(200);

        assertThat(refresh(first).getStatus()).isEqualTo(401);
        assertThat(refresh(second).getStatus()).isEqualTo(401);
        assertThat(me(second).getStatus()).isEqualTo(401);
        assertThat(auditEvents()).contains("REFRESH_TOKEN_REUSED");
    }

    @Test
    void tamperedAccessTokenIsRefused() throws Exception {
        Login login = loggedIn();
        String[] parts = login.accessToken.split("\\.");
        char changed = parts[1].charAt(10) == 'A' ? 'B' : 'A';
        String payload = parts[1].substring(0, 10) + changed + parts[1].substring(11);
        Login tampered = new Login(parts[0] + "." + payload + "." + parts[2], login.cookie);
        assertThat(me(login).getStatus()).isEqualTo(200);
        assertThat(me(tampered).getStatus()).isEqualTo(401);
    }

    // 3. Access

    @Test
    void loginAndTheRightRoleAreRequired() throws Exception {
        MockHttpServletResponse anonymous = send(get("/api/test/admin"));
        assertThat(anonymous.getStatus()).isEqualTo(401);
        assertThat(json.readTree(anonymous.getContentAsString()).get("requestId").asString())
                .isNotBlank().isEqualTo(anonymous.getHeader("X-Request-Id"));

        Login login = loggedIn();
        assertThat(send(authorized(get("/api/test/admin"), login)).getStatus()).isEqualTo(200);
        for (String role : List.of("OFFICER", "ENGINEER")) {
            updateUser("role = '" + role + "'");
            assertThat(send(authorized(get("/api/test/admin"), login)).getStatus()).isEqualTo(403);
        }
    }

    @Test
    void temporaryPasswordCanOnlyBeChanged() throws Exception {
        updateUser("must_change_password = true");
        Login login = loggedIn();
        MockHttpServletResponse refused = send(authorized(get("/api/test/admin"), login));
        assertThat(refused.getStatus()).isEqualTo(403);
        assertThat(refused.getContentAsString()).contains("PASSWORD_CHANGE_REQUIRED");

        assertThat(changePassword(login).getStatus()).isEqualTo(204);
        Login next = loginFrom(login(username, NEW_PASSWORD));
        assertThat(send(authorized(get("/api/test/admin"), next)).getStatus()).isEqualTo(200);
    }

    // 4. Logout and password change

    @Test
    void logoutEndsTheLogin() throws Exception {
        Login login = loggedIn();
        assertThat(send(post("/api/auth/logout").cookie(login.cookie)).getStatus()).isEqualTo(204);
        assertThat(me(login).getStatus()).isEqualTo(401);
        assertThat(refresh(login).getStatus()).isEqualTo(401);
    }

    @Test
    void passwordChangeEndsEveryLogin() throws Exception {
        Login here = loggedIn();
        Login elsewhere = loggedIn();
        assertThat(changePassword(here).getStatus()).isEqualTo(204);
        for (Login login : List.of(here, elsewhere)) {
            assertThat(me(login).getStatus()).isEqualTo(401);
            assertThat(refresh(login).getStatus()).isEqualTo(401);
        }
        assertThat(login(username, PASSWORD).getStatus()).isEqualTo(401);
        assertThat(login(username, NEW_PASSWORD).getStatus()).isEqualTo(200);
    }

    // 5. Logs

    @Test
    void passwordsAndTokensAreNotLogged() throws Exception {
        String wrongPassword = "Wrong-Password-1";
        login(username, wrongPassword);
        login(PASSWORD, wrongPassword);
        send(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"x\",\"password\":" + wrongPassword));
        Login first = loggedIn();
        Login second = loginFrom(refresh(first));
        me(second);
        me(new Login(second.accessToken + "x", second.cookie));
        changePassword(second);
        refresh(first);
        Login third = loginFrom(login(username, NEW_PASSWORD));
        send(post("/api/auth/logout").cookie(third.cookie));

        String logs = allLogs();
        // Proves that the files really hold this test's lines
        assertThat(logs).contains("[" + username + "]", "LOGIN_FAILED", "PASSWORD_CHANGED", "LOGOUT",
                "POST /api/auth/login 200");
        String hash = jdbc.queryForObject("select password_hash from users", String.class);
        assertThat(Stream.of(PASSWORD, NEW_PASSWORD, wrongPassword, hash,
                first.accessToken, second.accessToken, third.accessToken,
                first.cookie.getValue(), second.cookie.getValue(), third.cookie.getValue())
                .filter(logs::contains).count()).as("secrets found in the logs").isZero();
    }

    // 6. First admin

    @Test
    void firstAdminIsCreatedOnceAndCanBeReset() throws Exception {
        jdbc.update("delete from users");
        assertThatThrownBy(() -> adminAccounts.create("Owner", "short")).isInstanceOf(IllegalArgumentException.class);
        adminAccounts.create("Owner", PASSWORD);
        assertThatThrownBy(() -> adminAccounts.create("Owner", PASSWORD)).isInstanceOf(IllegalStateException.class);
        Login admin = loginFrom(login("kc", PASSWORD));
        assertThat(send(authorized(get("/api/test/admin"), admin)).getStatus()).isEqualTo(200);

        adminAccounts.resetPassword(NEW_PASSWORD);
        assertThat(me(admin).getStatus()).isEqualTo(401);
        assertThat(login("kc", PASSWORD).getStatus()).isEqualTo(401);
        assertThat(login("kc", NEW_PASSWORD).getStatus()).isEqualTo(200);
        assertThat(auditEvents()).contains("ADMIN_CREATED", "ADMIN_PASSWORD_RESET");
    }

    // Helpers

    record Login(String accessToken, Cookie cookie) {
    }

    private Login loggedIn() throws Exception {
        return loginFrom(login(username, PASSWORD));
    }

    private Login loginFrom(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(200);
        return new Login(json.readTree(response.getContentAsString()).get("accessToken").asString(),
                response.getCookie("refresh_token"));
    }

    private MockHttpServletResponse login(String name, String password) throws Exception {
        return send(body(post("/api/auth/login"), Map.of("username", name, "password", password)));
    }

    private MockHttpServletResponse refresh(Login login) throws Exception {
        return send(post("/api/auth/refresh").cookie(login.cookie));
    }

    private MockHttpServletResponse me(Login login) throws Exception {
        return send(authorized(get("/api/auth/me"), login));
    }

    private MockHttpServletResponse changePassword(Login login) throws Exception {
        return send(authorized(body(post("/api/auth/change-password"),
                Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD)), login));
    }

    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Map<String, String> body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    private static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, Login login) {
        return request.header("Authorization", "Bearer " + login.accessToken);
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    private void updateUser(String assignment) {
        jdbc.update("update users set " + assignment + " where username = ?", username);
    }

    private List<String> auditEvents() {
        return jdbc.queryForList("select event from audit_log order by id", String.class);
    }

    private static String allLogs() throws IOException {
        StringBuilder all = new StringBuilder();
        try (Stream<Path> files = Files.list(Path.of(LOG_DIR))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".log")).toList()) {
                all.append(Files.readString(file));
            }
        }
        return all.toString();
    }
}
