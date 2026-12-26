package com.kalyancomputers.portal.auth;

import com.kalyancomputers.portal.PortalApplication;
import com.kalyancomputers.portal.common.logging.LogText;
import java.io.Console;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/** Runs --create-admin and --reset-admin-password. The password is only ever read from a hidden prompt. */
public final class AdminCommand {

    private static final String CREATE = "--create-admin";
    private static final String RESET = "--reset-admin-password";
    private static final int MAX_NAME = 150;

    /**
     * Separate from the portal, which may be running: only this computer, any free port, own log folder.
     * Google Drive is not needed here.
     */
    private static final List<String> SETTINGS = List.of("--server.address=127.0.0.1", "--server.port=0",
            "--portal.log-dir=logs/admin-command", "--logging.threshold.console=ERROR",
            "--portal.google-drive.refresh-token=");

    private AdminCommand() {
    }

    public static boolean isRequested(String[] args) {
        return Arrays.stream(args).anyMatch(arg -> arg.startsWith(CREATE) || arg.startsWith(RESET));
    }

    /** Returns the exit code. */
    public static int run(String[] args) {
        List<String> given = List.of(args);
        boolean create = given.contains(CREATE);
        if (create == given.contains(RESET)) {
            System.err.println("Use either " + CREATE + " or " + RESET + ", without a value.");
            return 1;
        }
        Console console = System.console();
        if (console == null || !console.isTerminal()) {
            System.err.println("Stopped: the password cannot be hidden here. Run this in a PowerShell window.");
            return 1;
        }
        console.printf("Starting, please wait...%n");
        SpringApplication application = new SpringApplication(PortalApplication.class);
        application.setBannerMode(Banner.Mode.OFF);
        String[] allArgs = Stream.concat(given.stream(), SETTINGS.stream()).toArray(String[]::new);
        try (ConfigurableApplicationContext context = application.run(allArgs)) {
            return ask(console, context.getBean(AdminAccountService.class), create);
        }
    }

    private static int ask(Console console, AdminAccountService service, boolean create) {
        Optional<String> refusalReason = create ? service.findReasonCreateIsRefused() : service.findReasonResetIsRefused();
        if (refusalReason.isPresent()) {
            console.printf("Stopped: %s%n", refusalReason.get());
            return 1;
        }
        String fullName = null;
        if (create) {
            fullName = LogText.clean(console.readLine("Your full name: ")).strip();
            if (fullName.isEmpty() || fullName.length() > MAX_NAME) {
                console.printf("Stopped: enter a name of at most %d characters.%n", MAX_NAME);
                return 1;
            }
        }
        String password = readHidden(console, "New password for " + AdminAccountService.USERNAME + " (hidden): ");
        if (!PasswordRules.allows(password)) {
            console.printf("Stopped: %s%n", PasswordRules.MESSAGE);
            return 1;
        }
        if (!password.equals(readHidden(console, "Repeat the password (hidden): "))) {
            console.printf("Stopped: the two passwords are different.%n");
            return 1;
        }
        if (create) {
            service.create(fullName, password);
            console.printf("Done: admin %s was created.%n", AdminAccountService.USERNAME);
        } else {
            service.resetPassword(password);
            console.printf("Done: the password of %s was changed and all its logins were ended.%n",
                    AdminAccountService.USERNAME);
        }
        return 0;
    }

    private static String readHidden(Console console, String prompt) {
        char[] typed = console.readPassword("%s", prompt);
        return typed == null ? "" : new String(typed);
    }
}
