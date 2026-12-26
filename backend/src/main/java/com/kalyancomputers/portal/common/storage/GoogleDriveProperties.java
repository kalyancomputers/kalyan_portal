package com.kalyancomputers.portal.common.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param refreshToken made with --connect-google-drive
 * @param apiUrl and tokenUrl are Google's. Only tests use others.
 */
@ConfigurationProperties("portal.google-drive")
record GoogleDriveProperties(String clientId, String clientSecret, String refreshToken, String apiUrl,
        String tokenUrl) {

    boolean hasClient() {
        return isGiven(clientId) && isGiven(clientSecret);
    }

    boolean isConnected() {
        return hasClient() && isGiven(refreshToken);
    }

    private static boolean isGiven(String value) {
        return value != null && !value.isBlank();
    }

    @Override
    public String toString() {
        return "GoogleDriveProperties[secrets hidden]";
    }
}
