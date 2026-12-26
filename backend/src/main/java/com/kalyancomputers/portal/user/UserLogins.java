package com.kalyancomputers.portal.user;

/** What the user module needs from the auth module, which implements it. */
public interface UserLogins {

    void endAll(Long userId);

    /** Lifts the block after too many wrong passwords. */
    void unblock(Long userId);
}
