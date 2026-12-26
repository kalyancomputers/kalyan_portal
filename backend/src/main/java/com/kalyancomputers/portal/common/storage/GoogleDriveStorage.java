package com.kalyancomputers.portal.common.storage;

import com.kalyancomputers.portal.common.logging.LogText;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps the files in the agency's Google Drive: one main folder with one folder per project.
 * It never shares a file, so all of them stay "Restricted".
 * Only Google's status and error code are logged, never its answers, addresses or keys.
 */
@Component
class GoogleDriveStorage implements FileStorage {

    private static final Logger log = LoggerFactory.getLogger(GoogleDriveStorage.class);
    private static final String MAIN_FOLDER = "Kalyan Portal";
    private static final String FOLDER_TYPE = "application/vnd.google-apps.folder";
    /** Marks our folders, so that they are found again after someone renames or moves them. */
    private static final String FOLDER_MARK = "portalFolder";
    private static final Duration FOR_SMALL_CALLS = Duration.ofSeconds(20);
    /** Enough for 25 MB on a slow line. */
    private static final Duration FOR_FILES = Duration.ofMinutes(5);
    private static final Duration RENEW_BEFORE_END = Duration.ofMinutes(1);

    private final GoogleDriveProperties settings;
    private final JsonMapper json;
    private final Clock clock;
    private final RestClient calls = client(FOR_SMALL_CALLS);
    private final RestClient transfers = client(FOR_FILES);

    private String accessToken;
    private Instant accessTokenEnd = Instant.MIN;

