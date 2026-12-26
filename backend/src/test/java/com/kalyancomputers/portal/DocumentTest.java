package com.kalyancomputers.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

class DocumentTest extends ProjectTestBase {

    private static final byte[] PDF = "%PDF-1.7 first %%EOF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] OTHER_PDF = "%PDF-1.7 second %%EOF\n".getBytes(StandardCharsets.US_ASCII);

    @Test
    void engineerViewsOnlyPdfsOfOwnProjectsAndNeverUploads() throws Exception {
        String own = create("Own road", engineerId);
        String foreign = create("Foreign road", otherEngineerId);
        assertThat(upload(own, admin, PDF)).isEqualTo(204);
        assertThat(upload(foreign, admin, PDF)).isEqualTo(204);
        addUser("officer1", "OFFICER");
        Login officer = loginFrom(login("officer1", PASSWORD));

        MockHttpServletResponse viewed = send(authorized(get(pdfOf(own)), engineer));
        assertThat(viewed.getContentAsByteArray()).isEqualTo(PDF);
        assertThat(viewed.getContentType()).isEqualTo("application/pdf");
        assertThat(read(own + "/documents", engineer)).contains("Allotment letter").doesNotContain("drive-");
        assertThat(status(get(foreign + "/documents"), engineer)).isEqualTo(404);
        assertThat(status(get(pdfOf(foreign)), engineer)).isEqualTo(404);
        assertThat(upload(own, engineer, PDF)).isEqualTo(403);
        assertThat(tsOrder(own, engineer, "TS/1", TODAY, PDF).getStatus()).isEqualTo(403);
        assertThat(status(get(own + "/documents"), officer)).isEqualTo(403);
        // This officer has no areas
        assertThat(status(get(pdfOf(own)), officer)).isEqualTo(404);
        assertThat(status(get(pdfOf(own)), new Login("", null))).isEqualTo(401);

        // Archived, so gone for the engineer
        assertThat(status(body(put(own + "/archived"), Map.of("archived", true)), admin)).isEqualTo(204);
        assertThat(status(get(pdfOf(own)), engineer)).isEqualTo(404);
        assertThat(status(get(pdfOf(own)), admin)).isEqualTo(200);
        assertThat(upload(own, admin, PDF)).isEqualTo(409);
    }

    @Test
    void officerSeesOnlyOrdersOfOwnAreas() throws Exception {
        long sub = jdbc.queryForObject("select sub_division_id from talukas where id = ?", Long.class, talukaId);
        long division = jdbc.queryForObject("select division_id from sub_divisions where id = ?", Long.class, sub);
        long otherTaluka = insert("talukas",
                "insert into talukas (sub_division_id, name) values (" + sub + ", 'Vasad')");
        long officerId = addUser("officer1", "OFFICER");
        Login officer = loginFrom(login("officer1", PASSWORD));
        String url = create("Secret road", engineerId);
        upload(url, admin, OTHER_PDF);
        String replaced = pdfOf(url);
        upload(url, admin, PDF);
        String pdf = pdfOf(url);

        for (Map.Entry<String, Long> area : Map.of("division_id", division, "sub_division_id", sub, "taluka_id", talukaId)
                .entrySet()) {
            giveArea(officerId, area.getKey(), area.getValue());
            assertThat(send(authorized(get(pdf), officer)).getContentAsByteArray()).as(area.getKey()).isEqualTo(PDF);
            assertThat(read("/api/documents", officer)).contains("Allotment letter", "Secret road", "\"ALLOTTED\"")
                    .doesNotContain("engineer");
            assertThat(status(get(replaced), officer)).isEqualTo(404);
            assertThat(status(get(pdf.replace("/pdf", "")), officer)).isEqualTo(200);
        }
        assertThat(json.readTree(read("/api/documents", officer)).size()).isEqualTo(1);
        assertThat(status(get("/api/projects"), officer)).isEqualTo(403);
        assertThat(status(get(url), officer)).isEqualTo(403);
        assertThat(status(get(url + "/documents"), officer)).isEqualTo(403);

        // The same login loses access at once when the area is changed
        giveArea(officerId, "taluka_id", otherTaluka);
        assertHidden(pdf, officer);
        giveArea(officerId, "taluka_id", talukaId);
        assertThat(status(body(put(url + "/archived"), Map.of("archived", true)), admin)).isEqualTo(204);
        assertHidden(pdf, officer);
    }

