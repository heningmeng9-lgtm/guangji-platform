package cn.guangji.security;

/** Identity established by the server after credential verification. */
public record AuthenticatedUser(long id, Role role) {
    public enum Role { USER, CONTENT_ADMIN, ADMIN }
    public AuthenticatedUser {
        if (id <= 0 || role == null) throw new IllegalArgumentException("Invalid authenticated user");
    }
}
