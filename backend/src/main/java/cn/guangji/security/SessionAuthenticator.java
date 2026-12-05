package cn.guangji.security;

import java.util.Optional;

/** Contract for server-side session verification; no credential implementation is supplied yet. */
public interface SessionAuthenticator {
    Optional<AuthenticatedUser> authenticate(String bearerToken);
    void revoke(String bearerToken);
}
