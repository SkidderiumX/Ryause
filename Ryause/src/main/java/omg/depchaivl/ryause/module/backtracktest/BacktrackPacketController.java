package omg.depchaivl.ryause.module.backtracktest;

import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S0CPacketSpawnPlayer;
import net.minecraft.network.play.server.S0FPacketSpawnMob;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S18PacketEntityTeleport;
import net.minecraft.util.Vec3;
import omg.depchaivl.ryause.util.PacketUtils;

/**
 * Tracks the server-side position of every living entity, independently of the client-side interpolation that
 * {@code EntityOtherPlayerMP} performs. Classic and HitSync modes consult this controller when they hold packets and
 * later replay them.
 */
public final class BacktrackPacketController {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final Map<Integer, BacktrackEntityState> states = new ConcurrentHashMap<Integer, BacktrackEntityState>();
    private final Queue<ReplayPacket> replayQueue = new ConcurrentLinkedQueue<ReplayPacket>();
    private long lastFrameTime = System.currentTimeMillis();
    private double frameInterpolationDelta;

    public void onReceivePacket(Packet<?> packet) {
        if (BacktrackPacketPolicy.isSessionBoundaryPacket(packet)
                || BacktrackPacketPolicy.isTimelineResetPacket(packet)) {
            this.replayQueue.clear();
        }
        if (mc.theWorld == null || mc.thePlayer == null) {
            return;
        }
        this.updateTruePosition(packet);
    }

