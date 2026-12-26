package com.kalyancomputers.portal;

import com.kalyancomputers.portal.auth.AdminCommand;
import com.kalyancomputers.portal.common.storage.GoogleDriveCommand;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PortalApplication {

    public static void main(String[] args) {
        if (AdminCommand.isRequested(args)) {
            System.exit(AdminCommand.run(args));
        }
        if (GoogleDriveCommand.isRequested(args)) {
            System.exit(GoogleDriveCommand.run());
        }
        SpringApplication.run(PortalApplication.class, args);
    }
}
