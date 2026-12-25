package com.kalyancomputers.portal;

import com.kalyancomputers.portal.auth.AdminCommand;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PortalApplication {

    public static void main(String[] args) {
        if (AdminCommand.isRequested(args)) {
            System.exit(AdminCommand.run(args));
        }
        SpringApplication.run(PortalApplication.class, args);
    }
}
