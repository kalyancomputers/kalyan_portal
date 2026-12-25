package com.kalyancomputers.portal.auth;

record LoginResponse(String accessToken, long expiresInSeconds, UserResponse user) {

    @Override
    public String toString() {
        return "LoginResponse[token hidden]";
    }
}
