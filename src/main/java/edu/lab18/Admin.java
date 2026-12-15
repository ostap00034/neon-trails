package edu.lab18;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.List;
import static java.nio.charset.StandardCharsets.UTF_8;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
class Admin {
    private final Players players;
    private final Matches matches;
    private final GameSessions sessions;
    private final byte[] digest;

    Admin(Players players, Matches matches, GameSessions sessions,
          @Value("${NEON_ADMIN_SHA256:}") String hash) {
        this.players = players;
        this.matches = matches;
        this.sessions = sessions;
        digest = HexFormat.of().parseHex(hash);
    }

    @GetMapping(value={"/admin","/admin/"}, produces="text/html;charset=UTF-8")
    ClassPathResource page() {
        return new ClassPathResource("admin.html");
    }

    @PostMapping("/admin/stats")
    ResponseEntity<?> stats(@RequestHeader(value="X-Admin-Key", defaultValue="") String key)
            throws java.security.NoSuchAlgorithmException {
        if (key.isBlank() || digest.length != 32 || !MessageDigest.isEqual(digest,
                MessageDigest.getInstance("SHA-256").digest(key.getBytes(UTF_8))))
            return ResponseEntity.status(401).build();

        var recent = matches.findAll(PageRequest.of(0,20,Sort.Direction.DESC,"finishedAt"));
        var users = players.findAll(PageRequest.of(0,100,Sort.Direction.DESC,"id"));
        var activity = sessions.activity;
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of(
            "online",activity.online(), "rooms",activity.rooms(),
            "players",users.getTotalElements(), "matches",recent.getTotalElements(),
            "users",users.stream().map(p -> List.of(p.id,p.name)).toList(),
            "history",recent.stream().map(m -> List.of(m.finishedAt,m.names,m.winner)).toList(),
            "uptime",java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime()));
    }
}