    @Test
    void addedDocumentsAreForTheAdminOnly() throws Exception {
        String url = create("Road", engineerId);
        giveArea(addUser("officer1", "OFFICER"), "taluka_id", talukaId);
        Login officer = loginFrom(login("officer1", PASSWORD));

        for (String kind : new String[] {"BILL", "DRAWING", "REPORT", "OTHER"}) {
            assertThat(add(url, admin, kind)).as(kind).isEqualTo(204);
            String pdf = pdfOf(url);
            assertThat(send(authorized(get(pdf), admin)).getContentAsByteArray()).isEqualTo(PDF);
            assertHidden(pdf, engineer);
            assertHidden(pdf, officer);
        }
        assertThat(read(url + "/documents", engineer)).isEqualTo("[]");
        assertThat(read(url + "/documents", admin)).contains("BILL", "DRAWING", "REPORT", "OTHER");

        String pdf = pdfOf(url);
        String address = pdf.replace("/pdf", "");
        for (Login other : new Login[] {engineer, officer}) {
            assertThat(add(url, other, "BILL")).isEqualTo(403);
            assertThat(status(delete(address), other)).isEqualTo(403);
        }

        // Deleting hides it and keeps the PDF
        assertThat(status(delete(address), admin)).isEqualTo(204);
        assertThat(status(delete(address), admin)).isEqualTo(409);
        assertThat(status(get(pdf), admin)).isEqualTo(200);
        assertThat(read(address, admin)).doesNotContain("\"removedAt\":null");
        assertThat(drive.files).hasSize(4);
        assertThat(auditEvents()).contains("DOCUMENT_REMOVED");

        // Orders are added and kept with their stage only
        assertThat(add(url, admin, "TS_ORDER")).isEqualTo(400);
        upload(url, admin, PDF);
        assertThat(status(delete(pdfOf(url).replace("/pdf", "")), admin)).isEqualTo(409);
        moveBack(url, Map.of("reason", "not allotted yet"));
        assertThat(jdbc.queryForObject("select count(*) from documents where replaced_at is not null", Long.class))
                .isEqualTo(1);
        assertThat(status(body(put(url + "/archived"), Map.of("archived", true)), admin)).isEqualTo(204);
        assertThat(add(url, admin, "BILL")).isEqualTo(409);
    }

    @Test
    void onlyRealPdfsUpTo25MbAreAccepted() throws Exception {
        String url = create("Road", engineerId);
        byte[] tooLarge = Arrays.copyOf(PDF, 25 * 1024 * 1024 + 1);

        assertThat(upload(url, admin, "<html>not a pdf</html>".getBytes(StandardCharsets.US_ASCII))).isEqualTo(400);
        assertThat(upload(url, admin, "%PDF-1.7 cut off".getBytes(StandardCharsets.US_ASCII))).isEqualTo(400);
        assertThat(upload(url, admin, new byte[0])).isEqualTo(400);
        assertThat(upload(url, admin, tooLarge)).isEqualTo(413);
        assertThat(upload(create("Not allotted", null), admin, PDF)).isEqualTo(409);
        assertThat(drive.files).isEmpty();
    }

    @Test
    void tsOrderNeedsNumberDateAndPdfAfterTheHardCopy() throws Exception {
        String url = create("Road", engineerId);
        assertThat(tsOrder(url, admin, "TS/1", TODAY, PDF).getStatus()).isEqualTo(409);
        submitUntilHardCopy(url);

        assertThat(tsOrder(url, admin, " ", TODAY, PDF).getContentAsString()).contains("Enter the order number.");
        assertThat(tsOrder(url, admin, "TS/1", null, PDF).getContentAsString()).contains("Enter the order date.");
        assertThat(tsOrder(url, admin, "TS/1", TODAY, null).getContentAsString()).contains("Choose the PDF");
        assertThat(tsOrder(url, admin, "TS/1", TODAY.plusDays(1), PDF).getStatus()).isEqualTo(400);
        assertThat(tsOrder(url, admin, "TS/1", START, PDF).getStatus()).isEqualTo(400);
        assertThat(drive.files).isEmpty();

        assertThat(tsOrder(url, admin, "TS/1", TODAY, PDF).getStatus()).isEqualTo(204);
        assertThat(read(url, engineer)).contains("\"status\":\"TS_UPLOADED\"");
        assertThat(read(url + "/documents", engineer)).contains("\"orderNumber\":\"TS/1\"");
        assertThat(tsOrder(url, admin, "TS/1", TODAY, PDF).getStatus()).isEqualTo(409);
        assertThat(submit(url, admin, "DTP_SUBMITTED", TODAY)).isEqualTo(204);
    }

