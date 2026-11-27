package io.github.denfry.pangea.runtime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ApiVersionTest {

    @Test
    void beforeOneZeroOnlyExactMinorMatches() {
        ApiVersion runtime = new ApiVersion(0, 2);
        assertTrue(runtime.satisfies(new ApiVersion(0, 2)));
        assertFalse(runtime.satisfies(new ApiVersion(0, 1)));
        assertFalse(runtime.satisfies(new ApiVersion(0, 3)));
    }

    @Test
    void fromOneZeroOlderMinorsAreServed() {
        ApiVersion runtime = new ApiVersion(1, 3);
        assertTrue(runtime.satisfies(new ApiVersion(1, 0)));
        assertTrue(runtime.satisfies(new ApiVersion(1, 3)));
        assertFalse(runtime.satisfies(new ApiVersion(1, 4)));
        assertFalse(runtime.satisfies(new ApiVersion(2, 0)));
    }

    @Test
    void rejectsMalformedVersions() {
        assertThrows(IllegalArgumentException.class, () -> ApiVersion.parse("1"));
        assertThrows(IllegalArgumentException.class, () -> ApiVersion.parse("1.0.0"));
        assertThrows(IllegalArgumentException.class, () -> ApiVersion.parse(null));
    }
}
