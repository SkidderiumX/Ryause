package omg.depchaivl.ryause.module.backtracktest;

import java.awt.Color;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S06PacketUpdateHealth;
import net.minecraft.network.play.server.S13PacketDestroyEntities;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S18PacketEntityTeleport;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S1CPacketEntityMetadata;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import omg.depchaivl.ryause.client.BotCheck;
import omg.depchaivl.ryause.module.HudModule;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.SliderSetting;
import omg.depchaivl.ryause.util.PlayerUtils;

public final class BacktrackHitSync {
    private static final String[] ESP_MODES = {"None", "Box"};
    private static final String[] COLOR_MODES = {"Custom", "HUD"};

    private final BacktrackTestModule owner;
    private final SliderSetting nextBacktrackDelay = slider("Next backtrack delay", "ms", 0, 0, 2000, 10);
    private final SliderSetting maxDelay = slider("Max delay", "ms", 80, 0, 2000, 10);
    private final SliderSetting minDelay = slider("Min delay", "ms", 80, 0, 2000, 10);
    private final SliderSetting distanceMin = slider("Distance min", "", 2, 0, 6, 0.1);
    private final SliderSetting distanceMax = slider("Distance max", "", 3, 0, 6, 0.1);
    private final ButtonSetting onlyNeed = new ButtonSetting("Smart", true);
    private final SliderSetting espMode = mode("ESP mode", 1, ESP_MODES);
    private final SliderSetting colorMode = mode("Color mode", 1, COLOR_MODES);
    private final ColorSetting espColor = new ColorSetting("ESP color", 0, 255, 0);
    private final ConcurrentLinkedQueue<QueuedBacktrackPacket> packetQueue = new ConcurrentLinkedQueue<QueuedBacktrackPacket>();
    private final ConcurrentLinkedDeque<BacktrackPosition> positions = new ConcurrentLinkedDeque<BacktrackPosition>();
    private final AtomicLong sequence = new AtomicLong();
    private final BacktrackSyncState syncState = new BacktrackSyncState();
    private EntityLivingBase target;
    private long delayForNextBacktrack;
    private int currentDelay;
    private boolean shouldRender = true;
    private boolean ignoreWholeTick;
    private boolean syncCooldownPending;

    public BacktrackHitSync(BacktrackTestModule owner) {
        this.owner = owner;
        owner.registerSetting(this.nextBacktrackDelay);
        owner.registerSetting(this.maxDelay);
        owner.registerSetting(this.minDelay);
        owner.registerSetting(this.distanceMin);
        owner.registerSetting(this.distanceMax);
        owner.registerSetting(this.onlyNeed);
        owner.registerSetting(this.espMode);
        owner.registerSetting(this.colorMode);
        owner.registerSetting(this.espColor);
        this.rollDelay();
    }

    public void setSettingsVisible(final boolean visible) {
        this.nextBacktrackDelay.visibility = () -> visible;
        this.maxDelay.visibility = () -> visible;
        this.minDelay.visibility = () -> visible;
        this.distanceMin.visibility = () -> visible;
        this.distanceMax.visibility = () -> visible;
        this.onlyNeed.visibility = () -> visible;
        this.espMode.visibility = () -> visible;
        this.colorMode.visibility = () -> visible && (int) this.espMode.getInput() == 1;
        this.espColor.visibility = () -> visible && (int) this.espMode.getInput() == 1
                && (int) this.colorMode.getInput() == 0;
    }

    public void onIncoming(ReceivePacketEvent event) {
        Packet<?> packet = event.getPacket();
        if (event.isCanceled() || this.inboundBlinkActive()) {
            return;
        }
        if (!this.canOperate()) {
            this.clearPackets(true, true);
            this.clearSyncState();
            this.target = null;
            return;
        }
        if (this.handleSyncHitConfirmation(packet)) {
            return;
        }
        if (!this.syncState.hasDelayWindow() && this.packetQueue.isEmpty() && this.replayQueueEmpty()) {
            return;
        }
        if (BacktrackTestModule.shouldPassBacktrackImmediately(packet) || this.handleSafetyPacket(packet)) {
            return;
        }
        if (this.target != null && ((packet instanceof S14PacketEntity
                && PacketAccess.relativeId((S14PacketEntity) packet) == this.target.getEntityId())
                || (packet instanceof S18PacketEntityTeleport
                && ((S18PacketEntityTeleport) packet).getEntityId() == this.target.getEntityId()))) {
            Vec3 truePosition = this.truePosition(this.target);
            if (truePosition != null) {
                this.positions.offerLast(new BacktrackPosition(
                        truePosition.xCoord,
                        truePosition.yCoord,
                        truePosition.zCoord,
                        System.currentTimeMillis()));
            }
        }
        event.setCanceled(true);
        this.packetQueue.offer(new QueuedBacktrackPacket(
                packet, System.currentTimeMillis(), this.sequence.incrementAndGet()));
    }

