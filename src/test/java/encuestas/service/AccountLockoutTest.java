package encuestas.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class AccountLockoutTest {

    private final InMemoryAttemptCounterStore store = new InMemoryAttemptCounterStore();
    private final AccountLockout lockout = new AccountLockout(store);

    private void fail(String email, int times) {
        for (int i = 0; i < times; i++) {
            lockout.tryRegisterAttempt(email);
        }
    }

    @Test
    void locksAfterFiveFailures() {
        fail("c@c.c", AccountLockout.MAX_ATTEMPTS - 1);
        assertTrue(lockout.tryRegisterAttempt("c@c.c"));
        assertFalse(lockout.tryRegisterAttempt("c@c.c"));
    }

    @Test
    void lockIsCaseInsensitiveOnEmail() {
        fail("C@C.C", AccountLockout.MAX_ATTEMPTS);
        assertFalse(lockout.tryRegisterAttempt("c@c.c"));
    }

    @Test
    void resetClearsFailures() {
        fail("c@c.c", AccountLockout.MAX_ATTEMPTS);
        lockout.reset("c@c.c");
        assertTrue(lockout.tryRegisterAttempt("c@c.c"));
    }

    @Test
    void otherAccountsAreNotAffected() {
        fail("c@c.c", AccountLockout.MAX_ATTEMPTS);
        assertTrue(lockout.tryRegisterAttempt("a@a.a"));
    }

    @Test
    void lockExpiresWithTheWindow() {
        fail("c@c.c", AccountLockout.MAX_ATTEMPTS);
        store.advance(AccountLockout.WINDOW.plus(Duration.ofSeconds(1)));
        assertTrue(lockout.tryRegisterAttempt("c@c.c"));
    }

    @Test
    void keyFitsTheColumnAndHidesTheEmail() {
        lockout.tryRegisterAttempt("a".repeat(64) + "@" + "b".repeat(189));
        String key = store.keys().iterator().next();
        assertTrue(key.length() <= 191);
        assertFalse(key.contains("aaaa"));
    }

    @Test
    void rateLimiterRejectsAboveTheLimit() {
        RateLimiter limiter = new RateLimiter(store, "auth", 2, Duration.ofMinutes(1));
        assertTrue(limiter.tryAcquire("10.0.0.1"));
        assertTrue(limiter.tryAcquire("10.0.0.1"));
        assertFalse(limiter.tryAcquire("10.0.0.1"));
        assertTrue(limiter.tryAcquire("10.0.0.2"));
    }
}
