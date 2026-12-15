package edu.lab18;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class Accounts {
    private static final Duration SESSION_DURATION = Duration.ofHours(8);
    private final Players players;
    private final PasswordEncoder passwords;
    private final String fallbackHash;
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();

    Accounts(Players players, PasswordEncoder passwords) {
        this.players = players;
        this.passwords = passwords;
        this.fallbackHash = passwords.encode(UUID.randomUUID().toString());
    }

    Login register(String username, String password) {
        Player player;
        try {
            player = players.saveAndFlush(new Player(normalize(username), passwords.encode(password)));
        } catch (DataIntegrityViolationException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Имя пользователя занято");
        }
        return issue(player);
    }

    Login login(String username, String password) {
        Player player = players.findByName(normalize(username)).orElse(null);
        boolean valid = passwords.matches(password, player == null ? fallbackHash : player.passwordHash);
        if (!valid || player == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неверное имя или пароль");
        }
        return issue(player);
    }

    User user(String token) {
        if (token == null || token.length() != 36) return null;
        Session session = sessions.get(token);
        if (session == null) return null;
        if (!session.expiresAt().isAfter(Instant.now())) {
            sessions.remove(token, session);
            return null;
        }
        return session.user();
    }

    private Login issue(Player player) {
        Instant now = Instant.now();
        sessions.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        User user = new User(player.id, player.name);
        String token = UUID.randomUUID().toString();
        sessions.put(token, new Session(user, now.plus(SESSION_DURATION)));
        return new Login(token, user);
    }

    private static String normalize(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    record User(long id, String name) {}
    record Login(String token, User user) {}
    private record Session(User user, Instant expiresAt) {}
}
