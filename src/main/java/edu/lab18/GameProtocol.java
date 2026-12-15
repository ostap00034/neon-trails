package edu.lab18;

import java.util.List;

final class GameProtocol {
    record Command(String type, String token, Integer value) {}
    record Rider(long id, String name, int x, int y, int dir, boolean alive) {}
    record Event(String type, String message, int tick, String board, List<Rider> riders, long winner) {
        static Event notice(String type, String message) {
            return new Event(type, message, 0, "", List.of(), 0);
        }
    }
}
