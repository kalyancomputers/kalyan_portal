package com.kalyancomputers.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

class ProjectTest extends ProjectTestBase {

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
        assertThat(submit(url, admin, "DTP_SUBMITTED", TODAY)).isEqualTo(409);
        jdbc.update("insert into project_stages (project_id, stage, done_on, submitted_by, submitted_at)"
                + " values (?, 'TS_ORDER', ?, ?, now())", idOf(url), START.plusDays(8), engineerId);
        assertThat(submit(url, engineer, "DTP_SUBMITTED", TODAY)).isEqualTo(403);
        assertThat(submit(url, admin, "DTP_SUBMITTED", TODAY)).isEqualTo(204);
        assertThat(read(url, engineer)).contains("\"status\":\"DTP_SUBMITTED\"");
        // It needs its PDF, see DocumentTest
        assertThat(submit(url, engineer, "DTP_ORDER", TODAY)).isEqualTo(403);
        assertThat(submit(url, admin, "DTP_ORDER", TODAY)).isEqualTo(400);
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
}
