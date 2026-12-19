package omg.depchaivl.ryause.module.backtrack;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.handshake.client.C00Handshake;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.network.play.server.S2DPacketOpenWindow;
import net.minecraft.network.play.server.S2EPacketCloseWindow;
import net.minecraft.network.play.server.S2FPacketSetSlot;
import net.minecraft.network.play.server.S30PacketWindowItems;
import net.minecraft.network.status.client.C00PacketServerQuery;
import net.minecraft.network.status.server.S01PacketPong;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import omg.depchaivl.ryause.client.BotCheck;
import omg.depchaivl.ryause.client.Hypixel;
import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.combat.KillAuraModule;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.SliderSetting;
import omg.depchaivl.ryause.util.PlayerUtils;

/**
 * Port of Miau-Client's tri-mode Backtrack. The three modes are Blatant (classic packet queue), Normal (delayed
 * packet release driven by the packet age) and HitSync (window opened by a confirmed hit).
 */
public class BacktrackModule extends Module {
    private static final int BLATANT_MODE = 0;
    private static final int NORMAL_MODE = 1;
    private static final int HITSYNC_MODE = 2;
    private static final String[] MODES = {"Blatant", "Normal", "HitSync"};

    public static BacktrackModule instance;
    public static volatile boolean shouldLag;

    private final SliderSetting mode = mode("Mode", NORMAL_MODE, MODES);
    private final ButtonSetting legit = new ButtonSetting("Legit", false);
    private final ButtonSetting flushOnDamage = new ButtonSetting("Flush on damage", false);
    private final ButtonSetting ignoreTeam = new ButtonSetting("IgnoreTeam", true);
    private final ButtonSetting onlyKillaura = new ButtonSetting("OnlyKillaura", true);

    private final BacktrackClassic classicBacktrack;
    private final BacktrackModern modernBacktrack;
    private final BacktrackHitSync hitSyncBacktrack;
    private final BacktrackPacketController packetController = new BacktrackPacketController();
    private final BacktrackPacketQueue packetQueue = new BacktrackPacketQueue();
    private int lastMode = -1;

    public BacktrackModule(int key) {
        super("Backtrack", Category.network, key);
        instance = this;
        this.lite = true;
        this.registerSetting(this.mode);
        this.registerSetting(this.legit);
        this.registerSetting(this.flushOnDamage);
        this.registerSetting(this.ignoreTeam);
        this.registerSetting(this.onlyKillaura);
        this.classicBacktrack = new BacktrackClassic(this);
        this.modernBacktrack = new BacktrackModern(this);
        this.hitSyncBacktrack = new BacktrackHitSync(this);
        this.guiUpdate();
    }

    public BacktrackPacketController packetController() {
        return this.packetController;
    }

    public BacktrackPacketQueue packetQueue() {
        return this.packetQueue;
    }

    public boolean isBacktracking() {
        if (!this.isEnabled()) {
            return false;
        }
        if (this.isClassicMode() || this.isHitSyncMode()) {
            return shouldLag;
        }
        return this.modernBacktrack.isActive();
    }

    /** True while packets are being held back; replaces the old Backtrack's {@code holding} flag. */
    public static boolean isHolding() {
        BacktrackModule m = instance;
        return m != null && m.isBacktracking();
    }

    /** Releases every held packet (replayed, not dropped); replaces the old static {@code flush()}. */
    public static void flush() {
        BacktrackModule m = instance;
        if (m != null) {
            m.resetAll(true);
            m.packetController.flushReplayQueue();
        }
    }

    /** True while a backtracked target position is being shown; replaces the old {@code ghost} check. */
    public static boolean hasGhostTarget() {
        BacktrackModule m = instance;
        return m != null && m.isEnabled() && m.getBacktrackTarget() != null;
    }

    public Entity getBacktrackTarget() {
        if (this.isClassicMode()) {
            return this.classicBacktrack.getTarget();
        }
        if (this.isHitSyncMode()) {
            return this.hitSyncBacktrack.getTarget();
        }
        return this.modernBacktrack.getTarget();
    }

    public net.minecraft.util.Vec3 getBacktrackPosition() {
        if (this.isClassicMode()) {
            return this.classicBacktrack.getTargetPosition();
        }
        if (this.isHitSyncMode()) {
            return this.hitSyncBacktrack.getTargetPosition();
        }
        return this.modernBacktrack.getTargetPosition();
    }

    @Override
    public void guiUpdate() {
        int selected = this.selectedMode();
        if (selected != this.lastMode) {
            this.lastMode = selected;
            this.resetAll(true);
        }
        this.classicBacktrack.setSettingsVisible(this.isClassicMode());
        this.modernBacktrack.setSettingsVisible(this.isNormalMode());
        this.hitSyncBacktrack.setSettingsVisible(this.isHitSyncMode());
        this.legit.visibility = () -> false;
        this.flushOnDamage.visibility = () -> !this.isNormalMode();
        this.ignoreTeam.visibility = () -> true;
        this.onlyKillaura.visibility = () -> !this.isNormalMode();
    }

