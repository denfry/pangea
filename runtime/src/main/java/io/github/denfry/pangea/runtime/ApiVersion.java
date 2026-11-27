package io.github.denfry.pangea.runtime;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Pangea API version this runtime serves, and the rule for which plugin requirements it can
 * satisfy. Before 1.0 every minor version may break, so only an exact {@code major.minor} match
 * is accepted. From 1.0, a plugin built for {@code M.n} runs on any runtime {@code M.m} with
 * {@code m >= n}.
 */
public record ApiVersion(int major, int minor) {

    /** The API version implemented by this build of the runtime. */
    public static final ApiVersion CURRENT = new ApiVersion(0, 1);

    private static final Pattern FORMAT = Pattern.compile("(\\d{1,4})\\.(\\d{1,4})");

    public static ApiVersion parse(String text) {
        Matcher m = FORMAT.matcher(text == null ? "" : text);
        if (!m.matches()) {
            throw new IllegalArgumentException("API version must look like '1.0': " + text);
        }
        return new ApiVersion(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
    }

    /** Whether a runtime serving {@code this} can run a plugin that requires {@code required}. */
    public boolean satisfies(ApiVersion required) {
        if (major != required.major) {
            return false;
        }
        return major == 0 ? minor == required.minor : minor >= required.minor;
    }

    @Override
    public String toString() {
        return major + "." + minor;
    }
}