    @Test
    void dtpOrderNeedsItsPdfAndIsSeenLikeTheTsOrder() throws Exception {
        String url = create("Road", engineerId);
        giveArea(addUser("officer1", "OFFICER"), "taluka_id", talukaId);
        Login officer = loginFrom(login("officer1", PASSWORD));
        addUser("officer2", "OFFICER");
        Login otherOfficer = loginFrom(login("officer2", PASSWORD));
        Login otherEngineer = loginFrom(login("engineer2", PASSWORD));
        submitUntilHardCopy(url);
        assertThat(tsOrder(url, admin, "TS/1", TODAY, PDF).getStatus()).isEqualTo(204);
        assertThat(order(url, "dtp-order", admin, "DTP/1", TODAY, "DTP_Road", PDF).getStatus()).isEqualTo(409);
        assertThat(submit(url, admin, "DTP_SUBMITTED", TODAY)).isEqualTo(204);

        assertThat(order(url, "dtp-order", admin, "", TODAY, "DTP_Road", PDF).getStatus()).isEqualTo(400);
        assertThat(order(url, "dtp-order", admin, "DTP/1", null, "DTP_Road", PDF).getStatus()).isEqualTo(400);
        assertThat(order(url, "dtp-order", admin, "DTP/1", TODAY, " ", PDF).getStatus()).isEqualTo(400);
        assertThat(order(url, "dtp-order", admin, "DTP/1", TODAY, "DTP_Road", null).getStatus()).isEqualTo(400);
        for (Login other : new Login[] {engineer, officer}) {
            assertThat(order(url, "dtp-order", other, "DTP/1", TODAY, "DTP_Road", PDF).getStatus()).isEqualTo(403);
        }
        assertThat(order(url, "dtp-order", admin, "DTP/1", TODAY, "DTP_Road", OTHER_PDF).getStatus()).isEqualTo(204);

        String pdf = pdfOf(url);
        assertThat(read(url, engineer)).contains("\"status\":\"DTP_ORDER\"", "\"nextStage\":null");
        for (Login allowed : new Login[] {admin, engineer, officer}) {
            assertThat(send(authorized(get(pdf), allowed)).getContentAsByteArray()).isEqualTo(OTHER_PDF);
        }
        assertHidden(pdf, otherEngineer);
        assertHidden(pdf, otherOfficer);
        assertThat(status(delete(pdf.replace("/pdf", "")), admin)).isEqualTo(409);

        add(url, admin, "BILL");
        assertThat(drive.names).containsExactly("TS_Road.pdf", "DTP_Road.pdf", "Private BILL.pdf");

        moveBack(url, Map.of("stage", "DTP_SUBMITTED", "reason", "wrong order"));
        assertThat(status(get(pdf), engineer)).isEqualTo(404);
        assertThat(status(get(pdf), officer)).isEqualTo(404);
        assertThat(status(get(pdf), admin)).isEqualTo(200);
        assertThat(read("/api/documents", officer)).contains("TS/1").doesNotContain("DTP/1");
    }

    @Test
    void replacedPdfsAreKeptForTheAdminOnly() throws Exception {
        String url = create("Road", engineerId);
        upload(url, admin, PDF);
        String first = pdfOf(url);
        upload(url, admin, OTHER_PDF);
        String second = pdfOf(url);
        submitUntilHardCopy(url);
        tsOrder(url, admin, "TS/1", TODAY, PDF);
        String tsOrder = pdfOf(url);

        assertThat(send(authorized(get(first), admin)).getContentAsByteArray()).isEqualTo(PDF);
        assertThat(status(get(first), engineer)).isEqualTo(404);
        assertThat(status(get(second), engineer)).isEqualTo(200);

        moveBack(url, Map.of("stage", "HARD_COPY", "reason", "wrong order"));
        assertThat(status(get(tsOrder), engineer)).isEqualTo(404);
        assertThat(status(get(tsOrder), admin)).isEqualTo(200);
        assertThat(status(get(second), engineer)).isEqualTo(200);
        assertThat(read(url + "/documents", engineer)).doesNotContain("TS_ORDER");
        assertThat(read(url + "/documents", admin)).contains("TS_ORDER");

        moveBack(url, Map.of("reason", "not allotted yet"));
        assertThat(drive.files).hasSize(3);
        assertThat(jdbc.queryForObject("select count(*) from documents where replaced_at is null", Long.class)).isZero();
        assertThat(auditEvents()).filteredOn("DOCUMENT_REPLACED"::equals).hasSize(3);

        // Its documents are kept, so it can only be archived
        assertThat(read(url, admin)).contains("\"canDelete\":false");
        assertThat(status(delete(url), admin)).isEqualTo(409);
        assertThat(status(body(put(url + "/archived"), Map.of("archived", true)), admin)).isEqualTo(204);
        assertThat(status(body(put(url + "/archived"), Map.of("archived", false)), admin)).isEqualTo(204);
    }

