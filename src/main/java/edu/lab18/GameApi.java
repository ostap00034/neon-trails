package edu.lab18;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
class GameApi {
    private final Accounts accounts;
    private final Ratings ratings;

    GameApi(Accounts accounts, Ratings ratings) {
        this.accounts = accounts;
        this.ratings = ratings;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    Accounts.Login register(@Valid @RequestBody Credentials credentials) {
        return accounts.register(credentials.username(), credentials.password());
    }

    @PostMapping("/auth/login")
    Accounts.Login login(@Valid @RequestBody Credentials credentials) {
        return accounts.login(credentials.username(), credentials.password());
    }

    @GetMapping("/users/me")
    Ratings.Stats me(@AuthenticationPrincipal Accounts.User user) {
        return ratings.stats(user.id());
    }

    @GetMapping("/users/{id}/stats")
    Ratings.Stats stats(@PathVariable long id) {
        return ratings.stats(id);
    }

    @GetMapping("/leaderboard")
    List<Ratings.Stats> leaderboard() {
        return ratings.leaderboard();
    }

    @GetMapping("/matches")
    List<Ratings.MatchView> history(@AuthenticationPrincipal Accounts.User user) {
        return ratings.history(user.id());
    }

    @GetMapping("/matches/{id}/replay")
    Ratings.MatchView replay(@AuthenticationPrincipal Accounts.User user, @PathVariable String id) {
        return ratings.replay(user.id(), id);
    }

    record Credentials(
        @NotNull @Pattern(regexp = "[A-Za-z0-9_]{3,20}") String username,
        @NotNull @Size(min = 8, max = 24) String password) {}
}
