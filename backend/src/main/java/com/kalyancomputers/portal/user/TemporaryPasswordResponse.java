package com.kalyancomputers.portal.user;

/** The only time the password leaves the server. */
record TemporaryPasswordResponse(String username, String temporaryPassword) {

    @Override
    public String toString() {
        return "TemporaryPasswordResponse[hidden]";
    }
}
