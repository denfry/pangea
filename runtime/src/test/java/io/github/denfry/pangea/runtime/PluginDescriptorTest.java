package io.github.denfry.pangea.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.denfry.pangea.api.Environment;
import java.io.StringReader;
import java.util.Optional;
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
        assertEquals(Optional.of("com.example.homes.Homes"), d.entrypoint(Environment.SERVER));
        assertEquals(Optional.empty(), d.entrypoint(Environment.PROXY));
    }

    @Test
    void parsesServerAndProxyEntrypoints() throws InvalidPluginException {
        PluginDescriptor d = parse("""
                {"id": "homes", "version": "1.0.0", "api": "0.1",
                 "entrypoints": {"server": "a.Server", "proxy": "a.Proxy"}}""");
        assertEquals(Optional.of("a.Server"), d.entrypoint(Environment.SERVER));
        assertEquals(Optional.of("a.Proxy"), d.entrypoint(Environment.PROXY));
    }

    @Test
    void needsAtLeastOneKnownEntrypoint() {
        var none = assertThrows(InvalidPluginException.class, () -> parse("""
                {"id": "homes", "version": "1", "api": "0.1", "entrypoints": {}}"""));
        assertTrue(none.getMessage().contains("server or a proxy"), none.getMessage());
        var unknown = assertThrows(InvalidPluginException.class, () -> parse("""
                {"id": "homes", "version": "1", "api": "0.1", "entrypoints": {"server": "a.B", "client": "a.C"}}"""));
        assertTrue(unknown.getMessage().contains("'client'"), unknown.getMessage());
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