    public void onGameLoop(RunGameLoopEvent event) {
        this.tickSync();
        this.ignoreWholeTick = false;
    }

    public void onAttack(AttackEntityEvent event) {
        if (event.entityPlayer != this.owner.getMinecraftPlayer() || !this.isSelected(event.target)) {
            return;
        }
        if (this.target != event.target) {
            this.clearPackets(true, true);
            this.reset();
        }
        if (event.target instanceof EntityLivingBase) {
            this.target = (EntityLivingBase) event.target;
            this.armSyncHit();
        }
    }

    public void onRender(float partialTicks) {
        if (!this.shouldBacktrack() || !this.shouldRender || this.target == null
                || !this.hasTruePosition(this.target) || (int) this.espMode.getInput() != 1) {
            return;
        }
        Vec3 position = this.interpolatedPosition(this.target);
        double x = position.xCoord - this.owner.getRenderManager().viewerPosX;
        double y = position.yCoord - this.owner.getRenderManager().viewerPosY;
        double z = position.zCoord - this.owner.getRenderManager().viewerPosZ;
        AxisAlignedBB box = this.target.getEntityBoundingBox().offset(
                x - this.target.posX,
                y - this.target.posY,
                z - this.target.posZ);
        Color color = (int) this.colorMode.getInput() == 1
                ? new Color(HudModule.theme.getRGB(0.0D))
                : new Color(this.espColor.getRGB());
        BacktrackEspRenderer.draw(box, color);
    }

    public void reset(boolean replay) {
        this.clearPackets(replay, true);
        this.target = null;
        this.ignoreWholeTick = false;
        this.clearSyncState();
    }

    public int getCurrentDelay() {
        return this.currentDelay;
    }

    public EntityLivingBase getTarget() {
        return this.target != null && !this.target.isDead && this.getCurrentDelay() > 0 ? this.target : null;
    }

    public Vec3 getTargetPosition() {
        return this.getTarget() == null ? null : this.truePosition(this.target);
    }

    private void tickSync() {
        long now = System.currentTimeMillis();
        this.updateSyncState(now);
        if (!this.syncState.hasDelayWindow()) {
            if (!this.packetQueue.isEmpty()) {
                this.clearPackets(true, false);
            }
            BacktrackTestModule.shouldLag = false;
            return;
        }
        if (!this.canMaintainSyncWindow()) {
            this.finishSyncWindow(now, true);
            return;
        }
        this.shouldRender = true;
        BacktrackTestModule.shouldLag = true;
    }

    private boolean canMaintainSyncWindow() {
        if (!this.shouldBacktrack() || this.target == null || !this.hasTruePosition(this.target)
                || this.inboundBlinkActive()) {
            return false;
        }
        Vec3 position = this.truePosition(this.target);
        double trueDistance = this.owner.getMinecraftPlayer().getDistance(
                position.xCoord, position.yCoord, position.zCoord);
        double clientDistance = this.owner.getMinecraftPlayer().getDistance(
                this.target.posX, this.target.posY, this.target.posZ);
        return BacktrackState.shouldKeepSyncWindow(
                this.onlyNeed.isToggled(),
                trueDistance,
                clientDistance,
                this.distanceToEntityAt(this.target, position),
                this.maximumDistance());
    }

    private void armSyncHit() {
        long now = System.currentTimeMillis();
        this.updateSyncState(now);
        if (!this.canOperate()
                || this.owner.getMinecraftPlayer().getHealth() <= 0.0F
                || this.owner.isSpectator()
                || this.owner.getMinecraftPlayer().ticksExisted <= 20
                || this.inboundBlinkActive()
                || now < this.delayForNextBacktrack) {
            return;
        }
        this.syncState.armHit(now, this.syncConfirmationTimeoutMs());
    }

