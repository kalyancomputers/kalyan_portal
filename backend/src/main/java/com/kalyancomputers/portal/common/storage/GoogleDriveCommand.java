package com.kalyancomputers.portal.common.storage;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.Desktop;
import java.io.Console;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

/**
 * Runs --connect-google-drive: the owner logs in to Google in the browser, and the key the portal needs from then on
 * is shown once in this window. It is never logged or saved.
 */
public final class GoogleDriveCommand {

    private static final String CONNECT = "--connect-google-drive";
    private static final String LOGIN_PAGE = "https://accounts.google.com/o/oauth2/v2/auth";
    /** Only files that the portal itself created. */
    private static final String SCOPE = "https://www.googleapis.com/auth/drive.file";
    private static final int MINUTES_TO_LOG_IN = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Reads the settings only: no database and no web server. */
    @EnableConfigurationProperties(GoogleDriveProperties.class)
    static class SettingsOnly {
    }

    /** What the browser brings back from Google. */
    private record Answer(String code, String error) {
    }

    private static final class Stopped extends RuntimeException {
        Stopped(String message) {
            super(message);
        }
    }

    private GoogleDriveCommand() {
    }

    public static boolean isRequested(String[] args) {
        return Arrays.asList(args).contains(CONNECT);
    }

    /** Returns the exit code. */
    public static int run() {
        Console console = System.console();
        if (console == null || !console.isTerminal()) {
            System.err.println("Stopped: the key must not end up in a file. Run this in a PowerShell window.");
            return 1;
        }
        SpringApplication application = new SpringApplication(SettingsOnly.class);
        application.setBannerMode(Banner.Mode.OFF);
        application.setWebApplicationType(WebApplicationType.NONE);
        // Needed to open the browser
        application.setHeadless(false);
        try (ConfigurableApplicationContext context = application.run("--portal.log-dir=logs/admin-command",
                "--logging.threshold.console=ERROR")) {
            connect(console, context.getBean(GoogleDriveProperties.class));
            return 0;
        } catch (Stopped e) {
            console.printf("%nStopped: %s%n", e.getMessage());
            return 1;
        } catch (IOException e) {
            console.printf("%nStopped: this computer did not let the portal wait for Google's answer.%n");
            return 1;
        }
    }

    private static void connect(Console console, GoogleDriveProperties settings) throws IOException {
        if (!settings.hasClient()) {
            throw new Stopped("client-id and client-secret are missing under portal.google-drive in "
                    + "application-local.yml. Run this from the backend folder.");
        }
        String state = randomText();
        String verifier = randomText();
        CompletableFuture<Answer> answer = new CompletableFuture<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/", exchange -> receive(exchange, state, answer));
        server.start();
        try {
            String returnAddress = "http://127.0.0.1:" + server.getAddress().getPort();
            openBrowser(console, loginAddress(settings, returnAddress, state, verifier));
            String code = waitFor(answer);
            JsonNode keys = exchange(settings, code, returnAddress, verifier);
            show(console, settings, keys);
        } finally {
            // One second for the browser to receive the last page
            server.stop(1);
        }
    }

    private static URI loginAddress(GoogleDriveProperties settings, String returnAddress, String state,
            String verifier) {
        return UriComponentsBuilder.fromUriString(LOGIN_PAGE)
                .queryParam("client_id", "{client}").queryParam("redirect_uri", "{return}")
                .queryParam("response_type", "code").queryParam("scope", "{scope}")
                .queryParam("state", state)
                .queryParam("code_challenge", sha256(verifier)).queryParam("code_challenge_method", "S256")
                // Both are needed to get a key that lasts
                .queryParam("access_type", "offline").queryParam("prompt", "consent")
                .encode().buildAndExpand(settings.clientId(), returnAddress, SCOPE).toUri();
    }

