package edu.lab18;

import java.util.ArrayDeque;

// Times are monotonic milliseconds. The reader records arrivals before JavaFX draws them.
final class LinkStats {
    private record Gap(long at, long duration) {}
    private final ArrayDeque<Gap> gaps = new ArrayDeque<>();
    private long lastFrame = -1, sent, received, rtt = -1;
    private int sequence;
    private boolean pending;

    synchronized int start(long now) {
        if (pending && now - sent < 5000) return 0;
        pending = true;
        sent = now;
        return ++sequence;
    }

    synchronized void pong(String id, long now) {
        if (!pending || !Integer.toString(sequence).equals(id)) return;
        pending = false;
        received = now;
        rtt = now - sent;
    }

    synchronized long ping(long now) {
        return now - received < 4500 ? rtt : -1;
    }

    synchronized void frame(boolean active, long now) {
        if (!active) {
            gaps.clear();
            lastFrame = -1;
            return;
        }
        if (lastFrame >= 0) gaps.addLast(new Gap(now, now-lastFrame));
        lastFrame = now;
        expire(now);
    }

    private void expire(long now) {
        while (!gaps.isEmpty() && now-gaps.peekFirst().at() >= 5000) gaps.removeFirst();
    }

    synchronized long peak(long now) {
        if (lastFrame < 0) return -1;
        expire(now);
        long max = now-lastFrame;
        for (Gap gap : gaps) max = Math.max(max, gap.duration());
        return max;
    }
}
