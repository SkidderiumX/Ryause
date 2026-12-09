package omg.depchaivl.ryause.module.backtracktest;

import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;

public final class ReceivePacketEvent {
    private final Packet<?> packet;
    private boolean canceled;

    public ReceivePacketEvent(Packet<?> packet) {
        this.packet = packet;
    }

    public Packet<?> getPacket() {
        return this.packet;
    }

    public boolean isCanceled() {
        return this.canceled;
    }

    public void setCanceled(boolean canceled) {
        this.canceled = canceled;
    }
}
