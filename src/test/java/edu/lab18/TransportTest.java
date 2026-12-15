package edu.lab18;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TransportTest {
    @Test void plainHttpOnlyOnLoopback() {
        assertEquals("http://127.0.0.1:8118",Transport.api("127.0.0.1"));
        assertEquals("https://example.org:8118",Transport.api("example.org"));
        assertEquals("https://192.168.1.10:8118",Transport.api("192.168.1.10"));
        assertFalse(Transport.local("localhost.example.org"));
    }

    @Test void rejectsEmbeddedUrlsAndCredentials() {
        for (String value : new String[]{"example.org/path","user@example.org","http://example.org","host:1234"})
            assertThrows(IllegalArgumentException.class,()->Transport.api(value));
    }

    @Test void defaultsToPublicGameServer() {
        assertEquals("game.ostap.site",Transport.clientHost(new String[0]));
        assertEquals("https://game.ostap.site:8118",Transport.api(Transport.clientHost(new String[0])));
        assertEquals("127.0.0.1",Transport.clientHost(new String[]{"127.0.0.1"}));
        assertFalse(Transport.local(Transport.clientHost(new String[0])));
    }
}
