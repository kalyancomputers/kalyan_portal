package com.kalyancomputers.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class PeopleTest extends IntegrationTest {

    private Login admin;

    @BeforeEach
    void logIn() throws Exception {
        admin = loggedIn();
    }

    @Test
    void newEngineerMustReplaceTheTemporaryPassword() throws Exception {
        String temporary = add("engineers", "jignesh", List.of());
        assertThat(add("engineers", "JIGNESH", List.of())).isNull();

        Login engineer = loginFrom(login("jignesh", temporary));
        assertThat(send(authorized(get("/api/my-areas"), engineer)).getContentAsString())
                .contains("PASSWORD_CHANGE_REQUIRED");
        assertThat(send(authorized(body(post("/api/auth/change-password"),
                Map.of("currentPassword", temporary, "newPassword", NEW_PASSWORD)), engineer)).getStatus())
                .isEqualTo(204);
        Login next = loginFrom(login("jignesh", NEW_PASSWORD));

        // Engineers cannot open the admin's lists
        assertThat(send(authorized(get("/api/engineers"), next)).getStatus()).isEqualTo(403);
        assertThat(send(authorized(get("/api/officers"), next)).getStatus()).isEqualTo(403);
        // Someone who has used the portal stays in the records
        assertThat(asAdmin(delete("/api/engineers/" + id("jignesh")))).isEqualTo(409);
        assertThat(allLogs()).contains("USER_CREATED").doesNotContain(temporary);
    }

    @Test
    void officerKeepsAtLeastOneAreaAndSeesOnlyThose() throws Exception {
        jdbc.update("delete from talukas");
        jdbc.update("delete from sub_divisions");
        jdbc.update("delete from divisions");
        long anand = insert("insert into divisions (name) values ('Anand')", "divisions");
        long kheda = insert("insert into divisions (name) values ('Kheda')", "divisions");
        long borsad = insert("insert into sub_divisions (division_id, name) values (" + anand + ", 'Borsad')",
                "sub_divisions");
        long matar = insert("insert into sub_divisions (division_id, name) values (" + kheda + ", 'Matar')",
                "sub_divisions");
        long limbasi = insert("insert into talukas (sub_division_id, name) values (" + matar + ", 'Limbasi')",
                "talukas");

        assertThat(add("officers", "officer1", List.of())).isNull();
        // Borsad lies in Anand, so it is left out
        String temporary = add("officers", "officer1",
                List.of(area("DIVISION", anand), area("SUB_DIVISION", borsad), area("TALUKA", limbasi)));
        jdbc.update("update users set must_change_password = false where username = 'officer1'");
        Login officer = loginFrom(login("officer1", temporary));
        assertThat(myAreas(officer)).contains("Anand division", "Limbasi taluka").doesNotContain("Borsad");
        assertThat(asAdmin(delete("/api/locations/talukas/" + limbasi))).isEqualTo(409);

        String url = "/api/officers/" + id("officer1");
        assertThat(asAdmin(body(put(url), details(List.of())))).isEqualTo(400);
        assertThat(myAreas(officer)).contains("Anand division");
        assertThat(asAdmin(body(put(url), details(List.of(area("SUB_DIVISION", borsad)))))).isEqualTo(204);
        assertThat(myAreas(officer)).contains("Borsad sub division").doesNotContain("Anand", "Limbasi");
        assertThat(send(authorized(get("/api/officers"), officer)).getStatus()).isEqualTo(403);
        assertThat(auditEvents()).contains("OFFICER_AREAS_CHANGED");
    }

    @Test
    void inactiveAndResetEndLogins() throws Exception {
        String first = add("engineers", "mitali", List.of());
        Login engineer = loginFrom(login("mitali", first));
        String url = "/api/engineers/" + id("mitali");

        MockHttpServletResponse reset = send(authorized(post(url + "/reset-password"), admin));
        String second = json.readTree(reset.getContentAsString()).get("temporaryPassword").asString();
        assertThat(me(engineer).getStatus()).isEqualTo(401);
        assertThat(login("mitali", first).getStatus()).isEqualTo(401);
        Login again = loginFrom(login("mitali", second));

        assertThat(asAdmin(put(url + "/active").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))).isEqualTo(204);
        assertThat(me(again).getStatus()).isEqualTo(401);
        assertThat(login("mitali", second).getStatus()).isEqualTo(401);
    }

    @Test
    void anAdminCannotBeChangedHere() throws Exception {
        for (String list : List.of("engineers", "officers")) {
            String url = "/api/" + list + "/" + id(username);
            assertThat(asAdmin(post(url + "/reset-password"))).isEqualTo(404);
            assertThat(asAdmin(delete(url))).isEqualTo(404);
        }
        assertThat(me(admin).getStatus()).isEqualTo(200);
    }

    /** Returns the temporary password, or null if the person was refused. */
    private String add(String list, String name, List<Map<String, Object>> areas) throws Exception {
        MockHttpServletResponse response = send(authorized(body(post("/api/" + list),
                Map.of("username", name, "details", details(areas))), admin));
        return response.getStatus() == 200
                ? json.readTree(response.getContentAsString()).get("temporaryPassword").asString() : null;
    }

    private static Map<String, Object> details(List<Map<String, Object>> areas) {
        return Map.of("fullName", "Test Person", "designation", "Engineer", "email", "", "phone", "98765 43210",
                "areas", areas);
    }

    private static Map<String, Object> area(String level, long id) {
        return Map.of("level", level, "id", id);
    }

    private int asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return send(authorized(request, admin)).getStatus();
    }

    private String myAreas(Login officer) throws Exception {
        MockHttpServletResponse response = send(authorized(get("/api/my-areas"), officer));
        assertThat(response.getStatus()).isEqualTo(200);
        return response.getContentAsString();
    }

    private long insert(String sql, String table) {
        jdbc.update(sql);
        return jdbc.queryForObject("select max(id) from " + table, Long.class);
    }

    private long id(String name) {
        return jdbc.queryForObject("select id from users where username = ?", Long.class, name);
    }
}