    private boolean handleSyncHitConfirmation(Packet<?> packet) {
        if (!(packet instanceof S19PacketEntityStatus) || this.target == null) {
            return false;
        }
        S19PacketEntityStatus statusPacket = (S19PacketEntityStatus) packet;
        if (statusPacket.getOpCode() != 2
                || statusPacket.getEntity(this.owner.getWorld()) != this.target) {
            return false;
        }
        long now = System.currentTimeMillis();
        this.updateSyncState(now);
        if (!this.syncState.confirmHit(now, this.supposedDelay())) {
            return true;
        }
        this.syncCooldownPending = false;
        this.ignoreWholeTick = false;
        this.shouldRender = this.syncState.hasDelayWindow();
        BacktrackTestModule.shouldLag = this.syncState.hasDelayWindow();
        return true;
    }

    private void updateSyncState(long now) {
        this.syncState.expireAwaitingHit(now);
        if (this.syncState.isDelayExpired(now)) {
            this.clearPackets(true, false);
            this.syncState.clearDelayWindow();
            this.syncCooldownPending = true;
        }
        if (this.syncCooldownPending && !this.syncState.isAwaitingHit()
                && !this.syncState.hasDelayWindow()) {
            this.armNextBacktrack(now);
            this.syncCooldownPending = false;
        }
    }

    private void finishSyncWindow(long now, boolean armCooldown) {
        boolean hadDelayWindow = this.syncState.hasDelayWindow();
        this.clearPackets(true, false);
        this.syncState.reset();
        this.syncCooldownPending = false;
        if (armCooldown && hadDelayWindow) {
            this.armNextBacktrack(now);
        }
    }

    private void armNextBacktrack(long now) {
        long delay = Math.max(0L, (long) this.nextBacktrackDelay.getInput());
        this.delayForNextBacktrack = now > Long.MAX_VALUE - delay ? Long.MAX_VALUE : now + delay;
        this.rollDelay();
    }

    private int syncConfirmationTimeoutMs() {
        return Math.max(150, Math.min(500, this.supposedDelay() + 150));
    }

    private boolean handleSafetyPacket(Packet<?> packet) {
        if (packet instanceof S06PacketUpdateHealth
                && ((S06PacketUpdateHealth) packet).getHealth() <= 0.0F) {
            this.clearPackets(true, true);
            this.clearSyncState();
            return true;
        }
        if (packet instanceof S13PacketDestroyEntities && this.target != null) {
            for (int entityId : ((S13PacketDestroyEntities) packet).getEntityIDs()) {
                if (entityId == this.target.getEntityId()) {
                    this.clearPackets(true, true);
                    this.reset();
                    return true;
                }
            }
        }
        if (packet instanceof S1CPacketEntityMetadata && this.target != null
                && ((S1CPacketEntityMetadata) packet).getEntityId() == this.target.getEntityId()) {
            List<net.minecraft.entity.DataWatcher.WatchableObject> metadata =
                    ((S1CPacketEntityMetadata) packet).func_149376_c();
            if (metadata == null) {
                return true;
            }
            for (net.minecraft.entity.DataWatcher.WatchableObject value : metadata) {
                if (value.getDataValueId() == 6) {
                    try {
                        double health = Double.parseDouble(String.valueOf(value.getObject()));
                        if (!Double.isNaN(health) && health <= 0.0D) {
                            this.clearPackets(true, true);
                            this.reset();
                            return true;
                        }
                    } catch (NumberFormatException ignored) {
                        return true;
                    }
                }
            }
            return true;
        }
        return packet instanceof S19PacketEntityStatus
                && this.target != null
                && ((S19PacketEntityStatus) packet).getEntity(this.owner.getWorld()) == this.target;
    }

    private void clearPackets(boolean replay, boolean stopRendering) {
        QueuedBacktrackPacket queued;
        while ((queued = this.packetQueue.poll()) != null) {
            if (replay) {
                this.replayIncoming(queued.getPacket());
            }
        }
        this.positions.clear();
        BacktrackTestModule.shouldLag = false;
        if (stopRendering) {
            this.shouldRender = false;
            this.ignoreWholeTick = true;
        }
    }