    public void onGameTick() {
        if (mc.theWorld == null) {
            return;
        }
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (entity instanceof EntityLivingBase) {
                IBacktrackEntityState state = this.state(entity);
                if (!state.hasBacktrackTruePosition()) {
                    this.setTruePosition(state, position(entity), false);
                }
            }
        }
    }

    public void onFrame() {
        long now = System.currentTimeMillis();
        long deltaTime = Math.max(0L, now - this.lastFrameTime);
        this.lastFrameTime = now;
        if (this.replayQueue.isEmpty() && mc.theWorld == null) {
            return;
        }
        this.frameInterpolationDelta = Math.min(deltaTime / 60.0D, 1.0D);
        this.interpolateAll();
        this.drainReplayQueue();
    }

    public void scheduleReplay(Packet<?> packet) {
        NetHandlerPlayClient handler = mc.getNetHandler();
        WorldClient world = mc.theWorld;
        if (packet != null && handler != null && world != null
                && !BacktrackPacketPolicy.isSessionBoundaryPacket(packet)
                && !BacktrackPacketPolicy.isTimelineResetPacket(packet)) {
            this.replayQueue.offer(new ReplayPacket(packet, handler, world));
        }
    }

    public boolean isReplayQueueEmpty() {
        return this.replayQueue.isEmpty();
    }

    public void clearReplayQueue() {
        this.replayQueue.clear();
    }

    /**
     * Delivers every queued packet right away. Used when the module is disabled, because the per-tick pump stops.
     */
    public void flushReplayQueue() {
        this.drainReplayQueue();
    }

    public void clear() {
        this.replayQueue.clear();
        this.states.clear();
        this.lastFrameTime = System.currentTimeMillis();
    }

    public Vec3 getTruePosition(Entity entity) {
        IBacktrackEntityState state = this.state(entity);
        return state.hasBacktrackTruePosition()
                ? new Vec3(state.getBacktrackTrueX(), state.getBacktrackTrueY(), state.getBacktrackTrueZ())
                : position(entity);
    }

    public Vec3 getInterpolatedPosition(Entity entity) {
        IBacktrackEntityState state = this.state(entity);
        return state.hasBacktrackTruePosition()
                ? new Vec3(state.getBacktrackLerpX(), state.getBacktrackLerpY(), state.getBacktrackLerpZ())
                : position(entity);
    }

    public boolean hasTruePosition(Entity entity) {
        return entity != null && this.state(entity).hasBacktrackTruePosition();
    }

    private void interpolateAll() {
        double delta = this.frameInterpolationDelta;
        for (BacktrackEntityState state : this.states.values()) {
            if (!state.hasBacktrackTruePosition()) {
                continue;
            }
            state.setBacktrackLerpX(state.getBacktrackLerpX()
                    + (state.getBacktrackTrueX() - state.getBacktrackLerpX()) * delta);
            state.setBacktrackLerpY(state.getBacktrackLerpY()
                    + (state.getBacktrackTrueY() - state.getBacktrackLerpY()) * delta);
            state.setBacktrackLerpZ(state.getBacktrackLerpZ()
                    + (state.getBacktrackTrueZ() - state.getBacktrackLerpZ()) * delta);
        }
    }

    private void updateTruePosition(Packet<?> packet) {
        Entity entity = null;
        Vec3 position = null;
        boolean ignoreInterpolation = false;

        if (packet instanceof S0CPacketSpawnPlayer) {
            S0CPacketSpawnPlayer spawn = (S0CPacketSpawnPlayer) packet;
            entity = mc.theWorld.getEntityByID(spawn.getEntityID());
            position = new Vec3(spawn.getX() / 32.0D, spawn.getY() / 32.0D, spawn.getZ() / 32.0D);
        } else if (packet instanceof S0FPacketSpawnMob) {
            S0FPacketSpawnMob spawn = (S0FPacketSpawnMob) packet;
            entity = mc.theWorld.getEntityByID(spawn.getEntityID());
            position = new Vec3(spawn.getX() / 32.0D, spawn.getY() / 32.0D, spawn.getZ() / 32.0D);
        } else if (packet instanceof S14PacketEntity) {
            S14PacketEntity move = (S14PacketEntity) packet;
            entity = mc.theWorld.getEntityByID(PacketAccess.relativeId(move));
            if (entity != null) {
                IBacktrackEntityState state = this.state(entity);
                if (!state.hasBacktrackTruePosition()) {
                    this.setTruePosition(state, position(entity), false);
                }
                Vec3 next = new Vec3(
                        state.getBacktrackTrueX() + move.func_149062_c() / 32.0D,
                        state.getBacktrackTrueY() + move.func_149061_d() / 32.0D,
                        state.getBacktrackTrueZ() + move.func_149064_e() / 32.0D);
                this.setTrueCoordinates(state, next);
            }
        } else if (packet instanceof S18PacketEntityTeleport) {
            S18PacketEntityTeleport teleport = (S18PacketEntityTeleport) packet;
            entity = mc.theWorld.getEntityByID(teleport.getEntityId());
            position = new Vec3(teleport.getX() / 32.0D, teleport.getY() / 32.0D, teleport.getZ() / 32.0D);
            ignoreInterpolation = true;
        }

        if (entity instanceof EntityLivingBase && position != null && !(packet instanceof S14PacketEntity)) {
            this.setTruePosition(this.state(entity), position, ignoreInterpolation);
        }
    }

    private void drainReplayQueue() {
        NetHandlerPlayClient handler = mc.getNetHandler();
        WorldClient world = mc.theWorld;
        if (handler == null || world == null) {
            this.replayQueue.clear();
            return;
        }
        ReplayPacket replay;
        while ((replay = this.replayQueue.poll()) != null) {
            if (replay.handler != handler || replay.world != world
                    || BacktrackPacketPolicy.isSessionBoundaryPacket(replay.packet)
                    || BacktrackPacketPolicy.isTimelineResetPacket(replay.packet)) {
                continue;
            }
            PacketUtils.receiveReplay(unchecked(replay.packet));
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T unchecked(Packet<?> packet) {
        return (T) packet;
    }

    private static final class ReplayPacket {
        private final Packet<?> packet;
        private final NetHandlerPlayClient handler;
        private final WorldClient world;

        private ReplayPacket(Packet<?> packet, NetHandlerPlayClient handler, WorldClient world) {
            this.packet = packet;
            this.handler = handler;
            this.world = world;
        }
    }

    private BacktrackEntityState state(Entity entity) {
        BacktrackEntityState state = this.states.get(entity.getEntityId());
        if (state == null) {
            BacktrackEntityState created = new BacktrackEntityState();
            BacktrackEntityState previous = this.states.putIfAbsent(entity.getEntityId(), created);
            state = previous == null ? created : previous;
        }
        return state;
    }

    private static Vec3 position(Entity entity) {
        return new Vec3(entity.posX, entity.posY, entity.posZ);
    }

    private static void setTruePosition(IBacktrackEntityState state, Vec3 position, boolean ignoreInterpolation) {
        setTrueCoordinates(state, position);
        if (!ignoreInterpolation) {
            state.setBacktrackLerpX(position.xCoord);
            state.setBacktrackLerpY(position.yCoord);
            state.setBacktrackLerpZ(position.zCoord);
        }
        state.setBacktrackTruePosition(true);
    }

    private static void setTrueCoordinates(IBacktrackEntityState state, Vec3 position) {
        state.setBacktrackTrueX(position.xCoord);
        state.setBacktrackTrueY(position.yCoord);
        state.setBacktrackTrueZ(position.zCoord);
        state.setBacktrackTruePosition(true);
    }
}
