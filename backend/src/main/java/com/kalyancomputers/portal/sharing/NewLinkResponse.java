package com.kalyancomputers.portal.sharing;

/** The only time the secret of a link leaves the server. */
record NewLinkResponse(String token) {

    @Override
    public String toString() {
        return "NewLinkResponse[hidden]";
    }
}