    @Override
    public void guiButtonToggled(ButtonSetting setting) {
        if (setting == this.onlyKillaura || setting == this.legit) {
            this.resetAll(true);
        }
        super.guiButtonToggled(setting);
    }

    @Override
    public void onEnable() {
        this.resetAll(false);
    }

    @Override
    public void onDisable() {
        this.resetAll(true);
        this.packetController.flushReplayQueue();
    }

    @Override
    public String getInfo() {
        if (this.isClassicMode()) {
            return this.classicBacktrack.getCurrentDelay() + "ms";
        }
        if (this.isHitSyncMode()) {
            return this.hitSyncBacktrack.getCurrentDelay() + "ms";
        }
        return this.modernBacktrack.getInfo();
    }

    @Override
    @SuppressWarnings("rawtypes")
    public boolean onReceivePacket(Packet packet, INetHandler handler) {
        if (!this.isEnabled()) {
            return true;
        }
        Packet<?> incoming = (Packet<?>) packet;
        if (this.isNormalMode()) {
            if (BacktrackPacketPolicy.isSessionBoundaryPacket(incoming)) {
                this.modernBacktrack.reset(false);
                return true;
            }
            SemanticEvent event = this.packetQueue.classify(incoming);
            this.modernBacktrack.packet(event);
            // Miau's pipeline keeps FIFO order: anything that arrives while older packets are still held waits behind
            // them, even when the classifier would let it through on its own.
            if (event.dispatchMode == 1
                    || (event.dispatchMode == 0 && !this.packetQueue.isEmpty())) {
                this.packetQueue.hold(event);
                return false;
            }
            if (event.dispatchMode == 2) {
                return false;
            }
            return true;
        }

        this.packetController.onReceivePacket(incoming);

        if (incoming instanceof S2DPacketOpenWindow) {
            this.resetAll(true);
            return true;
        }
        if (BacktrackPacketPolicy.isSessionBoundaryPacket(incoming)
                || BacktrackPacketPolicy.isTimelineResetPacket(incoming)) {
            this.classicBacktrack.reset(false);
            this.modernBacktrack.reset(false);
            this.hitSyncBacktrack.reset(false);
            this.packetController.clearReplayQueue();
            shouldLag = false;
            return true;
        }
        if (this.flushOnDamage.isToggled() && this.isLocalDamage(incoming)) {
            if (this.isClassicMode()) {
                this.classicBacktrack.reset(true);
            } else if (this.isHitSyncMode()) {
                this.hitSyncBacktrack.reset(true);
            } else {
                this.modernBacktrack.reset(true);
            }
            return true;
        }
        ReceivePacketEvent event = new ReceivePacketEvent(incoming);
        if (this.isClassicMode()) {
            this.classicBacktrack.onIncoming(event);
        } else if (this.isHitSyncMode()) {
            this.hitSyncBacktrack.onIncoming(event);
        }
        return !event.isCanceled();
    }

    @Override
    public void onUpdate() {
        if (!this.isEnabled()) {
            return;
        }
        this.packetController.onGameTick();
        ClientContext context = GameplayHelper.context();
        if (this.isNormalMode()) {
            if (!context.ready()) {
                GameplayHelper.clear();
                this.modernBacktrack.reset(false);
                shouldLag = false;
                return;
            }
            GameplayHelper.selectTarget(context);
            this.modernBacktrack.onEvent(context, new SemanticEvent(18));
            this.packetQueue.tick(this.modernBacktrack);
            this.packetController.onFrame();
            shouldLag = this.modernBacktrack.isActive();
            return;
        }
        if (!context.ready() || mc.currentScreen instanceof GuiContainer) {
            this.classicBacktrack.reset(false);
            this.modernBacktrack.reset(false);
            this.hitSyncBacktrack.reset(false);
            this.packetController.clearReplayQueue();
            shouldLag = false;
            return;
        }
        if (this.isClassicMode()) {
            this.classicBacktrack.onGameLoop(new RunGameLoopEvent());
            this.classicBacktrack.onQueuePacketClear();
        } else if (this.isHitSyncMode()) {
            this.hitSyncBacktrack.onGameLoop(new RunGameLoopEvent());
        }
        this.packetController.onFrame();
    }

    /** Called from {@code Hooks.onAttack} as soon as the local player starts an attack. */
    public void onAttack(EntityPlayer player, Entity target) {
        if (!this.isEnabled() || player == null || player != mc.thePlayer || !this.canUseAttackSource(target)) {
            return;
        }
        AttackEntityEvent event = new AttackEntityEvent(player, target);
        if (this.isClassicMode()) {
            this.classicBacktrack.onAttack(event);
        } else if (this.isHitSyncMode()) {
            this.hitSyncBacktrack.onAttack(event);
        }
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        if (!this.isEnabled() || !this.ready()) {
            return;
        }
        if (this.isClassicMode()) {
            this.classicBacktrack.onRender(event.partialTicks);
        } else if (this.isHitSyncMode()) {
            this.hitSyncBacktrack.onRender(event.partialTicks);
        } else {
            SemanticEvent frame = new SemanticEvent(6);
            frame.timerRenderPartialTicks = event.partialTicks;
            RenderManager manager = this.getRenderManager();
            frame.cameraX = manager.viewerPosX;
            frame.cameraY = manager.viewerPosY;
            frame.cameraZ = manager.viewerPosZ;
            this.modernBacktrack.onEvent(GameplayHelper.context(), frame);
        }
    }