    GoogleDriveStorage(GoogleDriveProperties settings, JsonMapper json, Clock clock) {
        this.settings = settings;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public String save(String folder, String fileName, Resource pdf) {
        String folderId = findOrCreateFolder(folder);
        URI uploadAddress = call("start upload", token -> calls.post()
                .uri(settings.apiUrl() + "/upload/drive/v3/files?uploadType=resumable&fields=id")
                .headers(headers -> headers.setBearerAuth(token))
                .header("X-Upload-Content-Type", MediaType.APPLICATION_PDF_VALUE)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", fileName, "mimeType", MediaType.APPLICATION_PDF_VALUE,
                        "parents", List.of(folderId)))
                .retrieve().toBodilessEntity().getHeaders().getLocation());
        return call("upload", token -> transfers.put().uri(uploadAddress)
                .contentType(MediaType.APPLICATION_PDF).body(pdf)
                .retrieve().requiredBody(JsonNode.class).required("id").asString());
    }

    @Override
    public byte[] read(String id) {
        return call("read", token -> transfers.get()
                .uri(settings.apiUrl() + "/drive/v3/files/{id}?alt=media", id)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve().requiredBody(byte[].class));
    }

    @Override
    public void delete(String id) {
        call("delete", token -> calls.delete().uri(settings.apiUrl() + "/drive/v3/files/{id}", id)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve().toBodilessEntity());
    }

    /** At the start and once a day, so that a lost connection is noticed before the next upload. */
    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.DAYS)
    void checkConnection() {
        if (!settings.isConnected()) {
            log.warn("Google Drive is not connected. Uploading and viewing PDFs will not work.");
            return;
        }
        try {
            call("check", token -> calls.get().uri(settings.apiUrl() + "/drive/v3/about?fields=kind")
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve().toBodilessEntity());
            log.info("Google Drive is connected");
        } catch (StorageException e) {
            log.error("Google Drive cannot be used: {}", e.getMessage());
        }
    }

    /** One at a time, so that two uploads do not create the same folder twice. */
    private synchronized String findOrCreateFolder(String projectFolder) {
        String main = findOrCreateFolder(MAIN_FOLDER, "root", "main");
        return findOrCreateFolder(projectFolder, main, projectFolder);
    }

    private String findOrCreateFolder(String name, String parentId, String mark) {
        String query = "mimeType = '%s' and trashed = false and appProperties has { key='%s' and value='%s' }"
                .formatted(FOLDER_TYPE, FOLDER_MARK, mark);
        JsonNode found = call("find folder", token -> calls.get()
                .uri(settings.apiUrl() + "/drive/v3/files?q={query}&fields={fields}&pageSize=1", query, "files(id)")
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve().requiredBody(JsonNode.class)).path("files");
        if (!found.isEmpty()) {
            return found.get(0).required("id").asString();
        }
        return call("create folder", token -> calls.post().uri(settings.apiUrl() + "/drive/v3/files?fields=id")
                .headers(headers -> headers.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", name, "mimeType", FOLDER_TYPE, "parents", List.of(parentId),
                        "appProperties", Map.of(FOLDER_MARK, mark)))
                .retrieve().requiredBody(JsonNode.class)).required("id").asString();
    }

    /** Gives the request an access token, and a new one when Google no longer accepts the current one. */
    private <T> T call(String action, Function<String, T> request) {
        try {
            try {
                return request.apply(accessToken());
            } catch (HttpClientErrorException.Unauthorized e) {
                forgetAccessToken();
                return request.apply(accessToken());
            }
        } catch (RestClientResponseException e) {
            throw refused(action, e);
        } catch (RestClientException e) {
            throw unreachable(action, e);
        }
    }

    private synchronized String accessToken() {
        if (accessToken == null || clock.instant().isAfter(accessTokenEnd)) {
            renewAccessToken();
        }
        return accessToken;
    }

    private synchronized void forgetAccessToken() {
        accessToken = null;
    }

    private void renewAccessToken() {
        if (!settings.isConnected()) {
            throw unavailable("DRIVE_NOT_CONNECTED", "The portal is not connected to Google Drive yet. "
                    + "The owner must run --connect-google-drive on the server.");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("client_id", settings.clientId());
        form.add("client_secret", settings.clientSecret());
        form.add("refresh_token", settings.refreshToken());
        try {
            JsonNode answer = calls.post().uri(settings.tokenUrl()).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().requiredBody(JsonNode.class);
            accessToken = answer.required("access_token").asString();
            accessTokenEnd = clock.instant().plusSeconds(answer.path("expires_in").asLong(0)).minus(RENEW_BEFORE_END);
        } catch (RestClientResponseException e) {
            String reason = reasonOf(e);
            log.error("Google Drive login refused: {} {}", e.getStatusCode().value(), reason);
            throw switch (reason) {
                case "invalid_grant" -> unavailable("DRIVE_LOGIN_ENDED", "The portal's login to Google Drive has "
                        + "ended. The owner must run --connect-google-drive on the server again.");
                case "invalid_client", "unauthorized_client" -> unavailable("DRIVE_CLIENT_REFUSED",
                        "Google does not accept the portal's client ID or client secret. Check them on the server.");
                default -> unavailable("DRIVE_LOGIN_FAILED", "Google refused the portal's login ("
                        + e.getStatusCode().value() + "). Try again later.");
            };
        } catch (RestClientException e) {
            throw unreachable("login", e);
        }
    }

    private StorageException refused(String action, RestClientResponseException e) {
        int status = e.getStatusCode().value();
        String reason = reasonOf(e);
        log.error("Google Drive refused \"{}\": {} {}", action, status, reason);
        if (reason.equals("storageQuotaExceeded")) {
            return unavailable("DRIVE_FULL", "The agency's Google Drive is full.");
        }
        if (status == 404 && action.equals("read")) {
            return new StorageException(HttpStatus.NOT_FOUND, "PDF_GONE",
                    "This PDF is no longer in the agency's Google Drive.");
        }
        return unavailable("DRIVE_ERROR", "Google Drive refused the request (" + status + " " + reason + ").");
    }

    private static StorageException unreachable(String action, RestClientException e) {
        // Only the type: the message contains the address, which can hold an upload key
        log.error("Google Drive did not answer \"{}\": {}", action, e.getClass().getSimpleName());
        return unavailable("DRIVE_UNREACHABLE",
                "The server cannot reach Google Drive. Check its internet connection and try again.");
    }

    /** Google's short error code, such as invalid_grant. */
    private String reasonOf(RestClientResponseException e) {
        try {
            JsonNode error = json.readTree(e.getResponseBodyAsByteArray()).path("error");
            String reason = error.isString() ? error.asString()
                    : error.path("errors").path(0).path("reason").asString("");
            return LogText.clean(reason).replaceAll("[^\\w-]", "");
        } catch (RuntimeException notJson) {
            return "";
        }
    }

    private static StorageException unavailable(String code, String message) {
        return new StorageException(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }

    private static RestClient client(Duration readTimeout) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(readTimeout);
        return RestClient.builder().requestFactory(factory).build();
    }
}
