package com.kalyancomputers.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

class SharingTest extends ProjectTestBase {

    private static final byte[] PDF = "%PDF-1.7 shared %%EOF".getBytes(StandardCharsets.US_ASCII);

    private String project;
    private long billId;

    @BeforeEach
    void addBill() throws Exception {
        project = create("Hidden road name", engineerId);
        billId = add("BILL");
    }

    @Test
    void linkOpensItsPdfWithoutALoginUntilItEnds() throws Exception {
        String viewOnly = share(billId, false);
        String download = share(billId, true);

        MockHttpServletResponse opened = open(viewOnly);
        assertThat(opened.getContentAsByteArray()).isEqualTo(PDF);
        assertThat(opened.getContentType()).isEqualTo("application/pdf");
        assertThat(describe(viewOnly)).contains("Private BILL", "\"mayDownload\":false", "\"fileName\":null")
                .doesNotContain("KC-", "Hidden road name", "engineer");
        assertThat(describe(download)).contains("\"mayDownload\":true", "bill.pdf");
        assertThat(read("/api/document-links", admin)).contains("\"timesOpened\":1", "\"timesOpened\":0");

        assertThat(open("wrong").getStatus()).isEqualTo(404);
        jdbc.update("update document_links set valid_until = utc_timestamp(6) - interval 1 second where may_download");
        assertRefused(download, "This link has expired.");
        assertThat(status(post("/api/document-links/" + idOfLink(false) + "/revoke"), admin)).isEqualTo(204);
        assertThat(status(post("/api/document-links/" + idOfLink(false) + "/revoke"), admin)).isEqualTo(409);
        assertRefused(viewOnly, "This link was revoked");
        assertThat(auditEvents()).contains("LINK_CREATED", "LINK_REVOKED");
    }

    @Test
    void linkStopsWhenItsDocumentIsNoLongerInUse() throws Exception {
        String bill = share(billId, true);
        long orderId = addAllotmentOrder();
        String order = share(orderId, true);
        assertThat(open(order).getStatus()).isEqualTo(200);

        assertThat(status(body(put(project + "/archived"), Map.of("archived", true)), admin)).isEqualTo(204);
        assertRefused(bill, "no longer available");
        assertThat(create(billId, inIndia().plusDays(1), admin).getStatus()).isEqualTo(409);
        assertThat(status(body(put(project + "/archived"), Map.of("archived", false)), admin)).isEqualTo(204);
        assertThat(open(bill).getStatus()).isEqualTo(200);

        assertThat(status(delete("/api/documents/" + billId), admin)).isEqualTo(204);
        assertRefused(bill, "no longer available");
        addAllotmentOrder();
        assertRefused(order, "no longer available");
        for (long old : new long[] {billId, orderId}) {
            assertThat(create(old, inIndia().plusDays(1), admin).getStatus()).isEqualTo(409);
        }
    }

    @Test
    void onlyTheAdminManagesLinksAndForSevenDaysAtMost() throws Exception {
        share(billId, false);
        String revoke = "/api/document-links/" + idOfLink(false) + "/revoke";
        addUser("officer1", "OFFICER");
        Login officer = loginFrom(login("officer1", PASSWORD));
        for (Login other : new Login[] {engineer, officer}) {
            assertThat(status(get("/api/document-links"), other)).isEqualTo(403);
            assertThat(create(billId, inIndia().plusDays(1), other).getStatus()).isEqualTo(403);
            assertThat(status(post(revoke), other)).isEqualTo(403);
        }
        assertThat(send(get("/api/document-links")).getStatus()).isEqualTo(401);
        assertThat(send(post("/api/document-links")).getStatus()).isEqualTo(401);
        assertThat(send(post(revoke)).getStatus()).isEqualTo(401);

        assertThat(create(billId, inIndia().plusDays(7).minusMinutes(5), admin).getStatus()).isEqualTo(200);
        assertThat(create(billId, inIndia().plusDays(7).plusMinutes(5), admin).getContentAsString())
                .contains("7 days at most");
        assertThat(create(billId, inIndia().minusMinutes(5), admin).getContentAsString()).contains("already over");
    }

    @Test
    void secretIsNeitherStoredNorLogged() throws Exception {
        String token = share(billId, true);
        describe(token);
        open(token);
        drive.loginEnded = true;
        drive.accessTokenRejected = true;
        MockHttpServletResponse failed = open(token);
        assertThat(failed.getStatus()).isEqualTo(503);
        assertThat(failed.getContentAsString()).contains("try again later").doesNotContain("google");
        assertThat(status(post("/api/document-links/" + idOfLink(true) + "/revoke"), admin)).isEqualTo(204);
        open(token);

        assertThat(token).hasSize(43);
        assertThat(read("/api/document-links", admin)).contains("Contractor").doesNotContain(token, "token");
        assertThat(jdbc.queryForList("select * from document_links").toString()).doesNotContain(token);
        assertThat(jdbc.queryForList("select * from audit_log").toString()).contains("Contractor").doesNotContain(token);
        assertThat(allLogs()).contains("LINK_CREATED", "LINK_OPENED", "LINK_REFUSED", "LINK_REVOKED")
                .doesNotContain(token);
    }

    private static LocalDateTime inIndia() {
        return LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
    }

    private MockHttpServletResponse create(long documentId, LocalDateTime validUntil, Login login) throws Exception {
        return send(authorized(body(post("/api/document-links"), Map.of("documentId", documentId, "note", "Contractor",
                "validUntil", validUntil.toString(), "mayDownload", false)), login));
    }

    /** Returns the secret of the new link. */
    private String share(long documentId, boolean mayDownload) throws Exception {
        MockHttpServletResponse response = send(authorized(body(post("/api/document-links"),
                Map.of("documentId", documentId, "note", "Contractor", "validUntil",
                        inIndia().plusDays(1).toString(), "mayDownload", mayDownload)), admin));
        assertThat(response.getStatus()).isEqualTo(200);
        return json.readTree(response.getContentAsString()).get("token").asString();
    }

    /** Without a login. */
    private MockHttpServletResponse open(String token) throws Exception {
        return send(body(post("/api/shared-document/pdf"), Map.of("token", token)));
    }

    private String describe(String token) throws Exception {
        return send(body(post("/api/shared-document"), Map.of("token", token))).getContentAsString();
    }

    private void assertRefused(String token, String reason) throws Exception {
        MockHttpServletResponse refused = open(token);
        assertThat(refused.getStatus()).isEqualTo(410);
        assertThat(refused.getContentAsString()).contains(reason);
        assertThat(describe(token)).contains(reason).doesNotContain("Private BILL");
    }

    private long idOfLink(boolean mayDownload) {
        return jdbc.queryForObject("select max(id) from document_links where may_download = ?", Long.class,
                mayDownload);
    }

    private long add(String kind) throws Exception {
        assertThat(status(multipart("/api/documents")
                .file(new MockMultipartFile("file", "bill.pdf", "application/pdf", PDF))
                .param("projectId", String.valueOf(idOf(project))).param("kind", kind)
                .param("name", "Private " + kind), admin)).isEqualTo(204);
        return newestDocument();
    }

    private long addAllotmentOrder() throws Exception {
        assertThat(status(multipart(project + "/allotment-order")
                .file(new MockMultipartFile("file", "letter.pdf", "application/pdf", PDF))
                .param("name", "Allotment letter"), admin)).isEqualTo(204);
        return newestDocument();
    }

    private long newestDocument() {
        return jdbc.queryForObject("select max(id) from documents", Long.class);
    }
}
