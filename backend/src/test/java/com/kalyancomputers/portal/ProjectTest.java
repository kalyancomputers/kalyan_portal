package com.kalyancomputers.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class ProjectTest extends IntegrationTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));
    private static final LocalDate START = TODAY.minusDays(40);

    private Login admin;
    private Login engineer;
    private long engineerId;
    private long otherEngineerId;
    private long talukaId;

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

    @Test
    void engineerReachesOnlyOwnProjects() throws Exception {
        String own = create("Own road", engineerId);
        String foreign = create("Foreign road", otherEngineerId);
        addUser("officer1", "OFFICER");
        Login officer = loginFrom(login("officer1", PASSWORD));

        assertThat(send(authorized(get("/api/projects"), engineer)).getContentAsString())
                .contains("Own road").doesNotContain("Foreign road");
        assertThat(status(get(foreign), engineer)).isEqualTo(404);
        assertThat(submit(foreign, engineer, "SURVEY", TODAY)).isEqualTo(404);
        assertThat(submit(own, engineer, "SURVEY", TODAY)).isEqualTo(204);

        assertThat(status(body(post("/api/projects"), project("Mine", engineerId)), engineer)).isEqualTo(403);
        assertThat(status(body(put(own), project("Mine", engineerId)), engineer)).isEqualTo(403);
        assertThat(status(get("/api/stage-timelines"), engineer)).isEqualTo(403);
        assertThat(status(get("/api/projects"), officer)).isEqualTo(403);
        assertThat(status(get(own), officer)).isEqualTo(403);

        // The previous engineer loses access at once
        assertThat(status(body(put(own), project("Own road", otherEngineerId)), admin)).isEqualTo(204);
        assertThat(status(get(own), engineer)).isEqualTo(404);
    }

    @Test
    void stagesGoInOrderWithSensibleDates() throws Exception {
        String url = create("Road", engineerId);
        assertThat(submit(url, engineer, "SOFT_COPY", TODAY)).isEqualTo(409);
        assertThat(submit(url, engineer, "SURVEY", TODAY.plusDays(1))).isEqualTo(400);
        assertThat(submit(url, engineer, "SURVEY", START.minusDays(1))).isEqualTo(400);
        assertThat(read(url, admin)).contains("\"delayedByDays\":25");

        assertThat(submit(url, engineer, "SURVEY", START.plusDays(5))).isEqualTo(204);
        assertThat(submit(url, engineer, "SURVEY", TODAY)).isEqualTo(409);
        assertThat(submit(url, engineer, "SOFT_COPY", START.plusDays(6))).isEqualTo(204);
        assertThat(submit(url, engineer, "HARD_COPY", START.plusDays(7))).isEqualTo(204);
        assertThat(read(url, engineer)).contains("\"status\":\"COMPLETED\"", "\"canSubmitNext\":false");

        assertThat(submit(url, engineer, "TS_ORDER", TODAY)).isEqualTo(403);
        assertThat(submit(url, admin, "TS_ORDER", TODAY)).isEqualTo(400);
        assertThat(submit(url, admin, "COURIER", TODAY)).isEqualTo(409);
        jdbc.update("insert into project_stages (project_id, stage, done_on, submitted_by, submitted_at)"
                + " values (?, 'TS_ORDER', ?, ?, now())", idOf(url), START.plusDays(8), engineerId);
        assertThat(submit(url, engineer, "COURIER", TODAY)).isEqualTo(403);
        assertThat(submit(url, admin, "COURIER", TODAY)).isEqualTo(204);
        assertThat(submit(url, admin, "RECEIVED", TODAY)).isEqualTo(204);
        assertThat(read(url, engineer)).contains("\"status\":\"RECEIVED\"");
    }

    @Test
    void onlyTheAdminCorrectsAndMovesBack() throws Exception {
        String url = create("Road", engineerId);
        submit(url, engineer, "SURVEY", TODAY);
        Map<String, Object> correction = Map.of("stage", "SURVEY", "doneOn", TODAY.minusDays(2).toString(),
                "reason", "typing mistake");
        Map<String, Object> moveBack = Map.of("stage", "SURVEY", "reason", "wrong project");

        assertThat(status(body(post(url + "/correct-date"), correction), engineer)).isEqualTo(403);
        assertThat(status(body(post(url + "/move-back"), moveBack), engineer)).isEqualTo(403);
        assertThat(status(body(post(url + "/correct-date"), Map.of("stage", "SURVEY", "doneOn", TODAY.toString(),
                "reason", " ")), admin)).isEqualTo(400);
        assertThat(status(body(post(url + "/correct-date"), correction), admin)).isEqualTo(204);

        // Survey is the last stage, so there is nothing to move back
        assertThat(status(body(post(url + "/move-back"), moveBack), admin)).isEqualTo(409);
        submit(url, engineer, "SOFT_COPY", TODAY);
        submit(url, engineer, "HARD_COPY", TODAY);
        assertThat(status(body(post(url + "/move-back"), moveBack), admin)).isEqualTo(204);
        assertThat(read(url, admin)).contains("\"stagesDone\":2", "\"nextStage\":\"SOFT_COPY\"");
        assertThat(submit(url, engineer, "SOFT_COPY", TODAY)).isEqualTo(204);

        assertThat(status(body(post(url + "/move-back"), Map.of("reason", "not allotted yet")), admin)).isEqualTo(204);
        assertThat(read(url, admin)).contains("\"status\":\"PENDING\"", "\"engineerId\":null");
        assertThat(status(get(url), engineer)).isEqualTo(404);
        assertThat(jdbc.queryForList("select detail from audit_log where entity_type = 'PROJECT'", String.class))
                .anyMatch(detail -> detail.contains(TODAY + " -> " + TODAY.minusDays(2) + ", reason: typing mistake"))
                .anyMatch(detail -> detail.contains(
                        "to SURVEY, removed SOFT_COPY " + TODAY + ", HARD_COPY " + TODAY + ", reason: wrong project"));
    }

    @Test
    void archivedIsReadOnlyAndOnlyPendingCanBeDeleted() throws Exception {
        String allotted = create("Road", engineerId);
        String pending = create("Later", null);
        assertThat(status(delete(allotted), admin)).isEqualTo(409);
        assertThat(status(delete(pending), admin)).isEqualTo(204);

        assertThat(status(body(put(allotted + "/archived"), Map.of("archived", true)), admin)).isEqualTo(204);
        assertThat(status(get(allotted), engineer)).isEqualTo(404);
        assertThat(submit(allotted, admin, "SURVEY", TODAY)).isEqualTo(409);
        assertThat(status(body(put(allotted + "/archived"), Map.of("archived", false)), admin)).isEqualTo(204);
        assertThat(submit(allotted, engineer, "SURVEY", TODAY)).isEqualTo(204);

        MockHttpServletResponse refused = send(authorized(delete("/api/engineers/" + engineerId), admin));
        assertThat(refused.getStatus()).isEqualTo(409);
    }

    /** Returns the address of the new project. */
    private String create(String name, Long engineer) throws Exception {
        MockHttpServletResponse response = send(authorized(body(post("/api/projects"), project(name, engineer)), admin));
        assertThat(response.getStatus()).isEqualTo(200);
        return "/api/projects/" + response.getContentAsString();
    }

    private Map<String, Object> project(String name, Long engineer) {
        Map<String, Object> project = new HashMap<>(Map.of("name", name, "talukaId", talukaId));
        if (engineer != null) {
            project.put("allottedOn", START.toString());
            project.put("engineerId", engineer);
        }
        return project;
    }

    private int submit(String url, Login login, String stage, LocalDate date) throws Exception {
        return status(body(post(url + "/stages"), Map.of("stage", stage, "doneOn", date.toString())), login);
    }

    private int status(MockHttpServletRequestBuilder request, Login login) throws Exception {
        return send(authorized(request, login)).getStatus();
    }

    private String read(String url, Login login) throws Exception {
        return send(authorized(get(url), login)).getContentAsString();
    }

    private static long idOf(String url) {
        return Long.parseLong(url.substring(url.lastIndexOf('/') + 1));
    }

    private long addUser(String name, String role) {
        jdbc.update("insert into users (username, password_hash, full_name, role) values (?, ?, ?, ?)",
                name, passwordEncoder.encode(PASSWORD), name, role);
        return jdbc.queryForObject("select id from users where username = ?", Long.class, name);
    }

    private long insert(String table, String sql) {
        jdbc.update(sql);
        return jdbc.queryForObject("select max(id) from " + table, Long.class);
    }
}
