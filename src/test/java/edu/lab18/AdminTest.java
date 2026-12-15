package edu.lab18;

import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

class AdminTest {
    @Test void accessRequiresConfiguredKey() throws Exception {
        var users = mock(Players.class);
        var matches = mock(Matches.class);
        var sessions = new GameSessions(null,null,null);
        var disabled = new Admin(users,matches,sessions,"");
        assertEquals(401, disabled.stats("").getStatusCode().value());
        assertEquals(401, disabled.stats("test").getStatusCode().value());
        var hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest("test".getBytes()));
        var admin = new Admin(users,matches,sessions,hash);
        assertEquals(401,admin.stats("wrong").getStatusCode().value());
        verifyNoInteractions(users,matches);
        when(users.findAll(any(Pageable.class))).thenReturn(Page.empty());
        when(matches.findAll(any(Pageable.class))).thenReturn(Page.empty());
        assertEquals(200,admin.stats("test").getStatusCode().value());
    }
}
