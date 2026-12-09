package omg.depchaivl.ryause.module.backtracktest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.Packet;
import omg.depchaivl.ryause.util.PacketUtils;

/**
 * Inbound replacement for Miau's netty {@link PacketPipeline}. Ryause intercepts inbound packets in
 * {@code Hooks.onReceive}, so a held packet is a packet we returned {@code false} for and keep in this queue until the
 * Normal mode's delay expires.
 *
 * <p>{@link #hold} runs on the netty thread while {@link #tick} runs on the client thread, so the deque is guarded by
 * its own monitor. The monitor is never held while a packet is dispatched, and {@link #tick} does not hold it while
 * calling into {@link BacktrackModern}, which keeps its own lock and is also entered from the netty thread; holding
 * both in opposite orders would deadlock.</p>
 *
 * <p>The queue keeps the same FIFO release order as Miau's pipeline: when the oldest packet is still inside the delay
 * window, nothing behind it is released either.</p>
 */
public final class BacktrackPacketQueue {
    private final Deque<Entry> held = new ArrayDeque<Entry>();
    private final AtomicInteger sequence = new AtomicInteger();
    /** Bumped by {@link #clear} so a tick that already claimed a packet does not replay it again. */
    private int generation;

    public SemanticEvent classify(Packet<?> packet) {
        SemanticEvent event = new SemanticEvent(2);
        event.packet = packet;
        event.packetAgeMillis = 0L;
        event.packetSequence = this.sequence.getAndIncrement();
        return event;
    }

    public void hold(SemanticEvent event) {
        synchronized (this.held) {
            this.held.addLast(new Entry(event, System.currentTimeMillis()));
        }
    }

    public void tick(BacktrackModern modern) {
        while (true) {
            Entry head;
            int claimedGeneration;
            synchronized (this.held) {
                head = this.held.peekFirst();
                if (head == null) {
                    return;
                }
                claimedGeneration = this.generation;
            }
            head.event.packetAgeMillis = Math.max(0L, System.currentTimeMillis() - head.receivedAt);
            head.event.dispatchMode = 0;
            modern.packet(head.event);
            if (head.event.dispatchMode == 1) {
                return;
            }
            synchronized (this.held) {
                if (this.generation != claimedGeneration || this.held.peekFirst() != head) {
                    return;
                }
                this.held.pollFirst();
            }
            if (head.event.dispatchMode != 2) {
                PacketUtils.receiveReplay(unchecked(head.event.packet));
            }
        }
    }

    public boolean isEmpty() {
        synchronized (this.held) {
            return this.held.isEmpty();
        }
    }

    public void clear(boolean replay) {
        List<Packet<?>> drained = replay ? new ArrayList<Packet<?>>() : null;
        synchronized (this.held) {
            this.generation++;
            Entry entry;
            while ((entry = this.held.pollFirst()) != null) {
                if (drained != null) {
                    drained.add(entry.event.packet);
                }
            }
        }
        if (drained != null) {
            for (Packet<?> packet : drained) {
                PacketUtils.receiveReplay(unchecked(packet));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T unchecked(Packet<?> packet) {
        return (T) packet;
    }

    private static final class Entry {
        private final SemanticEvent event;
        private final long receivedAt;

        private Entry(SemanticEvent event, long receivedAt) {
            this.event = event;
            this.receivedAt = receivedAt;
        }
    }
}