    @SubscribeEvent
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (event.entity == this.getMinecraftPlayer()) {
            this.resetWorldState();
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        this.resetWorldState();
    }

    public void onNormalEvent(ClientContext context, SemanticEvent event) {
        this.modernBacktrack.onEvent(context, event);
        shouldLag = this.modernBacktrack.isActive();
    }

    public void onNormalPacket(SemanticEvent event) {
        this.modernBacktrack.packet(event);
        shouldLag = this.modernBacktrack.isActive();
    }

    public static boolean shouldPassBacktrackImmediately(Packet<?> packet) {
        if (packet instanceof C00Handshake
                || packet instanceof C00PacketServerQuery
                || packet instanceof S02PacketChat
                || packet instanceof S01PacketPong
                || packet instanceof S2DPacketOpenWindow
                || packet instanceof S2EPacketCloseWindow
                || packet instanceof S30PacketWindowItems
                || packet instanceof S2FPacketSetSlot) {
            return true;
        }
        return packet instanceof S29PacketSoundEffect
                && BacktrackPacketPolicy.isImmediateSound(((S29PacketSoundEffect) packet).getSoundName());
    }

    public static boolean shouldPassMovementImmediately(Packet<?> packet) {
        return shouldPassBacktrackImmediately(packet);
    }

    public EntityPlayer getMinecraftPlayer() {
        return mc.thePlayer;
    }

    public World getWorld() {
        return mc.theWorld;
    }

    public RenderManager getRenderManager() {
        return mc.getRenderManager();
    }

    public boolean isSingleplayer() {
        return mc.isSingleplayer();
    }

    public boolean hasServerData() {
        return mc.getCurrentServerData() != null;
    }

    public boolean isSpectator() {
        return mc.playerController != null
                && mc.playerController.getCurrentGameType()
                == net.minecraft.world.WorldSettings.GameType.SPECTATOR;
    }

    public boolean isTrackableTarget(EntityPlayer player) {
        return player != null
                && player != mc.thePlayer
                && !BotCheck.isBot(player)
                && !PlayerUtils.isFriend(player)
                && !this.isIgnoredTeam(player);
    }

    public boolean isOnlyKillaura() {
        return this.onlyKillaura.isToggled();
    }

    public boolean isKillauraTarget(Entity target) {
        return target != null
                && KillAuraModule.instance != null
                && KillAuraModule.instance.isEnabled()
                && KillAuraModule.target != null
                && KillAuraModule.target.entity == target;
    }

    public boolean isIgnoredTeam(EntityPlayer player) {
        return this.ignoreTeam.isToggled() && Hypixel.sameTeam(player);
    }

    public boolean ready() {
        return mc.thePlayer != null && mc.theWorld != null;
    }

    /**
     * Ryause's Blink only delays outbound packets, so it can never clash with inbound Backtrack bookkeeping.
     */
    public boolean inboundBlinkActive() {
        return false;
    }

    private boolean canUseAttackSource(Entity target) {
        if (target == null || BotCheck.isBot(target)) {
            return false;
        }
        return !this.isOnlyKillaura() || this.isKillauraTarget(target);
    }

    private boolean isLocalDamage(Packet<?> packet) {
        if (!(packet instanceof S19PacketEntityStatus) || mc.theWorld == null || mc.thePlayer == null) {
            return false;
        }
        S19PacketEntityStatus status = (S19PacketEntityStatus) packet;
        return status.getOpCode() == 2 && status.getEntity(mc.theWorld) == mc.thePlayer;
    }

    public boolean isClassicMode() {
        return this.selectedMode() == BLATANT_MODE;
    }

    public boolean isNormalMode() {
        return this.selectedMode() == NORMAL_MODE;
    }

    public boolean isHitSyncMode() {
        return this.selectedMode() == HITSYNC_MODE;
    }

    private int selectedMode() {
        int selected = (int) this.mode.getInput();
        return Math.max(BLATANT_MODE, Math.min(HITSYNC_MODE, selected));
    }

    private void resetWorldState() {
        GameplayHelper.clear();
        this.resetAll(false);
    }

    private void resetAll(boolean replay) {
        this.classicBacktrack.reset(replay);
        this.modernBacktrack.reset(replay);
        this.hitSyncBacktrack.reset(replay);
        if (!replay) {
            this.packetController.clearReplayQueue();
        }
        shouldLag = false;
    }

    private static SliderSetting mode(String name, int value, String[] options) {
        return new SliderSetting(name, "", "", value, 0, options.length - 1, 1, options, null);
    }
}
