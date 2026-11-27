package io.github.denfry.pangea.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import org.junit.jupiter.api.Test;

class PluginDescriptorTest {

    private static PluginDescriptor parse(String json) throws InvalidPluginException {
        return PluginDescriptor.parse(new StringReader(json));
    }

    @Test
    void parsesAValidDescriptor() throws InvalidPluginException {
        PluginDescriptor d = parse("""
                {"id": "homes", "version": "1.0.0", "api": "0.1",
                 "entrypoints": {"server": "com.example.homes.Homes"}}""");
        assertEquals("homes", d.id());
        assertEquals("1.0.0", d.version());
        assertEquals(new ApiVersion(0, 1), d.api());
        assertEquals("com.example.homes.Homes", d.serverEntrypoint());
    }

    @Test
    void rejectsInvalidIdsWithAReadableMessage() {
        var e = assertThrows(InvalidPluginException.class, () -> parse("""
                {"id": "My Plugin", "version": "1", "api": "0.1", "entrypoints": {"server": "a.B"}}"""));
        assertTrue(e.getMessage().contains("[a-z0-9_-]"), e.getMessage());
    }

    @Test
    void reservesTheRuntimeId() {
        assertThrows(InvalidPluginException.class, () -> parse("""
                {"id": "pangea", "version": "1", "api": "0.1", "entrypoints": {"server": "a.B"}}"""));
    }

    @Test
    void requiresEveryField() {
        assertThrows(InvalidPluginException.class, () -> parse("""
                {"id": "homes", "api": "0.1", "entrypoints": {"server": "a.B"}}"""));
        assertThrows(InvalidPluginException.class, () -> parse("""
                {"id": "homes", "version": "1", "api": "0.1"}"""));
        assertThrows(InvalidPluginException.class, () -> parse("""
                {"id": "homes", "version": "1", "api": "zero", "entrypoints": {"server": "a.B"}}"""));
    }

    @Test
    void rejectsMalformedJsonAndClassNames() {
        assertThrows(InvalidPluginException.class, () -> parse("{not json"));
        assertThrows(InvalidPluginException.class, () -> parse("[]"));
        assertThrows(InvalidPluginException.class, () -> parse("""
                {"id": "homes", "version": "1", "api": "0.1", "entrypoints": {"server": "a..B"}}"""));
    }
}