    private void replayIncoming(Packet<?> packet) {
        this.owner.packetController().scheduleReplay(packet);
    }

    private void clearSyncState() {
        this.syncState.reset();
        this.syncCooldownPending = false;
    }

    private void reset() {
        this.target = null;
        BacktrackTestModule.shouldLag = false;
    }

    private boolean shouldBacktrack() {
        return this.owner.isEnabled()
                && this.canOperate()
                && this.target != null
                && this.owner.getMinecraftPlayer().getHealth() > 0.0F
                && (this.target.getHealth() > 0.0F || Float.isNaN(this.target.getHealth()))
                && !this.owner.isSpectator()
                && System.currentTimeMillis() >= this.delayForNextBacktrack
                && this.isSelected(this.target)
                && this.owner.getMinecraftPlayer().ticksExisted > 20
                && !this.ignoreWholeTick;
    }

    private boolean canOperate() {
        return this.owner.ready()
                && !this.owner.isSingleplayer()
                && this.owner.hasServerData();
    }

    private boolean inboundBlinkActive() {
        return this.owner.inboundBlinkActive();
    }

    private boolean isSelected(Entity entity) {
        if (!(entity instanceof EntityLivingBase) || entity == this.owner.getMinecraftPlayer()) {
            return false;
        }
        EntityLivingBase living = (EntityLivingBase) entity;
        if (!living.isEntityAlive() || living.isInvisible()) {
            return false;
        }
        if (BotCheck.isBot(entity)) {
            return false;
        }
        if (entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entity;
            if (player.isSpectator()) {
                return false;
            }
            if (PlayerUtils.isFriend(player)) {
                return false;
            }
            return !this.owner.isIgnoredTeam(player);
        }
        return isLiquidBounceMob(entity);
    }

    private static boolean isLiquidBounceMob(Entity entity) {
        return entity instanceof EntityMob
                || entity instanceof EntityVillager
                || entity instanceof EntitySlime
                || entity instanceof EntityGhast
                || entity instanceof EntityDragon;
    }

    private void rollDelay() {
        int minimum = (int) Math.min(this.minDelay.getInput(), this.maxDelay.getInput());
        int maximum = (int) Math.max(this.minDelay.getInput(), this.maxDelay.getInput());
        this.currentDelay = minimum == maximum
                ? minimum
                : minimum + (int) (Math.random() * (maximum - minimum + 1));
    }

    private int supposedDelay() {
        return this.currentDelay;
    }

    private double minimumDistance() {
        return Math.min(this.distanceMin.getInput(), this.distanceMax.getInput());
    }

    private double maximumDistance() {
        return Math.max(this.distanceMin.getInput(), this.distanceMax.getInput());
    }

    private double distanceToEntityAt(Entity entity, Vec3 position) {
        return this.distanceToBox(entity.getEntityBoundingBox().offset(
                position.xCoord - entity.posX,
                position.yCoord - entity.posY,
                position.zCoord - entity.posZ));
    }

    private double distanceToBox(AxisAlignedBB box) {
        Vec3 eyes = this.owner.getMinecraftPlayer().getPositionEyes(1.0F);
        double x = Math.max(box.minX, Math.min(eyes.xCoord, box.maxX));
        double y = Math.max(box.minY, Math.min(eyes.yCoord, box.maxY));
        double z = Math.max(box.minZ, Math.min(eyes.zCoord, box.maxZ));
        return eyes.distanceTo(new Vec3(x, y, z));
    }

    private boolean replayQueueEmpty() {
        return this.owner.packetController().isReplayQueueEmpty();
    }

    private boolean hasTruePosition(Entity entity) {
        return this.owner.packetController().hasTruePosition(entity);
    }

    private Vec3 truePosition(Entity entity) {
        return this.owner.packetController().getTruePosition(entity);
    }

    private Vec3 interpolatedPosition(Entity entity) {
        return this.owner.packetController().getInterpolatedPosition(entity);
    }

    private static SliderSetting slider(String name, String suffix, double value,
                                        double min, double max, double step) {
        return new SliderSetting(name, "", suffix, value, min, max, step, null, null);
    }

    private static SliderSetting mode(String name, int value, String[] options) {
        return new SliderSetting(name, "", "", value, 0, options.length - 1, 1, options, null);
    }
}
