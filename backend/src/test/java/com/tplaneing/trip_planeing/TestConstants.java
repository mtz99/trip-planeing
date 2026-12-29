package com.tplaneing.trip_planeing;

/**
 * Literals shared by more than one test class.
 *
 * <p>Only the hardcoded credentials live here, because they are the one literal genuinely reused
 * across both controller test classes. Per tests-skill principle 8, a literal earns a constant on
 * reuse, not in anticipation — don't park single-use note titles or ids in here.
 *
 * <p>These mirror the single hardcoded user in
 * {@code security/CustomUserDetailsService.java} and the credentials that
 * {@code frontend/src/services/apiService.js} attaches to every request. When Google OAuth replaces
 * HTTP Basic (roadmap item 1), this class is one of the places that has to change.
 *
 * <p>The tests pass these through {@code httpBasic(USERNAME, PASSWORD)} rather than
 * {@code @WithMockUser}. Both come from {@code spring-security-test}, but {@code @WithMockUser}
 * injects an {@code Authentication} directly and skips the filters, whereas {@code httpBasic}
 * sends a real header and drives {@code BasicAuthenticationFilter} →
 * {@code DaoAuthenticationProvider} → the {@code {@literal {noop}}} encoder — the same path the
 * frontend takes, and the path whose absence the 401 test asserts.
 */
public final class TestConstants {

    public static final String USERNAME = "testuser";
    public static final String PASSWORD = "password";

    private TestConstants() {
    }
}
