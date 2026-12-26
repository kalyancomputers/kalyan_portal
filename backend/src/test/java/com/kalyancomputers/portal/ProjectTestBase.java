package com.kalyancomputers.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

/** One taluka, an admin and two engineers, the first one logged in. */
abstract class ProjectTestBase extends IntegrationTest {

    static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));
    static final LocalDate START = TODAY.minusDays(40);

    Login admin;
    Login engineer;
    long engineerId;
    long otherEngineerId;
    long talukaId;

    @BeforeEach
    void preparePeopleAndPlace() throws Exception {
        jdbc.update("delete from talukas");
        jdbc.update("delete from sub_divisions");
        jdbc.update("delete from divisions");
        long division = insert("divisions", "insert into divisions (name) values ('Anand')");
        long sub = insert("sub_divisions",
                "insert into sub_divisions (division_id, name) values (" + division + ", 'Borsad')");
        talukaId = insert("talukas", "insert into talukas (sub_division_id, name) values (" + sub + ", 'Anklav')");
        engineerId = addUser("engineer1", "ENGINEER");
        otherEngineerId = addUser("engineer2", "ENGINEER");
        admin = loggedIn();
        engineer = loginFrom(login("engineer1", PASSWORD));
    }

    /** Returns the address of the new project. */
    String create(String name, Long engineer) throws Exception {
        MockHttpServletResponse response = send(authorized(body(post("/api/projects"), project(name, engineer)), admin));
        assertThat(response.getStatus()).isEqualTo(200);
        return "/api/projects/" + response.getContentAsString();
    }

    Map<String, Object> project(String name, Long engineer) {
        Map<String, Object> project = new HashMap<>(Map.of("name", name, "talukaId", talukaId));
        if (engineer != null) {
            project.put("allottedOn", START.toString());
            project.put("engineerId", engineer);
        }
        return project;
    }

    int submit(String url, Login login, String stage, LocalDate date) throws Exception {
        return status(body(post(url + "/stages"), Map.of("stage", stage, "doneOn", date.toString())), login);
    }

    int status(AbstractMockHttpServletRequestBuilder<?> request, Login login) throws Exception {
        return send(authorized(request, login)).getStatus();
    }

    String read(String url, Login login) throws Exception {
        return send(authorized(get(url), login)).getContentAsString();
    }

    static long idOf(String url) {
        return Long.parseLong(url.substring(url.lastIndexOf('/') + 1));
    }

    long addUser(String name, String role) {
        jdbc.update("insert into users (username, password_hash, full_name, role) values (?, ?, ?, ?)",
                name, passwordEncoder.encode(PASSWORD), name, role);
        return jdbc.queryForObject("select id from users where username = ?", Long.class, name);
    }

    long insert(String table, String sql) {
        jdbc.update(sql);
        return jdbc.queryForObject("select max(id) from " + table, Long.class);
    }
}
