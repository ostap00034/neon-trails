package edu.lab18;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

final class GameHttpClient {
    final ObjectMapper json = JsonMapper.builder().findAndAddModules().build();
    private final URI base;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    GameHttpClient(String base) {
        this.base = URI.create(base);
    }

    java.util.concurrent.CompletableFuture<Long> apiPing() {
        var request = HttpRequest.newBuilder(base.resolve("/users/me"))
            .timeout(Duration.ofSeconds(4)).GET().build();
        long started = System.nanoTime();
        // An unauthenticated request stops at the security filter, without reading player data.
        return http.sendAsync(request, HttpResponse.BodyHandlers.discarding())
            .thenApply(r -> r.statusCode()==401 ? (System.nanoTime()-started)/1_000_000 : -1L)
            .exceptionally(error -> -1L);
    }

    Accounts.Login authenticate(boolean register, String name, String password) throws Exception {
        String body = send(register ? "/auth/register" : "/auth/login", null,
            new GameApi.Credentials(name, password));
        return json.readValue(body, Accounts.Login.class);
    }

    Ratings.Stats me(String token) throws Exception {
        return json.readValue(send("/users/me", token, null), Ratings.Stats.class);
    }

    List<Ratings.Stats> leaderboard(String token) throws Exception {
        return json.readValue(send("/leaderboard", token, null), new TypeReference<>() {});
    }

    List<Ratings.MatchView> history(String token) throws Exception {
        return json.readValue(send("/matches", token, null), new TypeReference<>() {});
    }

    Ratings.MatchView replay(String token, String id) throws Exception {
        return json.readValue(send("/matches/" + id + "/replay", token, null), Ratings.MatchView.class);
    }

    private String send(String path, String token, Object input) throws Exception {
        var request = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(6));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (input != null) {
            request.header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(input)));
        }
        var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new IOException(switch (response.statusCode()) {
                case 429 -> "Лимит запросов. Повторите через минуту";
                case 400 -> "Проверьте имя и пароль";
                case 401 -> "Неверные данные или сеанс истёк";
                case 404 -> "Запись не найдена";
                case 409 -> "Имя пользователя занято";
                default -> "Ошибка HTTP " + response.statusCode();
            });
        }
        return response.body();
    }
}