    @Test
    void failuresLeaveNothingHalfSavedAndNoKeyInTheLogs() throws Exception {
        String url = create("Road", engineerId);
        submitUntilHardCopy(url);

        drive.full = true;
        assertThat(tsOrder(url, admin, "TS/1", TODAY, PDF).getContentAsString()).contains("Google Drive is full");
        drive.full = false;

        // Someone archives the project during the upload
        drive.duringUpload = () -> jdbc.update("update projects set archived = true");
        assertThat(tsOrder(url, admin, "TS/1", TODAY, PDF).getStatus()).isEqualTo(409);
        drive.duringUpload = null;
        jdbc.update("update projects set archived = false");
        assertThat(drive.files).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from documents", Long.class)).isZero();
        assertThat(read(url, admin)).contains("\"stagesDone\":4");

        // An access token that ended early is renewed without anyone noticing
        drive.accessTokenRejected = true;
        assertThat(tsOrder(url, admin, "TS/1", TODAY, PDF).getStatus()).isEqualTo(204);

        drive.accessTokenRejected = true;
        drive.loginEnded = true;
        MockHttpServletResponse refused = send(authorized(get(pdfOf(url)), admin));
        assertThat(refused.getStatus()).isEqualTo(503);
        assertThat(refused.getContentAsString()).contains("--connect-google-drive");
        assertThat(refused.getContentType()).startsWith("application/json");

        assertThat(allLogs()).contains("Google Drive login refused: 400 invalid_grant", "DOCUMENT_UPLOADED")
                .doesNotContain(FakeGoogleDrive.CLIENT_SECRET, FakeGoogleDrive.REFRESH_TOKEN,
                        FakeGoogleDrive.ACCESS_TOKEN, FakeGoogleDrive.UPLOAD_KEY, "%PDF");
    }

    /** Neither listed nor opened by its address, and nothing tells that it exists. */
    private void assertHidden(String pdf, Login login) throws Exception {
        assertThat(read("/api/documents", login)).isEqualTo("[]");
        assertThat(status(get(pdf), login)).isEqualTo(404);
        assertThat(status(get(pdf.replace("/pdf", "")), login)).isEqualTo(404);
        assertThat(read(pdf, login)).contains("This document does not exist or you may not see it.");
    }

    /** Replaces all areas of the officer by this one. */
    private void giveArea(long officerId, String column, long areaId) {
        jdbc.update("delete from officer_areas where user_id = ?", officerId);
        jdbc.update("insert into officer_areas (user_id, " + column + ") values (?, ?)", officerId, areaId);
    }

    private int add(String projectUrl, Login login, String kind) throws Exception {
        return status(multipart("/api/documents")
                .file(new MockMultipartFile("file", "file.pdf", "application/pdf", PDF))
                .param("projectId", String.valueOf(idOf(projectUrl))).param("kind", kind)
                .param("name", "Private " + kind), login);
    }

    private void submitUntilHardCopy(String url) throws Exception {
        for (String stage : new String[] {"SURVEY", "SOFT_COPY", "HARD_COPY"}) {
            assertThat(submit(url, engineer, stage, TODAY)).isEqualTo(204);
        }
    }

    private void moveBack(String url, Map<String, String> request) throws Exception {
        assertThat(status(body(post(url + "/move-back"), request), admin)).isEqualTo(204);
    }

    private int upload(String url, Login login, byte[] content) throws Exception {
        return status(multipart(url + "/allotment-order")
                .file(new MockMultipartFile("file", "letter.pdf", "application/pdf", content))
                .param("name", "Allotment letter"), login);
    }

    private MockHttpServletResponse tsOrder(String url, Login login, String number, LocalDate date, byte[] content)
            throws Exception {
        return order(url, "ts-order", login, number, date, "TS_Road", content);
    }

    private MockHttpServletResponse order(String url, String kind, Login login, String number, LocalDate date,
            String name, byte[] content) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart(url + "/" + kind);
        if (content != null) {
            request.file(new MockMultipartFile("file", "C:\\scans\\order.pdf", "application/pdf", content));
        }
        if (date != null) {
            request.param("date", date.toString());
        }
        request.param("number", number).param("name", name);
        return send(request.header("Authorization", "Bearer " + login.accessToken()));
    }

    /** The address of the newest PDF of this project. */
    private String pdfOf(String projectUrl) {
        return "/api/documents/" + jdbc.queryForObject("select max(id) from documents where project_id = ?",
                Long.class, idOf(projectUrl)) + "/pdf";
    }
}