    private static void openBrowser(Console console, URI address) {
        console.printf("%nLog in with the agency's Google account in the browser and allow the access.%n"
                + "If no browser opens, copy this address into one on this computer:%n%n%s%n%n"
                + "Waiting for at most %d minutes...%n", address, MINUTES_TO_LOG_IN);
        try {
            Desktop.getDesktop().browse(address);
        } catch (IOException | UnsupportedOperationException e) {
            // The address is already shown
        }
    }

    /** Ignores everything that does not carry our own state, such as the browser asking for an icon. */
    private static void receive(HttpExchange exchange, String state, CompletableFuture<Answer> answer)
            throws IOException {
        Map<String, String> values = UriComponentsBuilder.fromUri(exchange.getRequestURI()).build().getQueryParams()
                .toSingleValueMap();
        boolean ours = state.equals(values.get("state"));
        String text = !ours ? "Nothing to see here."
                : values.containsKey("code") ? "Google has answered. Go back to the PowerShell window."
                : "The access was not allowed. Go back to the PowerShell window.";
        byte[] page = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(ours ? 200 : 404, page.length);
        exchange.getResponseBody().write(page);
        exchange.close();
        if (ours) {
            answer.complete(new Answer(decoded(values.get("code")), values.get("error")));
        }
    }

    private static String waitFor(CompletableFuture<Answer> waiting) {
        try {
            Answer answer = waiting.get(MINUTES_TO_LOG_IN, TimeUnit.MINUTES);
            if (answer.code() == null) {
                throw new Stopped("the access was not allowed in the browser. Run the command again.");
            }
            return answer.code();
        } catch (TimeoutException e) {
            throw new Stopped("nobody logged in within " + MINUTES_TO_LOG_IN + " minutes. Run the command again.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Stopped("interrupted.");
        } catch (java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JsonNode exchange(GoogleDriveProperties settings, String code, String returnAddress,
            String verifier) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("client_id", settings.clientId());
        form.add("client_secret", settings.clientSecret());
        form.add("redirect_uri", returnAddress);
        form.add("code_verifier", verifier);
        JsonNode keys;
        try {
            keys = RestClient.create().post().uri(settings.tokenUrl())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().requiredBody(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw new Stopped("Google refused the login (" + e.getStatusCode().value()
                    + "). Check client-id and client-secret in application-local.yml, then run the command again.");
        } catch (RestClientException e) {
            throw new Stopped("Google could not be reached. Check the internet connection.");
        }
        if (!List.of(keys.path("scope").asString("").split(" ")).contains(SCOPE)) {
            throw new Stopped("the access to Google Drive was not ticked. Run the command again and allow it.");
        }
        if (keys.path("refresh_token").asString("").isEmpty()) {
            throw new Stopped("Google did not send a key. Run the command again.");
        }
        return keys;
    }

    private static void show(Console console, GoogleDriveProperties settings, JsonNode keys) {
        String account;
        try {
            account = RestClient.create().get().uri(settings.apiUrl() + "/drive/v3/about?fields=user(emailAddress)")
                    .headers(headers -> headers.setBearerAuth(keys.required("access_token").asString()))
                    .retrieve().requiredBody(JsonNode.class).path("user").path("emailAddress").asString("");
        } catch (RestClientResponseException e) {
            throw new Stopped("the login worked, but Google Drive refused the access (" + e.getStatusCode().value()
                    + "). Check that the Google Drive API is enabled in the Google project.");
        } catch (RestClientException e) {
            throw new Stopped("Google Drive could not be reached. Check the internet connection.");
        }
        console.printf("%nConnected to the Google Drive of %s%n%n"
                + "Put this line under portal > google-drive in application-local.yml, then restart the portal:%n%n"
                + "    refresh-token: \"%s\"%n%n"
                + "It is shown only now. Do not send it to anyone, and close this window afterwards.%n",
                account, keys.required("refresh_token").asString());
    }

    private static String randomText() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String text) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String decoded(String value) {
        return value == null ? null : java.net.URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
