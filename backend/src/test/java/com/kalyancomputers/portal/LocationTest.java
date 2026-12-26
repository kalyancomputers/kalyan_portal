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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

class LocationTest extends IntegrationTest {

    private static final String URL = "/api/locations";

    private Login login;

    @BeforeEach
    void logInWithoutAreas() throws Exception {
        jdbc.update("delete from talukas");
        jdbc.update("delete from sub_divisions");
        jdbc.update("delete from divisions");
        login = loggedIn();
    }

    @Test
    void adminManagesAreas() throws Exception {
        assertThat(change(post(URL + "/divisions"), "Anand")).isEqualTo(204);
        String division = URL + "/divisions/" + areas().get(0).get("id").asLong();
        assertThat(change(post(division + "/sub-divisions"), "Borsad")).isEqualTo(204);
        String subDivision = URL + "/sub-divisions/" + areas().at("/0/subDivisions/0/id").asLong();
        assertThat(change(post(subDivision + "/talukas"), " Anklav ")).isEqualTo(204);
        assertThat(areas().at("/0/subDivisions/0/talukas/0/name").asString()).isEqualTo("Anklav");

        // The same name again, also with other capitals
        assertThat(change(post(URL + "/divisions"), "ANAND")).isEqualTo(409);
        assertThat(change(put(division), "Anand North")).isEqualTo(204);
        assertThat(areas().at("/0/name").asString()).isEqualTo("Anand North");

        // Nothing is deleted while something is still under it
        assertThat(send(authorized(delete(division), login)).getStatus()).isEqualTo(409);
        assertThat(send(authorized(delete(subDivision), login)).getStatus()).isEqualTo(409);
        String taluka = URL + "/talukas/" + areas().at("/0/subDivisions/0/talukas/0/id").asLong();
        for (String url : List.of(taluka, subDivision, division)) {
            assertThat(send(authorized(delete(url), login)).getStatus()).isEqualTo(204);
        }
        assertThat(areas().size()).isZero();
        assertThat(auditEvents()).contains("LOCATION_CREATED", "LOCATION_RENAMED", "LOCATION_DELETED");
    }

    @Test
    void otherRolesAreRefused() throws Exception {
        for (String role : List.of("OFFICER", "ENGINEER")) {
            updateUser("role = '" + role + "'");
            assertThat(send(authorized(get(URL), login)).getStatus()).isEqualTo(403);
            assertThat(change(post(URL + "/divisions"), "Anand")).isEqualTo(403);
        }
        assertThat(jdbc.queryForObject("select count(*) from divisions", Integer.class)).isZero();
    }

    private int change(MockHttpServletRequestBuilder request, String name) throws Exception {
        return send(authorized(body(request, Map.of("name", name)), login)).getStatus();
    }

    private JsonNode areas() throws Exception {
        return json.readTree(send(authorized(get(URL), login)).getContentAsString());
    }
}
