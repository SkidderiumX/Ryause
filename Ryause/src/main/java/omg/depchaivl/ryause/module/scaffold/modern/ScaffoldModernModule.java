// Port of raven-bS Scaffold (keystrokesmod.module.impl.player.Scaffold) to Ryause.
// Raven events/hooks are bridged to Ryause Module lifecycle: PreUpdate -> onPreUpdate(),
// Pre/PostPlayerInput -> onPostPlayerInputAlways(), SendPacketEvent -> onSendPacket(),
// RotationHelper.setRotations -> getRotations() via RotationManager (source SCAFFOLD).
package omg.depchaivl.ryause.module.scaffold.modern;

import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.scaffold.IMixinItemRenderer;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.backtrack.GroupSetting;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.SliderSetting;
import omg.depchaivl.ryause.util.FakeRotation;
import omg.depchaivl.ryause.util.PlayerUtils;
import omg.depchaivl.ryause.util.TimerUtils;
import omg.depchaivl.ryause.util.RenderUtils;
import omg.depchaivl.ryause.util.RotationUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.potion.Potion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.client.config.GuiButtonExt;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.Arrays;

public class ScaffoldModernModule extends Module {
    public static ScaffoldModernModule instance;
    private boolean rotationsValid;
    // Fake rotation visuals, copied from Classic: the mode starts when this
    // delegate first sends rotations after being enabled.
    private SliderSetting fakeRotationSetting;
    private FakeRotation fakeRotation = FakeRotation.None;
    private final TimerUtils startTimer = new TimerUtils();
    private float startPitch;
    private boolean fakeStarted;

    /** Raven InputState equivalent, backed by the live movement input. */
    private static final class InputState {
        float forward; float strafe; boolean jump; boolean sneak;
        InputState(float forward, float strafe, boolean jump, boolean sneak) {
            this.forward = forward; this.strafe = strafe; this.jump = jump; this.sneak = sneak;
        }
        float getForward() { return forward; }
        float getStrafe() { return strafe; }
        boolean isJump() { return jump; }
        boolean isSneak() { return sneak; }
        void setForward(float v) { forward = v; }
        void setStrafe(float v) { strafe = v; }
        void setJump(boolean v) { jump = v; }
        void setSneak(boolean v) { sneak = v; }
    }

    private static final String[] TELLY_OPTIONS = {"Short", "Long"};
    private static final String[] KEEP_Y_OPTIONS = {"Telly A", "Telly B"};
    private static final String[] DEBUG_OPTIONS = {"None", "Basic", "Verbose", "Visual"};
    private static final double ROTATION_INCREMENT = (double) 0.0096f;
    private static final float TAKEOFF_YAW_MIN = 90.0F;
    private static final float TAKEOFF_YAW_MAX = 95.0F;
    private static final float AIRBORNE_YAW_MIN = 30.0F;
    private static final float AIRBORNE_YAW_MAX = 35.0F;
    private static final float LONG_TELLY_SMOOTH_TICKS = 9.0F;
    private static final int LOOK_DIAGONAL_BUCKETS = 1;
    private static final int GROUND_BUCKET_SEARCH_RADIUS = 1;
    private static final float GROUND_YAW_HOLD_ANGLE = 112.5F;
    private static final int GROUND_DIAGONAL_BUCKETS = 1;
    private static final int SPRINT_JUMP_HOLD_TICKS = 1;
    private static final float SPRINT_JUMP_ALIGNMENT = 12.0F;
    private static final int LOOK_LOCK_MISS_LIMIT = 4;
    private static final float YAW_BUCKET_STEP = 1.0F;
    private static final double[] FACE_SAMPLE_OFFSETS = new double[]{
            0.03125, 0.09375, 0.15625, 0.21875, 0.28125, 0.34375, 0.40625, 0.46875,
            0.53125, 0.59375, 0.65625, 0.71875, 0.78125, 0.84375, 0.90625, 0.96875
    };
    private static final double[] FACE_MIN_OFFSET = {0.0};
    private static final double[] FACE_MAX_OFFSET = {1.0};
    private static final double[] TOP_FACE_SAMPLES = {0.5, 0.25, 0.75};
    private static final double[] SIDE_FACE_SAMPLES = {0.5, 0.8, 0.2};
    private static final float ACTIVATION_SMOOTH_TICKS = 3.0F;
    private static final float ACTIVATION_YAW_LAG = 0.72F;
    private static final EnumFacing[] HORIZONTAL_FACES = {EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST};
    private static final EnumFacing[] PLACEMENT_FACES = {EnumFacing.UP, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST};
    private static final float SPRINT_MAX_YAW_OFFSET = 50.0F;
    private static final float MOUSE_ROTATION_INCREMENT = 0.023437500F;
    private static final float MIN_YAW_JITTER = 0.11F;
    private static final float MAX_YAW_JITTER = 0.46F;

    private final SliderSetting tellyMode;
    private final SliderSetting keepMode;
    private final SliderSetting multiplace;
    private final SliderSetting iceThreshold;
    private final SliderSetting clickSpeed;
    private final SliderSetting debugMode;
    private final SliderSetting edgeDistance;
    private final SliderSetting sneakDelay;
    private final ButtonSetting tellyOnJump;
    private final ButtonSetting autoSwap;
    private final ButtonSetting spoofItem;
    private final ButtonSetting showBlocks;
    private final ButtonSetting editPosition;
    private final ButtonSetting keepYOnRightClick;
    private final ButtonSetting disableOnJumpPotion;
    private final ButtonSetting sneakEnabled;
    private final ButtonSetting silentSwing;
    private final ButtonSetting alwaysSprint;

    private float posX = Float.NaN;
    private float posY = Float.NaN;
    private float relativePosX = Float.NaN;
    private float relativePosY = Float.NaN;
    private ScaffoldTimer fadeTimer;
    private ScaffoldTimer fadeInTimer;
    private float previousAlpha;

    private int originalSlot = -1;
    private boolean hasSwapped;
    private int heldBlockCount = -1;
    private int keepYStage;
    private int keepYStartHeight = 256;
    private boolean useCurrentHeight;
    private boolean eagleSneaking;
    private int eagleReleaseTicks = -1;
    private boolean sprintSuppressed;
    private boolean sprintWasPressed;
    private boolean sprintStopRequested;
    private int sprintToggleCooldown;

    private final Vec3[] predictedPositions = new Vec3[5];
    private boolean hasPrediction;
    private EntityPlayerSP predictionInputPlayer;
    private float predictionInputYaw = Float.NaN;
    private final Placement[] candidates = new Placement[16];
    private BlockPos neededBlock;

    private int longTellyMissTicks;
    private BlockPos verificationBlock;
    private int verificationDelayTicks;
    private int revertedPlacementCount;
    private int longTellyYawBucket;
    private boolean longTellySprintJump = true;
    private boolean longTellyWasAirborne;
    private boolean longTellyNeedsSideUpdate = true;
    private boolean longTellyWasEngaged;
    private double previousVerticalMotion;
    private int lastGroundX;
    private int lastGroundZ;
    private int ticksSinceGrounded = 99;
    private int longTellyRowY;
    private int longTellySide = 1;
    private boolean hasLongTellyOrigin;
    private int longTellyOriginX;
    private int longTellyOriginZ;
    private int longTellyForwardX;
    private int longTellyForwardZ;
    private int longTellyLateralX;
    private int longTellyLateralZ;
    private final BlockPos[] queuedBlocks = new BlockPos[8];
    private final int[] queueRetryTicks = new int[8];
    private int queuedBlockCount;
    private int pendingQueueIndex = -1;
    private int queueCursor;
    private int strafeTapCooldown;
    private int queueStallTicks;
    private int skippedQueueMask;
    private float longTellyAimYaw;
    private float longTellyAimPitch;
    private Placement pendingPlacement;
    private boolean pendingPlacementReady;

    private int placementDelayTicks;
    private float yaw = -180.0F;
    private float pitch;
    private boolean canRotate;
    private boolean tellyJumping;
    private boolean takeoffLatched;
    private boolean placedThisTick;
    private int placementAttemptsThisTick;
    private float lastSentYaw;
    private float lastSentPitch;
    private float previousSentPitch;
    private float takeoffPitch;
    private int activationTicks;
    private int jumpHoldTicks;
    private int groundPlacementSide = 1;
    private boolean movingCardinally;
    private int lookSide = 1;
    private boolean lookingStraightBack;
    private float activationYawAccumulator;
    private boolean rotationSentThisTick;
    private boolean rotationSentLastTick;
    private boolean movementFixActive;
    private float rotationEaseRate = 1.0F;
    private int cardinalSide = 1;
    private float continuousCameraYaw;
    private boolean hasCameraYaw;
    private float yawGridBase;
    private int groundMissTicks;
    private boolean rotationEaseStarted;
    private float rotationEaseSlowdown;
    private int lastYawBucket;
    private boolean diagonalMovement;
    private float targetYaw;
    private float targetPitch;
    private float pendingYawJitter;
    private float lastBaseYaw;
    private float lastBasePitch;
    private float yawJitterAmplitude = 0.28F;

    private boolean sendingPlacement;
    private long nextClickAt;
    private int clickCount;
    private long clickWindowStart;
    private float measuredClickCps;
    private char clickState = 'D';
    private boolean sendingAutoClick;

    private float debugSnappedYaw;
    private float debugVerifiedYaw;
    private float debugSentYaw;
    private int debugTicks;
    private float debugYawGridOffset;
    private float debugMovementYawOffset;
    private int debugAimSelection;
    private int debugAimScore = -1;
    private int debugCandidateCount;
    private double debugOverhang;
    private Vec3 lastPlacementHit;
    private long lastPlacementTime;
    private char debugLongTellyStatus = '-';
    private char debugPlacementStatus = '-';
    private char debugMissingPlacementReason = 'n';
    private float debugPlacementPitchDelta;
    private float debugMaxPlacementPitchDelta;

    public ScaffoldModernModule(int key) {
        super("Scaffold (Modern)", Category.player, key);
        this.lite = true;
        instance = this;
        // Raven mode sliders can be disabled (getInput() == -1); Ryause modes use index 0 = "Disabled".
        this.registerSetting(tellyMode = new SliderSetting("Telly", "", "", 0, 0, 2, 1,
                new String[]{"Disabled", "Short", "Long"}, null));
        this.registerSetting(keepMode = new SliderSetting("Keep Y", "", "", 0, 0, 2, 1,
                new String[]{"Disabled", "Telly A", "Telly B"}, null));
        this.registerSetting(multiplace = new SliderSetting("Multi-place", "", "", 1, 1, 3, 1, null, null));
        this.registerSetting(clickSpeed = new SliderSetting("Click speed", "", " CPS", 0.0, 0.0, 20.0, 0.5, null, null));
        this.registerSetting(iceThreshold = new SliderSetting("Ice threshold", "", "", -0.60, -0.60, 0.60, 0.01, null, null));
        this.registerSetting(autoSwap = new ButtonSetting("Auto swap", true));
        this.registerSetting(disableOnJumpPotion = new ButtonSetting("Disable on jump potion", false));
        this.registerSetting(keepYOnRightClick = new ButtonSetting("Keep Y on RMB", false));
        this.registerSetting(tellyOnJump = new ButtonSetting("Telly on jump", false));
        GroupSetting sneakGroup = new GroupSetting("Sneak");
        this.registerSetting(sneakGroup);
        this.registerSetting(sneakEnabled = new ButtonSetting("Enabled", false));
        this.registerSetting(edgeDistance = new SliderSetting("Edge distance", "", "", 0.13, 0.0, 0.5, 0.01, null, null));
        this.registerSetting(sneakDelay = new SliderSetting("Sneak delay", "", "ms", 80.0, 0.0, 500.0, 1.0, null, null));
        this.registerSetting(showBlocks = new ButtonSetting("Show block count", false));
        this.registerSetting(silentSwing = new ButtonSetting("Silent swing", false));
        this.registerSetting(spoofItem = new ButtonSetting("Spoof item", false));
        this.registerSetting(alwaysSprint = new ButtonSetting("Sprint", false));
        this.registerSetting(editPosition = new ButtonSetting("Edit position"));
        this.registerSetting(debugMode = new SliderSetting("Debug", "", "", 0, 0, 3, 1, DEBUG_OPTIONS, null));
        this.registerSetting(fakeRotationSetting = new SliderSetting("Rotation (fake)", "", "", 0, 0, 3, 1,
                new String[]{"None", "Smooth", "Forward", "Spin"}, null));
        // Raven closetModule: handled by the CLOSET set in ModuleManager (Scaffold Test added there).
        guiUpdate();
    }

    @Override
    public void onEnable() {
        originalSlot = (mc.thePlayer != null) ? mc.thePlayer.inventory.currentItem : -1;
        hasSwapped = false;
        heldBlockCount = -1;
        placementDelayTicks = 3;
        yaw = -180.0F;
        pitch = 0.0F;
        canRotate = false;
        rotationSentThisTick = false;
        rotationSentLastTick = false;
        movementFixActive = false;
        fakeStarted = false;
        resetMovementState();
        cardinalSide = 1;
        sprintSuppressed = false;
        sprintWasPressed = false;

        neededBlock = null;
        debugAimSelection = 0;
        debugOverhang = 0.0;
        lastPlacementHit = null;
        lastPlacementTime = 0L;
        longTellySide = 1;
        keepYStage = 0;
        keepYStartHeight = 256;
        useCurrentHeight = false;
        placedThisTick = false;
        placementAttemptsThisTick = 0;
    }

    @Override
    public void onDisable() {
        if (mc.thePlayer != null && hasSwapped && originalSlot != -1) {
            ScaffoldUtils.switchSlot(originalSlot, false);
        }
        originalSlot = -1;
        hasSwapped = false;
        rotationsValid = false;
        movementFixActive = false;
        fakeStarted = false;
        if (sprintSuppressed) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(),
                    sprintWasPressed || ScaffoldUtils.isBindDown(mc.gameSettings.keyBindSprint));
            sprintSuppressed = false;
        }
        resetMovementState();
    }

    @Override
    public void onPreUpdate() {
        updateSpoofedItem();
        if (!ScaffoldUtils.nullCheck()) {
            return;
        }
        Vec3 position = mc.thePlayer.getPositionVector();

        beginTick();
        logTickState(mc.thePlayer, position);
        updateKeepYState(mc.thePlayer, position);
        selectPlacementStack(mc.thePlayer);
        boolean longTellyEngaged = updateLongTellyState(mc.thePlayer, position);

        float cameraYaw = updateCameraYaw(mc.thePlayer.rotationYaw);

        float movementYaw = getMovementYaw(cameraYaw, getForwardInput(), getStrafeInput());
        float referenceServerYaw = getServerYaw();
        float backwardYaw = unwrapYaw(movementYaw - 180.0F, referenceServerYaw);
        float diagonalYaw = isDiagonalMovement(movementYaw)
                ? backwardYaw
                : unwrapYaw(movementYaw - 135.0F * (float) updateCardinalSide(movementYaw), referenceServerYaw);

        if (!canRotate) {
            if (yaw == -180.0F && pitch == 0.0F) {
                pitch = quantizeRotation(85.0F);
            }
            yaw = quantizeRotation(diagonalYaw);
        }

        yawGridBase = cameraYaw;

        boolean flatGround = mc.thePlayer.onGround && !tellyJumping && !isTellyTakeoff();
        if (flatGround) {
            yaw = quantizeRotation(diagonalYaw);
            canRotate = true;
        }

        boolean shortDiagonal = isShortDiagonalJump();
        Placement placement = flatGround ? null : findPlacement();
        debugPlacementStatus = flatGround ? 'F' : (placement == null ? debugMissingPlacementReason : 'g');
        aimAtPlacement(placement, referenceServerYaw, mc.thePlayer, position);

        boolean tellyRotating = tellyJumping || isTellyTakeoff();

        Vec3 motion = new Vec3(mc.thePlayer.motionX, mc.thePlayer.motionY, mc.thePlayer.motionZ);
        float previousYaw = rotationSentLastTick ? lastSentYaw : cameraYaw;
        float previousPitch = rotationSentLastTick ? lastSentPitch : mc.thePlayer.rotationPitch;

        boolean urgent = !rotationSentLastTick
                || isUnsupportedAt(position.xCoord, position.zCoord)
                || isUnsupportedAt(position.xCoord + motion.xCoord * 2.0, position.zCoord + motion.zCoord * 2.0)
                || isUnsupportedAt(position.xCoord + motion.xCoord * 3.5, position.zCoord + motion.zCoord * 3.5)
                || isUnsupportedAt(position.xCoord + motion.xCoord * 5.0, position.zCoord + motion.zCoord * 5.0)
                || groundMissTicks >= 3;

        updateTargetRotations(position, motion, previousYaw, previousPitch, urgent, shortDiagonal);

        int lookBucket = updateLookBucket(position, cameraYaw);

        boolean cameraAligned = alignTakeoffRotations(tellyRotating, cameraYaw);

        snapGroundYaw(tellyRotating, position, motion, cameraYaw);

        aimYawWithJitter(targetYaw, nextYawJitter());
        debugSnappedYaw = targetYaw;
        aimPitch(RotationUtils.clampPitch(targetPitch));

        int groundCandidateIndex = flatGround ? aimGroundPlacement(mc.thePlayer, position, urgent, previousPitch) : -1;

        boolean placementAllowed = isPlacementAllowed(placement);

        Vec3 verifiedHit = placement != null && placementAllowed
                ? verifyPlacementAim(placement, tellyRotating, shortDiagonal, lookBucket, cameraAligned) : null;

        debugVerifiedYaw = targetYaw;

        debugLongTellyStatus = 'N';
        if (longTellyEngaged && verifiedHit == null && groundCandidateIndex < 0 && queuedBlockCount > 0
                && !(mc.thePlayer.onGround && longTellySprintJump) && findLongTellyPlacement()) {
            aimLongTellyPlacement(previousYaw, previousPitch, lookBucket, cameraAligned);
        }

        if (verifiedHit == null && groundCandidateIndex < 0 && !pendingPlacementReady && !placedThisTick) {
            easeActivationRotation(mc.thePlayer, previousYaw, previousPitch, lookBucket, cameraAligned);
        }

        updateRotationDebug(motion, cameraYaw);

        float serverYaw = (rotationSentLastTick ? lastSentYaw : mc.thePlayer.rotationYaw);
        targetYaw = serverYaw + MathHelper.wrapAngleTo180_float(targetYaw - serverYaw);

        targetYaw = quantizeMouseRotation(targetYaw, lastSentYaw);
        targetPitch = RotationUtils.clampPitch(quantizeMouseRotation(targetPitch, lastSentPitch));
        if (shortDiagonal && placement != null && placementAllowed && placementDelayTicks <= 0) {
            verifiedHit = raycastFace(placement, targetYaw, targetPitch);
            if (verifiedHit == null) {
                verifiedHit = aimShortDiagonalFace(placement);
            }
        }
        sendRotations();

        placeSelectedBlock(groundCandidateIndex, verifiedHit, placement);

        if (neededBlock != null && !placedThisTick && mc.thePlayer.onGround && !tellyJumping) {
            groundMissTicks++;
        } else {
            groundMissTicks = 0;
        }

        updateKeepYPlacement(mc.thePlayer, position, motion);

        autoClick(mc.thePlayer);
    }

    /**
     * Raven fired PrePlayerInputEvent inside MovementInputFromOptions.updatePlayerMoveState()
     * and PostPlayerInputEvent at its RETURN. Ryause's MixinMovementInputFromOptions calls
     * Hooks.postPlayerInput() at RETURN, so both run here against the live movement input:
     * read it, apply the same mutations, write it back, then capture the prediction yaw.
     */
    @Override
    public void onPostPlayerInputAlways() {
        if (!isEnabled() || !ScaffoldUtils.nullCheck() || mc.thePlayer.movementInput == null) {
            predictionInputPlayer = null;
            return;
        }
        InputState e = new InputState(mc.thePlayer.movementInput.moveForward, mc.thePlayer.movementInput.moveStrafe,
                mc.thePlayer.movementInput.jump, mc.thePlayer.movementInput.sneak);
        applySprintPolicy(shouldStopSprint());
        boolean airTap = isLongTellyEnabled() && tellyJumping && !mc.thePlayer.onGround;
        if (airTap && e.getStrafe() == 0.0F && strafeTapCooldown <= 0 && movementFixActive) {
            double cameraYawRadians = Math.toRadians(getPlayerYaw());
            double lateralMotion = mc.thePlayer.motionX * -Math.cos(cameraYawRadians) + mc.thePlayer.motionZ * -Math.sin(cameraYawRadians);
            if (Math.abs(lateralMotion) > 0.02) {
                e.setStrafe((lateralMotion > 0.0) ? 1.0F : -1.0F);
                strafeTapCooldown = 2 + (randomFloat(0.0F, 1.0F) < 0.4F ? 1 : 0);
            }
        }
        if (mc.thePlayer.onGround && isKeepYActive() && keepYStage > 0 && isMoving()) {
            e.setJump(true);
        }
        if (!mc.thePlayer.onGround) {
            jumpHoldTicks = 0;
        }
        else if (e.isJump() && isLongTellyEnabled() && longTellySprintJump && jumpHoldTicks < SPRINT_JUMP_HOLD_TICKS
                && Math.abs(MathHelper.wrapAngleTo180_float(lastSentYaw - getPlayerYaw())) > SPRINT_JUMP_ALIGNMENT) {
            e.setJump(false);
            jumpHoldTicks++;
        }
        updateEagle(e);
        mc.thePlayer.movementInput.moveForward = e.forward;
        mc.thePlayer.movementInput.moveStrafe = e.strafe;
        mc.thePlayer.movementInput.jump = e.jump;
        mc.thePlayer.movementInput.sneak = e.sneak;
        // Raven PostPlayerInputEvent: capture the yaw movement/prediction should assume.
        predictionInputYaw = movementFixActive ? lastSentYaw : mc.thePlayer.rotationYaw;
        predictionInputPlayer = mc.thePlayer;
    }

    @Override
    public boolean onSendPacket(Packet<?> packet) {
        return packet == null || allowPacket(packet);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMouse(MouseEvent event) {
        if (event.button > -1 && !allowMouse(event.button)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) {
            return;
        }
        if (!ScaffoldUtils.nullCheck()) {
            return;
        }
        if (mc.currentScreen != null) {
            fadeTimer = null;
            fadeInTimer = null;
            previousAlpha = 0.0f;
            return;
        }
        if (isEnabled() && showBlocks.isToggled()) {
            if (fadeTimer != null) {
                fadeTimer = null;
                (fadeInTimer = new ScaffoldTimer(150)).start();
            } else if (fadeInTimer == null && previousAlpha < 255.0f) {
                (fadeInTimer = new ScaffoldTimer(150)).start();
            }

            float alpha;
            if (fadeInTimer != null) {
                alpha = fadeInTimer.getValueFloat(10, 255, 1);
                if (alpha >= 255.0f) {
                    alpha = 255.0f;
                    fadeInTimer = null;
                }
            } else {
                alpha = 255.0f;
            }
            previousAlpha = alpha;

            renderBlockCount((int) alpha);
        } else {
            if (previousAlpha <= 10.0f) {
                fadeTimer = null;
                fadeInTimer = null;
                previousAlpha = 0.0f;
                return;
            }

            if (fadeTimer == null) {
                (fadeTimer = new ScaffoldTimer(150)).start();
                fadeInTimer = null;
            }

            float alpha = 255.0f - fadeTimer.getValueInt(0, 255, 1);
            if (alpha < 0.0f) {
                alpha = 0.0f;
            }
            previousAlpha = alpha;

            if (alpha > 10.0f) {
                renderBlockCount((int) alpha);
            }
        }
    }

    @Override
    public void guiUpdate() {
        int fakeIndex = (int) Math.max(0, Math.min(FakeRotation.values().length - 1, Math.round(fakeRotationSetting.getInput())));
        fakeRotation = FakeRotation.values()[fakeIndex];
        tellyOnJump.visibility = () -> tellyMode.getInput() != 0;
        editPosition.visibility = () -> showBlocks.isToggled();
        boolean keepYEnabled = keepMode.getInput() != 0;
        keepYOnRightClick.visibility = () -> keepYEnabled;
        disableOnJumpPotion.visibility = () -> keepYEnabled;
        iceThreshold.visibility = () -> keepYEnabled;
        edgeDistance.visibility = () -> sneakEnabled.isToggled();
        sneakDelay.visibility = () -> sneakEnabled.isToggled();
    }

    @Override
    public void guiButtonToggled(ButtonSetting b) {
        if (b == editPosition) {
            mc.displayGuiScreen(new EditScreen());
        }
        super.guiButtonToggled(b);
    }

    private static String selectedOption(SliderSetting setting) {
        int index = (int) Math.round(setting.getInput());
        index = Math.max(0, Math.min(setting.options.length - 1, index));
        return setting.options[index];
    }

    private MovingObjectPosition rayCastBlock(float yaw, float pitch) {
        MovingObjectPosition hit = PlayerUtils.rayTraceBlocks(4.5, yaw, pitch);
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return null;
        }
        return hit;
    }

    private void drawColoredString(String message, char separator, float x, float y, long a, long b, boolean shadow,
            net.minecraft.client.gui.FontRenderer font) {
        font.drawString(message, x, y, -1, shadow);
    }

    @Override
    public String getInfo() {
        if (isKeepYActive()) {
            return getActiveKeepYMode();
        }
        String mode = getTellyMode();
        return mode.equals("Disabled") ? "" : mode;
    }

    public boolean isAlwaysSprinting() {
        return isEnabled() && alwaysSprint.isToggled();
    }

    public int getSpoofedSlot() {
        return isEnabled() && autoSwap.isToggled() && spoofItem.isToggled() && hasSwapped
                ? originalSlot : -1;
    }

    public float getPosX() {
        syncPosition();
        return posX;
    }

    public float getPosY() {
        syncPosition();
        return posY;
    }

    public float getRelativePosX() {
        syncPosition();
        return relativePosX;
    }

    public float getRelativePosY() {
        syncPosition();
        return relativePosY;
    }

    public void setRelativePosition(float normalizedX, float normalizedY) {
        relativePosX = normalizedX;
        relativePosY = normalizedY;
        syncPosition();
    }

    public void setAbsolutePosition(float absoluteX, float absoluteY) {
        setAbsolutePosition(absoluteX, absoluteY, new ScaledResolution(mc));
    }

    public void setAbsolutePosition(float absoluteX, float absoluteY, ScaledResolution resolution) {
        posX = absoluteX;
        posY = absoluteY;
        int w = Math.max(1, resolution.getScaledWidth());
        int h = Math.max(1, resolution.getScaledHeight());
        relativePosX = absoluteX / w;
        relativePosY = absoluteY / h;
    }

    public void resetPosition() {
        relativePosX = Float.NaN;
        relativePosY = Float.NaN;
        posX = Float.NaN;
        posY = Float.NaN;
        syncPosition();
    }

    public int getTotalBlocks() {
        int totalBlocks = 0;
        if (mc.thePlayer == null || mc.thePlayer.inventory == null) {
            return 0;
        }
        for (final ItemStack stack : mc.thePlayer.inventory.mainInventory) {
            if (isValidBlock(stack)) {
                totalBlocks += stack.stackSize;
            }
        }
        return totalBlocks;
    }

    private void updateSpoofedItem() {
        if (mc.thePlayer != null && getSpoofedSlot() != -1 && originalSlot != mc.thePlayer.inventory.currentItem) {
            ((IMixinItemRenderer) mc.getItemRenderer()).setCancelUpdate(true);
            ((IMixinItemRenderer) mc.getItemRenderer()).setCancelReset(true);
        }
    }

    private boolean isValidBlock(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0 || !(stack.getItem() instanceof ItemBlock)) {
            return false;
        }
        ItemBlock item = (ItemBlock) stack.getItem();
        return ScaffoldUtils.canBePlaced(item) && !ScaffoldBlockUtils.notFull(item.getBlock());
    }

    private void swapSlot(int slot) {
        if (slot == mc.thePlayer.inventory.currentItem || !isValidBlock(mc.thePlayer.inventory.getStackInSlot(slot))) {
            return;
        }
        if (!hasSwapped) {
            originalSlot = mc.thePlayer.inventory.currentItem;
        }
        hasSwapped = true;
        ScaffoldUtils.switchSlot(slot, false);
        updateSpoofedItem();
    }

    private boolean selectPlacementStack(EntityPlayerSP player) {
        heldBlockCount = getBlockCount(player.getHeldItem());
        if (autoSwap.isToggled() && heldBlockCount <= 0) {
            int slot = player.inventory.currentItem - 1;
            for (int i = slot; i > slot - 9; i--) {
                int hotbarSlot = ((i % 9) + 9) % 9;
                ItemStack candidateStack = player.inventory.getStackInSlot(hotbarSlot);
                if (isValidBlock(candidateStack)) {
                    swapSlot(hotbarSlot);
                    heldBlockCount = candidateStack.stackSize;
                    break;
                }
            }
        }
        if (autoSwap.isToggled() && isIceSelectionEnabled() && isKeepYActive()
                && (tellyJumping || isTellyTakeoff() || keepYStage > 0 || isMoving())) {
            int preferredSlot = findPreferredIceSlot(player);
            if (preferredSlot >= 0 && preferredSlot != player.inventory.currentItem) {
                swapSlot(preferredSlot);
                heldBlockCount = getBlockCount(player.getHeldItem());
            }
        }
        return heldBlockCount > 0;
    }

    private int findPreferredIceSlot(EntityPlayerSP player) {
        int iceSlot = -1;
        int normalSlot = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (!isValidBlock(stack)) {
                continue;
            }
            Block block = ((ItemBlock) stack.getItem()).getBlock();
            if (block == Blocks.packed_ice || block == Blocks.ice) {
                if (iceSlot < 0) {
                    iceSlot = i;
                }
            } else if (normalSlot < 0) {
                normalSlot = i;
            }
        }
        if (iceSlot < 0) {
            return -1;
        }
        boolean wantIce = player.motionY < iceThreshold.getInput() || player.onGround;
        return wantIce || normalSlot < 0 ? iceSlot : normalSlot;
    }

    private int getBlockCount(ItemStack stack) {
        return isValidBlock(stack) ? stack.stackSize : 0;
    }

    private void resetMovementState() {
        predictionInputPlayer = null;
        predictionInputYaw = Float.NaN;
        activationTicks = 0;
        groundPlacementSide = 1;
        movingCardinally = false;
        lookSide = 1;
        lookingStraightBack = false;
        jumpHoldTicks = 0;
        activationYawAccumulator = 0.0F;

        rotationEaseRate = 1.0F;
        rotationEaseStarted = false;
        groundMissTicks = 0;
        hasCameraYaw = false;
        rotationEaseSlowdown = 0.0F;
        tellyJumping = false;
        takeoffLatched = false;
        sprintStopRequested = false;
        sprintToggleCooldown = 0;
        lastYawBucket = 0;
        diagonalMovement = false;
        eagleSneaking = false;
        eagleReleaseTicks = -1;
        longTellySprintJump = true;
        longTellyWasAirborne = false;
        longTellyNeedsSideUpdate = true;
        longTellyWasEngaged = false;
        previousVerticalMotion = 0.0;
        ticksSinceGrounded = 99;
        hasLongTellyOrigin = false;
        resetLongTellyQueue();

        strafeTapCooldown = 0;
        pendingPlacementReady = false;
        verificationDelayTicks = 0;
    }

    private void resetLongTellyQueue() {
        queuedBlockCount = 0;
        pendingQueueIndex = -1;
        skippedQueueMask = 0;
        Arrays.fill(queueRetryTicks, 0);
        queueCursor = 0;
        queueStallTicks = 0;
    }

    private void autoClick(EntityPlayerSP player) {
        if (player == null || !isValidBlock(player.getHeldItem())) {
            return;
        }
        float configuredCps = (float) clickSpeed.getInput();
        if (configuredCps < 1.0F) {
            clickState = 'D';
            return;
        }
        if (mc.currentScreen != null) {
            clickState = 'S';
            return;
        }
        if (placementAttemptsThisTick > 0) {
            clickState = 'P';
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextClickAt) {
            clickState = 'w';
            return;
        }
        if (nextClickAt < now - 500L) {
            nextClickAt = now;
        }
        clickState = 'C';
        sendingAutoClick = true;
        try {
            mc.getNetHandler().addToSendQueue(new C08PacketPlayerBlockPlacement(
                    new BlockPos(-1, -1, -1), 255, player.getHeldItem(), 0.0F, 0.0F, 0.0F));
        } catch (Throwable t) {
            clickState = 'E';
        } finally {
            sendingAutoClick = false;
        }

        float cps = configuredCps * randomFloat(0.88F, 1.12F);
        if (cps < 1.0F) {
            cps = 1.0F;
        }
        float clickInterval = 1000.0F / cps;

        if (randomFloat(0.0F, 1.0F) < 0.10F) {
            clickInterval *= randomFloat(1.5F, 2.4F);
        }
        nextClickAt += (long) clickInterval;
        if (nextClickAt < now) {
            nextClickAt = now + (long) clickInterval;
        }
        clickCount++;
        if (now - clickWindowStart >= 1000L) {
            long elapsedMillis = now - clickWindowStart;
            measuredClickCps = (float) clickCount * 1000.0F / (float) Math.max(1L, elapsedMillis);
            clickCount = 0;
            clickWindowStart = now;
        }
    }

    private float updateCameraYaw(float rawCameraYaw) {
        if (!hasCameraYaw) {
            continuousCameraYaw = rawCameraYaw;
            hasCameraYaw = true;
        } else {
            continuousCameraYaw += MathHelper.wrapAngleTo180_float(rawCameraYaw - continuousCameraYaw);
        }
        return continuousCameraYaw;
    }

    private void beginTick() {
        rotationsValid = false;
        placedThisTick = false;
        placementAttemptsThisTick = 0;
        hasPrediction = false;
        updateYawJitter();
        rotationEaseRate = MathHelper.clamp_float(
                rotationEaseRate + randomFloat(-0.01F, 0.01F), 0.97F, 1.03F);
        if (activationTicks < 1000) {
            activationTicks++;
        }
        debugAimSelection = 0;
        debugAimScore = -1;
        pendingPlacementReady = false;
        skippedQueueMask = 0;
        for (int q = 0; q < queuedBlockCount; q++) {
            if (queueRetryTicks[q] > 0 && --queueRetryTicks[q] > 0) {
                skippedQueueMask |= 1 << q;
            }
        }
        rotationSentLastTick = rotationSentThisTick;
        rotationSentThisTick = false;
        if (placementDelayTicks > 0) {
            placementDelayTicks--;
        }
    }

    private void updateKeepYState(EntityPlayerSP player, Vec3 position) {
        if (!isKeepYActive()) {
            keepYStage = 0;
            useCurrentHeight = false;
            keepYStartHeight = MathHelper.floor_double(position.yCoord);
        }

        if (player.onGround) {
            if (keepYStage != 0) {
                keepYStage += (keepYStage > 0) ? -1 : 1;
            }
            if (keepYStage == 0
                    && isKeepYActive()
                    && (!disableOnJumpPotion.isToggled() || !hasJumpPotion())
                    && !isJumpPressed()) {
                keepYStage = 1;
            }
            keepYStartHeight = useCurrentHeight ? keepYStartHeight : MathHelper.floor_double(position.yCoord);
            useCurrentHeight = false;
            tellyJumping = false;
        }
    }

    private boolean updateLongTellyState(EntityPlayerSP player, Vec3 position) {
        if (tellyOnJump.isToggled() && !isJumpPressed() && !(isKeepYActive() && keepYStage > 0)) {
            tellyJumping = false;
            takeoffLatched = false;
        }
        if (isLongTellyEnabled() && !player.onGround && (longTellyWasEngaged || tellyJumping)) {
            tellyJumping = true;
        }
        boolean longTellyEngaged = isLongTellyEnabled() && (tellyJumping || isManualTellyTakeoff());
        if (longTellyEngaged && !player.onGround) {
            longTellyMissTicks++;
        } else {
            longTellyMissTicks = 0;
        }
        if (verificationDelayTicks > 0 && --verificationDelayTicks == 0) {
            if (isReplaceableAt(verificationBlock)) {
                revertedPlacementCount++;
                skippedQueueMask = 0;
                Arrays.fill(queueRetryTicks, 0);
                queueStallTicks = 0;
                if (revertedPlacementCount == 3 && isBasicDebugEnabled()) {
                    printDebug("&cplacements are being reverted &7- the server is"
                            + " rejecting them (ghost blocks), not the script");
                }
            }
        }
        if (player.onGround) {
            lastGroundX = MathHelper.floor_double(position.xCoord);
            lastGroundZ = MathHelper.floor_double(position.zCoord);
            ticksSinceGrounded = 0;
        } else if (ticksSinceGrounded < 99) {
            ticksSinceGrounded++;
        }
        if (longTellyEngaged && !longTellyWasEngaged) {
            longTellySprintJump = true;
            longTellyWasAirborne = false;
            longTellyNeedsSideUpdate = true;
            hasLongTellyOrigin = false;
            queuedBlockCount = 0;
            pendingQueueIndex = -1;
        }
        longTellyWasEngaged = longTellyEngaged;
        if (strafeTapCooldown > 0) {
            strafeTapCooldown--;
        }
        Vec3 motion = new Vec3(player.motionX, player.motionY, player.motionZ);
        if (longTellyEngaged) {
            if (player.onGround && longTellyWasAirborne) {
                longTellyWasAirborne = false;
                longTellySprintJump = !longTellySprintJump;
                longTellyNeedsSideUpdate = longTellySprintJump;
                buildLongTellyQueue(motion);
                if (!longTellySprintJump) {
                    placementDelayTicks = 0;
                }
            }
            if (!player.onGround) {
                longTellyWasAirborne = true;
            }
            if (motion.yCoord > 0.3 && previousVerticalMotion <= 0.05) {
                buildLongTellyQueue(motion);
                if (isBasicDebugEnabled()) {
                    printDebug("&7lt jump: &f" + (longTellySprintJump ? "SPRINT" : "NORMAL")
                            + " &7q=&f" + queuedBlockCount + " &7side=&f"
                            + (longTellySide > 0 ? "R" : "L"));
                }
            }
        } else {
            queuedBlockCount = 0;
            pendingQueueIndex = -1;
        }
        previousVerticalMotion = motion.yCoord;
        return longTellyEngaged;
    }

    private void aimAtPlacement(Placement placement, float referenceServerYaw, EntityPlayerSP player, Vec3 position) {
        if (placement == null) {
            return;
        }
        BlockPos blockPosition = placement.support;
        EnumFacing face = placement.face;
        double[] xOffsets = getFaceOffsets(face.getFrontOffsetX());
        double[] yOffsets = getFaceOffsets(face.getFrontOffsetY());
        double[] zOffsets = getFaceOffsets(face.getFrontOffsetZ());
        float[] bestRotation = null;
        float bestRotationDifference = 0.0F;
        float baseYaw = unwrapYaw(yaw, referenceServerYaw);
        float referenceYaw = rotationSentLastTick ? lastSentYaw : baseYaw;
        float referencePitch = rotationSentLastTick ? lastSentPitch : pitch;
        for (double dx : xOffsets) {
            for (double dy : yOffsets) {
                for (double dz : zOffsets) {
                    double relX = (double) blockPosition.getX() + dx - position.xCoord;
                    double relY = (double) blockPosition.getY() + dy - position.yCoord - (double) player.getEyeHeight();
                    double relZ = (double) blockPosition.getZ() + dz - position.zCoord;
                    float[] rotation = getRotationsToOffset(relX, relY, relZ, baseYaw, pitch);
                    float rotationDifference = Math.abs(MathHelper.wrapAngleTo180_float(rotation[0] - referenceYaw)) + Math.abs(rotation[1] - referencePitch);
                    if (bestRotation != null && rotationDifference >= bestRotationDifference) {
                        continue;
                    }
                    Vec3 hit = raycastFace(placement, rotation[0], rotation[1]);
                    if (hit != null) {
                        bestRotation = rotation;
                        bestRotationDifference = rotationDifference;
                    }
                }
            }
        }
        if (bestRotation != null) {
            yaw = bestRotation[0];
            pitch = bestRotation[1];
            canRotate = true;
        }
    }

    private double[] getFaceOffsets(int direction) {
        return direction < 0 ? FACE_MIN_OFFSET : direction > 0 ? FACE_MAX_OFFSET : FACE_SAMPLE_OFFSETS;
    }

    private void aimYaw(float value) {
        targetYaw = value;
        pendingYawJitter = 0.0F;
    }

    private void aimYawWithJitter(float base, float yawJitter) {
        targetYaw = base + yawJitter;
        pendingYawJitter = yawJitter;
    }

    private void aimPitch(float value) {
        targetPitch = value;
    }

    private void updateTargetRotations(Vec3 position, Vec3 motion, float previousYaw, float previousPitch, boolean urgent, boolean shortDiagonal) {
        if (!urgent) {
            float[] eased = easeRotations(previousYaw, previousPitch, yaw, pitch);
            aimYaw(eased[0]);
            aimPitch(eased[1]);
        } else {
            aimYaw(yaw);
            aimPitch(pitch);

            rotationEaseStarted = false;
            rotationEaseSlowdown = 0.0F;
        }
        if (tellyJumping && (motion.yCoord > 0.0 || position.yCoord > (double) (keepYStartHeight + 1))) {
            float yawDiff = MathHelper.wrapAngleTo180_float(yaw - previousYaw);
            float rotationLimit = (placementDelayTicks >= 2)
                    ? randomFloat(TAKEOFF_YAW_MIN, TAKEOFF_YAW_MAX)
                    : randomFloat(AIRBORNE_YAW_MIN, AIRBORNE_YAW_MAX);
            if (Math.abs(yawDiff) > rotationLimit) {
                aimYaw(previousYaw + clampRotationDelta(yawDiff, rotationLimit));
                if (!shortDiagonal && !(isLongTellyEnabled() && queuedBlockCount > 0)) {
                    placementDelayTicks = Math.max(placementDelayTicks, 1);
                }
            }
        }
    }

    private int updateLookBucket(Vec3 position, float cameraYaw) {
        int backBucket = Math.round(MathHelper.wrapAngleTo180_float(cameraYaw + 180.0F - cameraYaw) / 45.0F);
        int currentBucket = Math.round(MathHelper.wrapAngleTo180_float(lastSentYaw - cameraYaw) / 45.0F);
        while (backBucket - currentBucket > 4) {
            backBucket -= 8;
        }
        while (backBucket - currentBucket < -4) {
            backBucket += 8;
        }
        double blockCenterX = Math.floor(position.xCoord) + 0.5;
        double blockCenterZ = Math.floor(position.zCoord) + 0.5;
        double lateralOffset = (position.xCoord - blockCenterX) * (double) (-longTellyForwardZ)
                + (position.zCoord - blockCenterZ) * (double) longTellyForwardX;
        if (lateralOffset > 0.12) {
            lookSide = 1;
        } else if (lateralOffset < -0.12) {
            lookSide = -1;
        }
        if (currentBucket == backBucket) {
            lookingStraightBack = true;
        }

        return lookingStraightBack ? backBucket : backBucket + LOOK_DIAGONAL_BUCKETS * lookSide;
    }

    private boolean alignTakeoffRotations(boolean tellyRotating, float cameraYaw) {
        boolean cameraAligned = false;
        if (tellyRotating && isTellyTakeoff() && (!isLongTellyEnabled() || longTellySprintJump)) {
            cameraAligned = true;
            lookingStraightBack = false;
            aimYawWithJitter(cameraYaw, jitter(0.12F));
            if (takeoffPitch < 30.0F || takeoffPitch > 89.5F) {
                takeoffPitch = RotationUtils.clampPitch(lastSentPitch);
            }
            takeoffPitch += randomFloat(-0.5F, 0.5F);
            takeoffPitch = MathHelper.clamp_float(takeoffPitch, 30.0F, 89.0F);
            takeoffPitch += (RotationUtils.clampPitch(lastSentPitch) - takeoffPitch) * 0.25F;
            aimPitch(takeoffPitch);

            if (isManualTellyTakeoff()) {
                placementDelayTicks = 2;
                takeoffLatched = true;
            } else if (!takeoffLatched) {
                placementDelayTicks = Math.max(placementDelayTicks, 2);
                takeoffLatched = true;
            }
            tellyJumping = true;
        }
        if (!cameraAligned) {
            takeoffLatched = false;
        }
        return cameraAligned;
    }

    private void snapGroundYaw(boolean tellyRotating, Vec3 position, Vec3 motion, float cameraYaw) {
        if (!tellyRotating) {
            float snapBase = targetYaw;
            double horizontalSpeed = Math.sqrt(motion.xCoord * motion.xCoord + motion.zCoord * motion.zCoord);
            if (horizontalSpeed >= 0.02) {
                float travelYaw = (float) Math.toDegrees(
                        Math.atan2(-motion.xCoord, motion.zCoord));
                float cardinalOffset = Math.abs(MathHelper.wrapAngleTo180_float(travelYaw
                        - (float) Math.round(travelYaw / 90.0F) * 90.0F));
                if (movingCardinally) {
                    if (cardinalOffset > 27.0F) {
                        movingCardinally = false;
                    }
                } else if (cardinalOffset < 18.0F) {
                    movingCardinally = true;
                }
            } else {
                movingCardinally = false;
            }
            if (horizontalSpeed >= 0.02 && movingCardinally) {
                double blockCenterX = Math.floor(position.xCoord) + 0.5;
                double blockCenterZ = Math.floor(position.zCoord) + 0.5;
                double lateralOffset = ((position.xCoord - blockCenterX) * -motion.zCoord
                        + (position.zCoord - blockCenterZ) * motion.xCoord) / horizontalSpeed;
                if (lateralOffset > 0.12) {
                    groundPlacementSide = 1;
                } else if (lateralOffset < -0.12) {
                    groundPlacementSide = -1;
                }
                snapBase = (float) Math.toDegrees(
                        Math.atan2(motion.xCoord, -motion.zCoord))
                        + (float) (GROUND_DIAGONAL_BUCKETS * groundPlacementSide) * 45.0F;
            } else if (horizontalSpeed < 0.02) {
                snapBase = cameraYaw + (float) lastYawBucket * 45.0F;
            }
            float holdAngle = GROUND_YAW_HOLD_ANGLE;
            if (!movingCardinally) {
                holdAngle = 29.5F;
            } else if (horizontalSpeed >= 0.02 && groundMissTicks >= 2) {
                holdAngle = 22.5F;
            }
            float snapDelta = MathHelper.wrapAngleTo180_float(snapBase - cameraYaw);
            int bucket = Math.round(snapDelta / 45.0F);
            if (bucket != lastYawBucket
                    && Math.abs(MathHelper.wrapAngleTo180_float(snapDelta - (float) lastYawBucket * 45.0F))
                    <= holdAngle) {
                bucket = lastYawBucket;
            }
            lastYawBucket = bucket;
            aimYaw(cameraYaw + (float) bucket * 45.0F);
        } else {
            lastYawBucket = Math.round(MathHelper.wrapAngleTo180_float(targetYaw - cameraYaw) / 45.0F);
        }
    }

    private int aimGroundPlacement(EntityPlayerSP player, Vec3 position, boolean urgent, float previousPitch) {
        float cameraYaw = yawGridBase;
        int groundY = MathHelper.floor_double(position.yCoord) - 1;
        findNeededBlock(groundY);
        int candidateCount = buildCandidates(groundY);
        debugCandidateCount = candidateCount;
        if (neededBlock != null) {
            if (eagleSneaking) {
                urgent = true;
            }
            for (int corner = 0; corner < 4 && !urgent; corner++) {
                double cornerX = position.xCoord + (((corner & 1) == 0) ? -0.3 : 0.3);
                double cornerZ = position.zCoord + (((corner & 2) == 0) ? -0.3 : 0.3);
                if (MathHelper.floor_double(cornerX) == neededBlock.getX() && MathHelper.floor_double(cornerZ) == neededBlock.getZ()) {
                    urgent = true;
                }
            }
        }
        if (candidateCount == 0) {
            return -1;
        }
        float bestPitch = Float.NaN;
        float bestScanPitch = 0.0F;
        int bestScore = -1;
        debugAimSelection = 0;
        debugAimScore = -1;
        boolean holdingPitch = false;

        if (rotationSentLastTick) {
            int previousCandidateIndex = matchCandidate(candidateCount, lastBaseYaw, lastBasePitch);
            if (previousCandidateIndex >= 0 && getCandidateScore(previousCandidateIndex) >= 2
                    && matchCandidate(candidateCount, lastBaseYaw + 0.5F,
                    lastBasePitch) >= 0
                    && matchCandidate(candidateCount, lastBaseYaw - 0.5F,
                    lastBasePitch) >= 0
                    && matchCandidate(candidateCount, lastBaseYaw,
                    RotationUtils.clampPitch(lastBasePitch - 0.35F)) >= 0
                    && matchCandidate(candidateCount, lastBaseYaw,
                    RotationUtils.clampPitch(lastBasePitch + 0.35F)) >= 0) {
                aimYawWithJitter(lastBaseYaw, nextYawJitter());
                holdingPitch = true;
                bestPitch = lastBasePitch;
                bestScore = 2;
                bestScanPitch = 0.0F;
                debugAimSelection = 6;
                debugAimScore = 2;
            }
        }
        int heldCandidateIndex = holdingPitch ? -1
                : matchCandidate(candidateCount, targetYaw, previousPitch);
        if (heldCandidateIndex >= 0 && getCandidateScore(heldCandidateIndex) >= 2
                && matchCandidate(candidateCount, targetYaw,
                RotationUtils.clampPitch(previousPitch - 0.35F)) >= 0
                && matchCandidate(candidateCount, targetYaw,
                RotationUtils.clampPitch(previousPitch + 0.35F)) >= 0) {
            holdingPitch = true;
            bestPitch = previousPitch;
            bestScore = 2;
            bestScanPitch = 0.0F;
            debugAimSelection = 5;
            debugAimScore = 2;
        }
        if (neededBlock != null && !holdingPitch) {
            int[] yawBuckets = getGroundYawBuckets(player, position, cameraYaw);
            analytic:
            for (int pass = 2; pass >= 1; pass--) {
                for (int bucketIndex = 0; bucketIndex < yawBuckets.length; bucketIndex++) {
                    float yawJitter = (bucketIndex == 0) ? pendingYawJitter : nextYawJitter();
                    float candidateYaw = (bucketIndex == 0) ? targetYaw
                            : cameraYaw + (float) yawBuckets[bucketIndex] * 45.0F
                            + yawJitter;
                    for (int i = 0; i < candidateCount; i++) {
                        if (getCandidateScore(i) != pass) {
                            continue;
                        }
                        float candidatePitch = findFacePitch(candidates[i], candidateYaw);
                        if (!Float.isNaN(candidatePitch)) {
                            bestPitch = candidatePitch;
                            bestScore = pass;
                            if (bucketIndex > 0) {
                                aimYawWithJitter(candidateYaw - yawJitter, yawJitter);
                                lastYawBucket = yawBuckets[bucketIndex];
                            }
                            debugAimSelection = 1;
                            debugAimScore = pass;
                            break analytic;
                        }
                    }
                }
            }
        }
        int maxScore = neededBlock != null ? 2 : 0;
        float scanPitch = 60.0F;
        while (Float.isNaN(bestPitch) || bestScore < maxScore) {
            float candidatePitch = Math.min(scanPitch, 90.0F);
            int matchedIndex = matchCandidate(candidateCount, targetYaw, quantizeRotation(candidatePitch));
            if (matchedIndex >= 0) {
                int score = getCandidateScore(matchedIndex);
                if (score > bestScore || (score == bestScore && candidatePitch < bestScanPitch)) {
                    bestPitch = candidatePitch;
                    bestScanPitch = candidatePitch;
                    bestScore = score;
                    debugAimSelection = 2;
                    debugAimScore = score;
                }
            }
            if (scanPitch >= 90.0F) {
                break;
            }

            float pitchStep = (scanPitch >= 84.0F) ? (0.3F + randomFloat(0.0F, 0.08F))
                    : (1.0F + randomFloat(-0.38F, 0.38F));
            scanPitch += pitchStep;
        }
        if (holdingPitch) {
            pitch = previousPitch;
            aimPitch(RotationUtils.clampPitch(previousPitch));
        } else if (!Float.isNaN(bestPitch)) {
            pitch = quantizeRotation(bestPitch);
            if (!urgent) {
                aimPitch(easeRotations(targetYaw, previousPitch, targetYaw,
                        pitch)[1]);
            } else {
                aimPitch(pitch);
            }
            aimPitch(RotationUtils.clampPitch(targetPitch));
        }
        int groundCandidateIndex = matchCandidate(candidateCount, targetYaw, targetPitch);
        if (groundCandidateIndex < 0 && !Float.isNaN(bestPitch)) {
            aimPitch(RotationUtils.clampPitch(bestPitch));
            groundCandidateIndex = matchCandidate(candidateCount, targetYaw, targetPitch);
        }
        return groundCandidateIndex;
    }

    private int[] getGroundYawBuckets(EntityPlayerSP player, Vec3 position, float cameraYaw) {
        int[] allBuckets = new int[]{lastYawBucket, lastYawBucket - 1,
                lastYawBucket + 1, lastYawBucket - 2, lastYawBucket + 2,
                lastYawBucket - 3, lastYawBucket + 3, lastYawBucket + 4};
        Vec3 motion = new Vec3(player.motionX, player.motionY, player.motionZ);
        double horizontalSpeed = ScaffoldUtils.getHorizontalSpeed(player);
        int preferredBucket = lastYawBucket;
        if (horizontalSpeed >= 0.02) {
            double blockCenterX = Math.floor(position.xCoord) + 0.5;
            double blockCenterZ = Math.floor(position.zCoord) + 0.5;
            double lateralOffset = ((position.xCoord - blockCenterX) * -motion.zCoord
                    + (position.zCoord - blockCenterZ) * motion.xCoord) / horizontalSpeed;
            if (lateralOffset > 0.12) {
                groundPlacementSide = 1;
            } else if (lateralOffset < -0.12) {
                groundPlacementSide = -1;
            }
            float backwardYaw = (float) Math.toDegrees(
                    Math.atan2(motion.xCoord, -motion.zCoord));
            float preferredYaw = backwardYaw
                    + (float) (GROUND_DIAGONAL_BUCKETS * groundPlacementSide) * 45.0F;
            preferredBucket = Math.round(MathHelper.wrapAngleTo180_float(preferredYaw - cameraYaw) / 45.0F);
        }
        int searchRadius = GROUND_BUCKET_SEARCH_RADIUS;
        if (!movingCardinally || groundMissTicks >= 4) {
            searchRadius = 9;
        } else if (groundMissTicks >= 2) {
            searchRadius = 2;
        }
        int bucketCount = 1;
        for (int index = 1; index < allBuckets.length; index++) {
            if (Math.abs(allBuckets[index] - lastYawBucket) <= searchRadius) {
                allBuckets[bucketCount++] = allBuckets[index];
            }
        }
        int[] yawBuckets = Arrays.copyOf(allBuckets, bucketCount);
        for (int first = 0; first < yawBuckets.length; first++) {
            for (int second = first + 1; second < yawBuckets.length; second++) {
                if (Math.abs(yawBuckets[second] - preferredBucket)
                        < Math.abs(yawBuckets[first] - preferredBucket)) {
                    int previousBucket = yawBuckets[first];
                    yawBuckets[first] = yawBuckets[second];
                    yawBuckets[second] = previousBucket;
                }
            }
        }
        return yawBuckets;
    }

    private boolean isPlacementAllowed(Placement placement) {
        BlockPos target = placement == null ? null : placement.getTarget();
        int placementRow = target == null ? 0 : target.getY();
        if (queuedBlockCount > 0 && placementRow > longTellyRowY + (longTellySprintJump ? 0 : 1)) {
            return false;
        }
        if (target != null && isAbovePredictedPath(target.getX(), target.getY(), target.getZ())) {
            debugPlacementStatus = 'h';
            return false;
        }
        return true;
    }

    private Vec3 verifyPlacementAim(Placement placement, boolean tellyRotating, boolean shortDiagonal, int lookBucket, boolean cameraAligned) {
        float cameraYaw = yawGridBase;
        debugPlacementStatus = 'y';

        if (rotationSentLastTick && !tellyRotating
                && hasStableFaceAim(placement)) {
            aimYawWithJitter(lastBaseYaw, nextYawJitter());
            aimPitch(lastBasePitch);
        }
        Vec3 verifiedHit = raycastFace(placement, targetYaw, targetPitch);
        if (verifiedHit == null && tellyRotating) {
            float fallbackPitch = RotationUtils.clampPitch(Math.max(30.0F, pitch));
            Vec3 fallbackHit = raycastFace(placement, targetYaw, fallbackPitch);
            if (fallbackHit != null) {
                aimPitch(fallbackPitch);
                verifiedHit = fallbackHit;
            }
        }
        if (verifiedHit == null && (!tellyRotating || (shortDiagonal && placementDelayTicks <= 0))) {
            int baseBucket = Math.round(MathHelper.wrapAngleTo180_float(yaw - cameraYaw) / 45.0F);
            int[] yawBuckets = new int[]{baseBucket, baseBucket - 1, baseBucket + 1, baseBucket - 2, baseBucket + 2,
                    baseBucket - 3, baseBucket + 3, baseBucket + 4};
            if (isLookLocked() && isLongTellyEnabled() && queuedBlockCount > 0 && !cameraAligned
                    && baseBucket != lookBucket) {
                yawBuckets = new int[]{lookBucket, baseBucket, baseBucket - 1, baseBucket + 1, baseBucket - 2, baseBucket + 2,
                        baseBucket - 3, baseBucket + 3, baseBucket + 4};
            }
            for (int i = 0; i < yawBuckets.length && verifiedHit == null; i++) {
                float yawJitter = jitter(0.2F);
                float candidateYaw = cameraYaw + (float) yawBuckets[i] * 45.0F + yawJitter;
                float candidatePitch = findFacePitch(placement, candidateYaw);
                if (Float.isNaN(candidatePitch)) {
                    continue;
                }
                Vec3 candidateHit = raycastFace(placement, candidateYaw, candidatePitch);
                if (candidateHit != null) {
                    aimYawWithJitter(candidateYaw - yawJitter, yawJitter);
                    aimPitch(candidatePitch);
                    verifiedHit = candidateHit;
                    lastYawBucket = yawBuckets[i];

                    debugAimSelection = 3;
                    debugAimScore = 2;
                }
            }
        }
        return verifiedHit;
    }

    private void aimLongTellyPlacement(float previousYaw, float previousPitch, int lookBucket, boolean cameraAligned) {
        float cameraYaw = yawGridBase;
        float rotationLimit = longTellySprintJump
                ? randomFloat(AIRBORNE_YAW_MIN, AIRBORNE_YAW_MAX)
                : randomFloat(TAKEOFF_YAW_MIN, TAKEOFF_YAW_MAX);
        float yawDelta = MathHelper.wrapAngleTo180_float(longTellyAimYaw - previousYaw);
        float pitchDelta = longTellyAimPitch - previousPitch;
        float easeFraction = 1.0F
                - (float) Math.pow(0.05, 1.0 / (double) LONG_TELLY_SMOOTH_TICKS);
        easeFraction = Math.min(1.0F, easeFraction * rotationEaseScale(Math.max(Math.abs(yawDelta), Math.abs(pitchDelta))));
        aimYawWithJitter(previousYaw + clampRotationDelta(yawDelta * easeFraction, rotationLimit), jitter(0.1F));
        aimPitch(RotationUtils.clampPitch(previousPitch + clampRotationDelta(pitchDelta * easeFraction, rotationLimit)));
        lastYawBucket = Math.round(MathHelper.wrapAngleTo180_float(targetYaw - cameraYaw) / 45.0F);
        debugAimSelection = 4;
        debugAimScore = 2;
        Vec3 verifiedHit = null;

        if (rotationSentLastTick && !cameraAligned
                && hasStableFaceAim(pendingPlacement)) {
            aimYawWithJitter(lastBaseYaw, jitter(0.1F));
            aimPitch(RotationUtils.clampPitch(lastBasePitch));
            lastYawBucket = Math.round(MathHelper.wrapAngleTo180_float(targetYaw - cameraYaw) / 45.0F);
            verifiedHit = raycastFace(pendingPlacement, targetYaw, targetPitch);
        }
        float nearestBucket = (float) Math.round(MathHelper.wrapAngleTo180_float(targetYaw - cameraYaw) / 45.0F);
        float[] yawBuckets = (isLookLocked() && isLongTellyEnabled() && queuedBlockCount > 0 && !cameraAligned
                && nearestBucket != (float) lookBucket)
                ? new float[]{(float) lookBucket, nearestBucket}
                : new float[]{nearestBucket};
        for (int bucketIndex = 0; bucketIndex < yawBuckets.length && verifiedHit == null; bucketIndex++) {
            float bucket = yawBuckets[bucketIndex];
            float bucketTolerance = (bucket == (float) lookBucket) ? Math.max(rotationLimit, 46.0F) : rotationLimit;
            float yawJitter = jitter(0.1F);
            float candidateYaw = cameraYaw + bucket * 45.0F + yawJitter;
            if (Math.abs(MathHelper.wrapAngleTo180_float(candidateYaw - targetYaw)) <= bucketTolerance) {
                float facePitch = findNearestFacePitch(pendingPlacement, candidateYaw, previousPitch);
                if (!Float.isNaN(facePitch)) {
                    float candidatePitch = RotationUtils.clampPitch(facePitch);
                    Vec3 candidateHit = raycastFace(pendingPlacement, candidateYaw, targetPitch);
                    float selectedPitch = targetPitch;
                    if (candidateHit == null) {
                        selectedPitch = candidatePitch;
                        candidateHit = raycastFace(pendingPlacement, candidateYaw, candidatePitch);
                    }
                    if (candidateHit != null) {
                        aimYawWithJitter(candidateYaw - yawJitter, yawJitter);
                        aimPitch(selectedPitch);
                        lastYawBucket = Math.round(bucket);
                        verifiedHit = candidateHit;
                    }
                }
            }
        }
        if (verifiedHit == null) {
            verifiedHit = raycastFace(pendingPlacement, targetYaw, targetPitch);
        }
        if (verifiedHit == null && Math.abs(yawDelta) <= rotationLimit && Math.abs(pitchDelta) <= rotationLimit) {
            float adjustedPitch = findNearestFacePitch(pendingPlacement, targetYaw, targetPitch);
            if (!Float.isNaN(adjustedPitch)) {
                aimPitch(RotationUtils.clampPitch(adjustedPitch));
                verifiedHit = raycastFace(pendingPlacement, targetYaw, targetPitch);
            }
        }
        if (verifiedHit != null) {
            pendingPlacementReady = true;
            queueStallTicks = 0;
            debugLongTellyStatus = 'P';
        } else {
            debugLongTellyStatus = 'R';
            if (pendingQueueIndex >= 0 && ++queueStallTicks >= 3) {
                queueRetryTicks[pendingQueueIndex] = 2;
                skippedQueueMask |= 1 << pendingQueueIndex;
                queueStallTicks = 0;
                pendingQueueIndex = -1;
            }
        }
    }

    private void easeActivationRotation(EntityPlayerSP player, float previousYaw, float previousPitch, int lookBucket, boolean cameraAligned) {
        float smoothTicks = ACTIVATION_SMOOTH_TICKS;
        boolean ramping = smoothTicks >= 1.0F && (float) activationTicks <= smoothTicks;

        float easeFraction = ramping
                ? 1.0F - (float) Math.pow(0.05, 1.0 / (double) smoothTicks)
                : 1.0F;
        if (ramping) {
            float distance = Math.max(Math.abs(MathHelper.wrapAngleTo180_float(targetYaw - previousYaw)), Math.abs(targetPitch - previousPitch));
            easeFraction = Math.min(1.0F, easeFraction * rotationEaseScale(distance));
        }
        float targetBucket = (float) Math.round(MathHelper.wrapAngleTo180_float(targetYaw - yawGridBase) / 45.0F);
        if (isLookLocked() && isLongTellyEnabled() && queuedBlockCount > 0 && !cameraAligned) {
            targetBucket = (float) lookBucket;
        }
        float currentBucket = (float) Math.round(MathHelper.wrapAngleTo180_float(previousYaw - yawGridBase) / 45.0F);
        while (targetBucket - currentBucket > 4.0F) {
            targetBucket -= 8.0F;
        }
        while (targetBucket - currentBucket < -4.0F) {
            targetBucket += 8.0F;
        }
        float nextBucket = targetBucket;
        float maxStep = YAW_BUCKET_STEP;
        boolean stepping = !player.onGround;
        if (ramping) {
            activationYawAccumulator += Math.abs(targetBucket - currentBucket) * easeFraction * ACTIVATION_YAW_LAG;
            maxStep = (float) Math.floor(activationYawAccumulator);
            activationYawAccumulator -= maxStep;
            stepping = true;
        } else {
            activationYawAccumulator = 0.0F;
        }
        if (stepping && Math.abs(targetBucket - currentBucket) > maxStep) {
            nextBucket = currentBucket + Math.signum(targetBucket - currentBucket) * maxStep;
        }
        aimYawWithJitter(yawGridBase + nextBucket * 45.0F, jitter(0.18F));
        if (ramping) {
            float pitchDelta = targetPitch - previousPitch;
            if (Math.abs(pitchDelta) > 0.5F) {
                aimPitch(RotationUtils.clampPitch(previousPitch + pitchDelta * easeFraction));
            }
        }
    }

    private void sendRotations() {
        // Raven: RotationHelper.setRotations(targetYaw, targetPitch). In Ryause the stored
        // rotations are served by getRotations() through RotationManager when the packet is built.
        debugSentYaw = targetYaw;
        previousSentPitch = lastSentPitch;
        lastSentYaw = targetYaw;
        lastSentPitch = targetPitch;

        lastBaseYaw = targetYaw - pendingYawJitter;
        lastBasePitch = targetPitch;
        rotationSentThisTick = true;
        rotationsValid = true;

        movementFixActive = true;
        if (!fakeStarted) {
            startTimer.reset();
            startPitch = mc.thePlayer.rotationPitch;
            fakeStarted = true;
        }
    }

    @Override
    public FakeRotation fakeRotation() {
        return fakeRotation;
    }

    @Override
    public long fakeRotationStart() {
        return startTimer.get();
    }

    @Override
    public float fakeRotationStartPitch() {
        return startPitch;
    }

    @Override
    public float[] getRotations(float yaw, float pitch) {
        if (!isEnabled() || !rotationsValid) {
            return null;
        }
        return new float[]{targetYaw, targetPitch};
    }

    @Override
    public boolean isScaffolding() {
        return isEnabled();
    }

    @Override
    public int spoofedSlot() {
        return getSpoofedSlot();
    }

    private void placeSelectedBlock(int groundCandidateIndex, Vec3 verifiedHit, Placement placement) {
        if (pendingPlacementReady && placementDelayTicks > 0 && !isLongTellyEnabled()) {
            debugLongTellyStatus = 'L';
        }
        if (groundCandidateIndex >= 0 && placementDelayTicks <= 0) {
            placeBlock(candidates[groundCandidateIndex]);
        } else if (verifiedHit != null && placementDelayTicks <= 0) {
            placeBlock(placement);
        } else if (pendingPlacementReady && (isLongTellyEnabled() || placementDelayTicks <= 0)) {
            if (placeBlock(pendingPlacement)) {
                verificationBlock = pendingPlacement.getTarget();
                verificationDelayTicks = 4;
            }
        }
    }

    private void updateKeepYPlacement(EntityPlayerSP player, Vec3 position, Vec3 motion) {
        if (getActiveKeepYMode().equals("Telly B") && keepYStage > 0 && !player.onGround) {
            int nextBlockY = MathHelper.floor_double(position.yCoord + motion.yCoord);
            if (nextBlockY <= keepYStartHeight && position.yCoord > (double) (keepYStartHeight + 1)) {
                useCurrentHeight = true;
                Placement placement = findPlacement();
                if (placement != null && placementDelayTicks <= 0 && !placedThisTick) {
                    Vec3 hit = raycastFace(placement, lastSentYaw, lastSentPitch);
                    if (hit != null) {
                        placeBlock(placement);
                    }
                }
            }
        }
        if (isKeepYActive() && keepYStage > 0 && placementDelayTicks <= 0) {
            for (int placements = placementAttemptsThisTick; placements < getPlacementLimit(); placements++) {
                if (!placeKeepYFromRay()) {
                    break;
                }
            }
        }
    }

    private boolean allowPacket(Packet<?> packet) {
        if (packet instanceof C08PacketPlayerBlockPlacement) {
            if (sendingPlacement || sendingAutoClick) {
                return true;
            }
            return !(rotationSentThisTick || rotationSentLastTick);
        }
        if (!(packet instanceof C07PacketPlayerDigging)) {
            return true;
        }
        C07PacketPlayerDigging dig = (C07PacketPlayerDigging) packet;
        if (dig.getStatus() != C07PacketPlayerDigging.Action.START_DESTROY_BLOCK
                && dig.getStatus() != C07PacketPlayerDigging.Action.ABORT_DESTROY_BLOCK
                && dig.getStatus() != C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK) {
            return true;
        }
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || !(player.getHeldItem() != null && player.getHeldItem().getItem() instanceof ItemBlock)) {
            return true;
        }
        return !(rotationSentThisTick || rotationSentLastTick);
    }

    private boolean allowMouse(int button) {
        if (mc.currentScreen != null) {
            return true;
        }
        return button > 1;
    }

    private int buildCandidates(int groundY) {
        EntityPlayerSP player = mc.thePlayer;
        Vec3 position = player.getPositionVector();
        int minX = MathHelper.floor_double(position.xCoord - 0.3);
        int maxX = MathHelper.floor_double(position.xCoord + 0.3);
        int minZ = MathHelper.floor_double(position.zCoord - 0.3);
        int maxZ = MathHelper.floor_double(position.zCoord + 0.3);
        double motionX = player.motionX;
        double motionZ = player.motionZ;
        double horizontalSpeed = ScaffoldUtils.getHorizontalSpeed(player);
        boolean forwardOnly = horizontalSpeed >= 0.02;
        int count = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!isSolidSupport(x, groundY, z) || isInteractableAt(x, groundY, z)) {
                    continue;
                }
                for (int f = 0; f < HORIZONTAL_FACES.length && count < candidates.length; f++) {
                    EnumFacing face = HORIZONTAL_FACES[f];
                    int targetX = x + face.getFrontOffsetX();
                    int targetZ = z + face.getFrontOffsetZ();
                    if (forwardOnly && !(neededBlock != null && targetX == neededBlock.getX() && targetZ == neededBlock.getZ())
                            && (double) face.getFrontOffsetX() * motionX + (double) face.getFrontOffsetZ() * motionZ
                            < 0.15 * horizontalSpeed) {
                        continue;
                    }
                    if (isReplaceableAt(targetX, groundY, targetZ)) {
                        candidates[count] = new Placement(new BlockPos(x, groundY, z), face);
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private int matchCandidate(int candidateCount, float candidateYaw, float candidatePitch) {
        MovingObjectPosition hit = rayCastBlock(candidateYaw, candidatePitch);
        if (hit == null) {
            return -1;
        }
        for (int i = 0; i < candidateCount; i++) {
            if (candidates[i].matches(hit)) {
                return i;
            }
        }
        return -1;
    }

    private void buildPrediction() {
        hasPrediction = true;
        EntityPlayerSP player = mc.thePlayer;
        Vec3 position = player.getPositionVector();
        Vec3 motion = new Vec3(player.motionX, player.motionY, player.motionZ);
        Arrays.fill(predictedPositions, position);
        try {
            SimulatedPlayer simulatedPlayer = createSimulation();
            if (isShortDiagonalJump()) {
                simulatedPlayer.rotationYaw = player.rotationYaw;
                simulatedPlayer.movementInput.moveForward = getForwardInput();
                simulatedPlayer.movementInput.moveStrafe = getStrafeInput();
                simulatedPlayer.movementInput.jump = false;
            }
            predictedPositions[0] = new Vec3(position.xCoord, simulatedPlayer.getPos().yCoord, position.zCoord);
            for (int t = 1; t < predictedPositions.length; t++) {
                simulatedPlayer.tick();
                predictedPositions[t] = simulatedPlayer.getPos();
            }
        } catch (Throwable ex) {
            double verticalMotion = motion.yCoord;
            double y = position.yCoord;
            for (int t = 1; t < predictedPositions.length; t++) {
                y += verticalMotion;
                verticalMotion = (verticalMotion - 0.08) * 0.98;
                predictedPositions[t] = new Vec3(position.xCoord + motion.xCoord * t,
                        y, position.zCoord + motion.zCoord * t);
            }
        }
    }

    private boolean isAbovePredictedPath(int blockX, int blockY, int blockZ) {
        EntityPlayerSP player = mc.thePlayer;
        Vec3 position = player.getPositionVector();
        if ((double) blockY + 1.0 <= position.yCoord + 0.001) {
            return false;
        }
        if (!hasPrediction) {
            buildPrediction();
        }
        double dx = ((double) blockX + 0.5) - position.xCoord;
        double dz = ((double) blockZ + 0.5) - position.zCoord;
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        float targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float quadrantAngle = Math.abs(targetYaw % 90.0F);
        boolean diagonal = quadrantAngle > 22.5F && quadrantAngle < 67.5F;
        int predictionIndex = (int) (horizontalDistance * (diagonal ? 1.5 : 1.0) + 0.7);
        predictionIndex = MathHelper.clamp_int(predictionIndex, 0, predictedPositions.length - 1);

        return (double) blockY > predictedPositions[predictionIndex].yCoord;
    }

    private Vec3 simulatePosition(int ticks, InputState input) {
        EntityPlayerSP player = mc.thePlayer;
        Vec3 position = player.getPositionVector();
        try {
            SimulatedPlayer simulatedPlayer = SimulatedPlayer.fromClientPlayer(player.movementInput);
            simulatedPlayer.rotationYaw = player.rotationYaw;
            simulatedPlayer.movementInput.moveForward = input.getForward();
            simulatedPlayer.movementInput.moveStrafe = input.getStrafe();
            simulatedPlayer.movementInput.jump = input.isJump();
            simulatedPlayer.movementInput.sneak = false;
            for (int t = 0; t < ticks; t++) {
                simulatedPlayer.tick();
            }
            return simulatedPlayer.getPos();
        } catch (Throwable t) {
            Vec3 motion = new Vec3(player.motionX, player.motionY, player.motionZ);
            return position.addVector(motion.xCoord * ticks, 0.0, motion.zCoord * ticks);
        }
    }

    private double getSupportOverhang(double playerX, double playerZ) {
        EntityPlayerSP player = mc.thePlayer;
        int groundY = MathHelper.floor_double(player.getPositionVector().yCoord) - 1;
        int centerX = MathHelper.floor_double(playerX);
        int centerZ = MathHelper.floor_double(playerZ);
        double best = 999.0;
        for (int x = centerX - 1; x <= centerX + 1; x++) {
            for (int z = centerZ - 1; z <= centerZ + 1; z++) {
                if (!isSolidSupport(x, groundY, z)) {
                    continue;
                }
                double nearestX = MathHelper.clamp_double(playerX, x, x + 1.0);
                double nearestZ = MathHelper.clamp_double(playerZ, z, z + 1.0);
                double distance = Math.max(Math.abs(playerX - nearestX), Math.abs(playerZ - nearestZ));
                if (distance < best) {
                    best = distance;
                }
            }
        }
        return best;
    }

    private boolean isNearEdge(int simTicks, InputState input) {
        Vec3 predictedPosition = simulatePosition(simTicks, input);
        EntityPlayerSP player = mc.thePlayer;
        Vec3 motion = new Vec3(player.motionX, player.motionY, player.motionZ);
        double horizontalSpeed = ScaffoldUtils.getHorizontalSpeed(player);
        double probeX = predictedPosition.xCoord;
        double probeZ = predictedPosition.zCoord;
        if (horizontalSpeed > 0.01) {
            double lead = edgeDistance.getInput();
            probeX += motion.xCoord / horizontalSpeed * lead;
            probeZ += motion.zCoord / horizontalSpeed * lead;
        }
        double overhang = getSupportOverhang(probeX, probeZ);
        if (simTicks == 1) {
            debugOverhang = overhang;
        }
        return overhang > 0.0;
    }

    private void findNeededBlock(int groundY) {
        neededBlock = null;
        EntityPlayerSP player = mc.thePlayer;
        Vec3 position = player.getPositionVector();
        try {
            SimulatedPlayer simulatedPlayer = createSimulation();
            for (int t = 0; t < 5 && neededBlock == null; t++) {
                simulatedPlayer.tick();
                Vec3 predictedPosition = simulatedPlayer.getPos();
                checkUnsupportedCorners(predictedPosition.xCoord, predictedPosition.zCoord, groundY);
            }
        } catch (Throwable t) {
            Vec3 motion = new Vec3(player.motionX, player.motionY, player.motionZ);
            for (int k = 1; k <= 5 && neededBlock == null; k++) {
                checkUnsupportedCorners(position.xCoord + motion.xCoord * (double) k, position.zCoord + motion.zCoord * (double) k, groundY);
            }
        }
    }

    private SimulatedPlayer createSimulation() {
        SimulatedPlayer simulatedPlayer = SimulatedPlayer.fromClientPlayer(mc.thePlayer.movementInput);
        if (predictionInputPlayer == mc.thePlayer && !Float.isNaN(predictionInputYaw)) {
            simulatedPlayer.rotationYaw = predictionInputYaw;
        }
        simulatedPlayer.movementInput.sneak = false;
        return simulatedPlayer;
    }

    private void checkUnsupportedCorners(double playerX, double playerZ, int groundY) {
        Vec3 motion = new Vec3(mc.thePlayer.motionX, mc.thePlayer.motionY, mc.thePlayer.motionZ);
        double bestScore = -1.0E9;
        for (int corner = 0; corner < 4; corner++) {
            double offsetX = ((corner & 1) == 0) ? -0.3 : 0.3;
            double offsetZ = ((corner & 2) == 0) ? -0.3 : 0.3;
            int blockX = MathHelper.floor_double(playerX + offsetX);
            int blockZ = MathHelper.floor_double(playerZ + offsetZ);
            if (!isReplaceableAt(blockX, groundY, blockZ)) {
                continue;
            }
            double score = offsetX * motion.xCoord + offsetZ * motion.zCoord;
            double centerOffsetX = ((double) blockX + 0.5) - playerX;
            double centerOffsetZ = ((double) blockZ + 0.5) - playerZ;
            float cellYaw = (float) Math.toDegrees(Math.atan2(-centerOffsetX, centerOffsetZ));
            float yawOffset = Math.abs(MathHelper.wrapAngleTo180_float(cellYaw - lastSentYaw));
            score += 0.01 * (double) (180.0F - yawOffset) / 180.0;
            if (score > bestScore) {
                bestScore = score;
                neededBlock = new BlockPos(blockX, groundY, blockZ);
            }
        }
    }

    private FaceGeometry getFaceGeometry(Placement placement, float candidateYaw) {
        int blockX = placement.support.getX();
        int blockY = placement.support.getY();
        int blockZ = placement.support.getZ();
        EnumFacing face = placement.face;
        EntityPlayerSP player = mc.thePlayer;
        Vec3 position = player.getPositionVector();
        double eyeX = position.xCoord;
        double eyeY = position.yCoord + (double) player.getEyeHeight();
        double eyeZ = position.zCoord;
        double directionX = -Math.sin(Math.toRadians(candidateYaw));
        double directionZ = Math.cos(Math.toRadians(candidateYaw));
        if (face == EnumFacing.UP) {
            double topY = (double) blockY + 1.0;
            if (eyeY <= topY + 0.05) {
                return null;
            }
            double nearDistance = 0.001;
            double farDistance = 4.0;
            if (Math.abs(directionX) < 1.0E-6) {
                if (eyeX < (double) blockX + 0.05 || eyeX > (double) blockX + 0.95) {
                    return null;
                }
            } else {
                double minEdgeIntersection = ((double) blockX + 0.05 - eyeX) / directionX;
                double maxEdgeIntersection = ((double) blockX + 0.95 - eyeX) / directionX;
                nearDistance = Math.max(nearDistance, Math.min(minEdgeIntersection, maxEdgeIntersection));
                farDistance = Math.min(farDistance, Math.max(minEdgeIntersection, maxEdgeIntersection));
            }
            if (Math.abs(directionZ) < 1.0E-6) {
                if (eyeZ < (double) blockZ + 0.05 || eyeZ > (double) blockZ + 0.95) {
                    return null;
                }
            } else {
                double minEdgeIntersection = ((double) blockZ + 0.05 - eyeZ) / directionZ;
                double maxEdgeIntersection = ((double) blockZ + 0.95 - eyeZ) / directionZ;
                nearDistance = Math.max(nearDistance, Math.min(minEdgeIntersection, maxEdgeIntersection));
                farDistance = Math.min(farDistance, Math.max(minEdgeIntersection, maxEdgeIntersection));
            }
            if (nearDistance >= farDistance) {
                return null;
            }
            return new FaceGeometry(true, nearDistance, farDistance, eyeY, topY);
        }
        if (face.getFrontOffsetY() != 0) {
            return null;
        }
        double distance;
        double hitCoordinate;
        double blockEdge;
        if (face.getFrontOffsetX() != 0) {
            double facePlane = (double) blockX + ((face.getFrontOffsetX() > 0) ? 1.0 : 0.0);
            if ((eyeX - facePlane) * (double) face.getFrontOffsetX() <= 0.0 || Math.abs(directionX) < 1.0E-6) {
                return null;
            }
            distance = (facePlane - eyeX) / directionX;
            hitCoordinate = eyeZ + directionZ * distance;
            blockEdge = blockZ;
        } else {
            double facePlane = (double) blockZ + ((face.getFrontOffsetZ() > 0) ? 1.0 : 0.0);
            if ((eyeZ - facePlane) * (double) face.getFrontOffsetZ() <= 0.0 || Math.abs(directionZ) < 1.0E-6) {
                return null;
            }
            distance = (facePlane - eyeZ) / directionZ;
            hitCoordinate = eyeX + directionX * distance;
            blockEdge = (double) blockX;
        }
        if (distance <= 0.0 || distance > 4.0) {
            return null;
        }
        if (hitCoordinate < blockEdge + 0.05 || hitCoordinate > blockEdge + 0.95) {
            return null;
        }
        return new FaceGeometry(false, distance, distance, eyeY, blockY);
    }

    private float findFacePitch(Placement placement, float candidateYaw) {
        FaceGeometry geometry = getFaceGeometry(placement, candidateYaw);
        if (geometry == null) {
            return Float.NaN;
        }
        double[] samples = geometry.topFace ? TOP_FACE_SAMPLES : SIDE_FACE_SAMPLES;
        for (double sample : samples) {
            float candidatePitch;
            if (geometry.topFace) {
                double sampleDistance = geometry.nearDistance + (geometry.farDistance - geometry.nearDistance) * sample;
                candidatePitch = (float) Math.toDegrees(Math.atan2(geometry.eyeY - geometry.surfaceY, sampleDistance));
            } else {
                candidatePitch = (float) Math.toDegrees(
                        Math.atan2(geometry.eyeY - (geometry.surfaceY + sample), geometry.nearDistance));
            }
            if (candidatePitch > 90.0F) {
                candidatePitch = 90.0F;
            }
            candidatePitch = quantizeRotation(candidatePitch);
            if (raycastFace(placement, candidateYaw, candidatePitch) != null) {
                return candidatePitch;
            }
        }
        return Float.NaN;
    }

    private float findNearestFacePitch(Placement placement, float candidateYaw, float currentPitch) {
        FaceGeometry geometry = getFaceGeometry(placement, candidateYaw);
        if (geometry == null) {
            return Float.NaN;
        }
        double minimumPitch;
        double maximumPitch;
        if (geometry.topFace) {
            minimumPitch = Math.toDegrees(Math.atan2(geometry.eyeY - geometry.surfaceY, geometry.farDistance));
            maximumPitch = Math.toDegrees(Math.atan2(geometry.eyeY - geometry.surfaceY, geometry.nearDistance));
        } else {
            minimumPitch = Math.toDegrees(Math.atan2(geometry.eyeY - (geometry.surfaceY + 0.95), geometry.nearDistance));
            maximumPitch = Math.toDegrees(Math.atan2(geometry.eyeY - (geometry.surfaceY + 0.05), geometry.nearDistance));
        }

        double margin = Math.min(0.35, (maximumPitch - minimumPitch) * 0.25);
        double innerMinimum = minimumPitch + margin;
        double innerMaximum = maximumPitch - margin;
        if (innerMinimum > innerMaximum) {
            innerMinimum = (minimumPitch + maximumPitch) * 0.5;
            innerMaximum = innerMinimum;
        }
        if ((double) currentPitch >= innerMinimum && (double) currentPitch <= innerMaximum
                && raycastFace(placement, candidateYaw, currentPitch) != null) {
            return currentPitch;
        }
        double desiredPitch = (double) currentPitch;
        double span = innerMaximum - innerMinimum;
        double step = Math.min(0.45, span * 0.30);
        if (desiredPitch < innerMinimum) {
            desiredPitch = innerMinimum + randomFloat(0.0F, (float) step);
        } else if (desiredPitch > innerMaximum) {
            desiredPitch = innerMaximum - randomFloat(0.0F, (float) step);
        }
        float candidatePitch = quantizeRotation(RotationUtils.clampPitch((float) desiredPitch));
        if (raycastFace(placement, candidateYaw, candidatePitch) != null) {
            return candidatePitch;
        }
        double[] samples = {0.5 + randomFloat(-0.06F, 0.06F), 0.3 + randomFloat(-0.05F, 0.05F),
                0.7 + randomFloat(-0.05F, 0.05F)};
        for (double sample : samples) {
            float samplePitch = quantizeRotation(RotationUtils.clampPitch((float) (minimumPitch + (maximumPitch - minimumPitch) * sample)));
            if (raycastFace(placement, candidateYaw, samplePitch) != null) {
                return samplePitch;
            }
        }
        return Float.NaN;
    }

    private int getCandidateScore(int index) {
        if (neededBlock == null) {
            return 0;
        }
        Placement candidate = candidates[index];
        int targetX = candidate.support.getX() + candidate.face.getFrontOffsetX();
        int targetZ = candidate.support.getZ() + candidate.face.getFrontOffsetZ();
        if (targetX == neededBlock.getX() && targetZ == neededBlock.getZ()) {
            return 2;
        }
        int distance = Math.abs(targetX - neededBlock.getX()) + Math.abs(targetZ - neededBlock.getZ());
        return (distance == 1) ? 1 : 0;
    }

    private void updateEagle(InputState input) {
        if (!sneakEnabled.isToggled() || tellyJumping || isTellyTakeoff()) {
            eagleSneaking = false;
            eagleReleaseTicks = -1;
            return;
        }
        EntityPlayerSP player = mc.thePlayer;
        if (!player.onGround) {
            eagleSneaking = false;
            eagleReleaseTicks = -1;
            return;
        }
        if (isNearEdge(1, input)) {
            eagleSneaking = true;
            eagleReleaseTicks = -1;
        } else if (eagleSneaking) {
            if (isNearEdge(2, input)) {
                eagleReleaseTicks = -1;
            } else {
                if (eagleReleaseTicks < 0) {
                    double delayTicks = sneakDelay.getInput() / 50.0;
                    int wholeTicks = (int) delayTicks;
                    eagleReleaseTicks = wholeTicks + ((Math.random() < delayTicks - wholeTicks) ? 1 : 0);
                }
                if (eagleReleaseTicks > 0) {
                    eagleReleaseTicks--;
                } else {
                    eagleSneaking = false;
                }
            }
        }
        if (eagleSneaking && !input.isSneak()) {
            input.setSneak(true);
            input.setForward(input.getForward() * 0.3F);
            input.setStrafe(input.getStrafe() * 0.3F);
        }
    }

    private float getTravelYaw() {
        EntityPlayerSP player = mc.thePlayer;
        Vec3 motion = new Vec3(player.motionX, player.motionY, player.motionZ);
        if (motion.xCoord * motion.xCoord + motion.zCoord * motion.zCoord > 0.0016) {
            return (float) (Math.atan2(-motion.xCoord, motion.zCoord) * 180.0 / Math.PI);
        }
        return getInputYaw();
    }

    private boolean shouldStopSprint() {
        if (alwaysSprint.isToggled() || tellyJumping || isTellyTakeoff()) {
            sprintStopRequested = false;
            return false;
        }
        float yawOffset = Math.abs(MathHelper.wrapAngleTo180_float(lastSentYaw - getTravelYaw()));
        if (sprintStopRequested) {
            if (yawOffset < SPRINT_MAX_YAW_OFFSET - 10.0F) {
                sprintStopRequested = false;
            }
        } else if (yawOffset > SPRINT_MAX_YAW_OFFSET + 5.0F) {
            sprintStopRequested = true;
        }
        return sprintStopRequested;
    }

    private void applySprintPolicy(boolean stop) {
        if (alwaysSprint.isToggled()) {
            sprintToggleCooldown = 0;
        }
        if (sprintToggleCooldown > 0) {
            sprintToggleCooldown--;
        }
        if (stop == sprintSuppressed || sprintToggleCooldown > 0) {
            if (sprintSuppressed) {
                mc.thePlayer.setSprinting(false);
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), false);
            }
            return;
        }
        sprintToggleCooldown = 4;
        if (stop) {
            sprintWasPressed = mc.gameSettings.keyBindSprint.isKeyDown();
            sprintSuppressed = true;
            mc.thePlayer.setSprinting(false);
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), false);
        } else {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(),
                    sprintWasPressed || ScaffoldUtils.isBindDown(mc.gameSettings.keyBindSprint));
            sprintSuppressed = false;
        }
    }

    private String getTellyMode() {
        return tellyMode.getInput() == 0 || (tellyOnJump.isToggled() && !isJumpPressed())
                ? "Disabled" : selectedOption(tellyMode);
    }

    private String getKeepYMode() {
        return keepMode.getInput() == 0 ? "Disabled" : selectedOption(keepMode);
    }

    private boolean isIceSelectionEnabled() {
        return iceThreshold.getInput() > -0.595;
    }

    private boolean isKeepYActive() {
        return !getKeepYMode().equals("Disabled")
                && (!keepYOnRightClick.isToggled() || Mouse.isButtonDown(1));
    }

    private String getActiveKeepYMode() {
        return isKeepYActive() ? getKeepYMode() : "Disabled";
    }

    private float randomFloat(float minimum, float maximum) {
        return (float) (minimum + Math.random() * (maximum - minimum));
    }

    private float getPlayerYaw() {
        return mc.thePlayer.rotationYaw;
    }

    private float getServerYaw() {
        return rotationSentLastTick ? lastSentYaw : getPlayerYaw();
    }

    private float quantizeMouseRotation(float value, float reference) {
        float delta = value - reference;
        float snapped = Math.round(delta / MOUSE_ROTATION_INCREMENT) * MOUSE_ROTATION_INCREMENT;
        return reference + snapped;
    }

    private float unwrapYaw(float angle, float target) {
        return target + MathHelper.wrapAngleTo180_float(angle - target);
    }

    private float clampRotationDelta(float delta, float limit) {
        limit = MathHelper.clamp_float(limit, 0.0F, 180.0F);
        return MathHelper.clamp_float(delta, -limit, limit);
    }

    private float quantizeRotation(float angle) {
        return (float) ((double) angle - (double) angle % ROTATION_INCREMENT);
    }

    private float jitter(float maximumDegrees) {
        float offset = quantizeRotation(randomFloat(-maximumDegrees, maximumDegrees));
        if (offset == 0.0F) {
            offset = (randomFloat(0.0F, 1.0F) < 0.5F) ? (float) ROTATION_INCREMENT : (float) -ROTATION_INCREMENT;
        }
        return offset;
    }

    private void updateYawJitter() {
        yawJitterAmplitude += randomFloat(-0.055F, 0.055F);
        yawJitterAmplitude = MathHelper.clamp_float(yawJitterAmplitude, MIN_YAW_JITTER, MAX_YAW_JITTER);
    }

    private float nextYawJitter() {
        return jitter(yawJitterAmplitude);
    }

    private float rotationEaseScale(float distance) {
        float influence = MathHelper.clamp_float((distance - 1.0F) / 5.0F, 0.0F, 1.0F);
        return 1.0F + (rotationEaseRate - 1.0F) * influence;
    }

    private float[] easeRotations(float fromYaw, float fromPitch, float toYaw,
                              float toPitch) {
        float yawDelta = MathHelper.wrapAngleTo180_float(toYaw - fromYaw);
        float pitchDelta = RotationUtils.clampPitch(toPitch) - fromPitch;
        float distance = (float) Math.sqrt(yawDelta * yawDelta + pitchDelta * pitchDelta);
        if (distance <= 1.0F) {
            rotationEaseSlowdown = 0.0F;
            return new float[]{toYaw, RotationUtils.clampPitch(toPitch)};
        }
        float speedLimit;
        if (!rotationEaseStarted) {
            speedLimit = 73.0F;
            rotationEaseStarted = true;
            rotationEaseSlowdown = 0.0F;
        } else {
            speedLimit = 43.0F - rotationEaseSlowdown;
            if (rotationEaseSlowdown < 10.0F) {
                rotationEaseSlowdown += randomFloat(3.0F, 4.0F);
            }
        }
        speedLimit -= randomFloat(0.1F, 1.0F);
        speedLimit *= rotationEaseScale(distance);

        float step = Math.min(speedLimit, distance);
        float scale = step / distance;
        return new float[]{fromYaw + yawDelta * scale, RotationUtils.clampPitch(fromPitch + pitchDelta * scale)};
    }

    private float smooth(float angle, float smoothingFactor) {
        float randomizedFactor = MathHelper.clamp_float(smoothingFactor + randomFloat(-0.1F, 0.1F), 0.0F, 1.0F);
        return angle * (0.5F + 0.5F * (1.0F - randomizedFactor));
    }

    private float[] getRotationsToOffset(double offsetX, double offsetY, double offsetZ, float currentYaw, float currentPitch) {
        double horizontalDistance = Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
        float yawDelta = MathHelper.wrapAngleTo180_float((float) (Math.atan2(offsetZ, offsetX) * 180.0 / Math.PI) - 90.0F - currentYaw);
        float pitchDelta = MathHelper.wrapAngleTo180_float((float) (-Math.atan2(offsetY, horizontalDistance) * 180.0 / Math.PI) - currentPitch);
        yawDelta = (Math.abs(yawDelta) <= 1.0F) ? 0.0F : smooth(clampRotationDelta(yawDelta, 180.0F), 0.0F);
        pitchDelta = (Math.abs(pitchDelta) <= 1.0F) ? 0.0F : smooth(clampRotationDelta(pitchDelta, 180.0F), 0.0F);
        return new float[]{quantizeRotation(currentYaw + yawDelta), quantizeRotation(currentPitch + pitchDelta)};
    }

    private float getMovementYaw(float movementYaw, float forward, float strafe) {
        if (forward < 0.0F) {
            movementYaw += 180.0F;
        }
        if (strafe != 0.0F) {
            float strafeScale = (forward == 0.0F) ? 1.0F : 0.5F * Math.signum(forward);
            movementYaw += -90.0F * strafeScale * Math.signum(strafe);
        }
        return movementYaw;
    }

    private int getForwardInput() {
        int forward = 0;
        if (ScaffoldUtils.isBindDown(mc.gameSettings.keyBindForward)) {
            forward++;
        }
        if (ScaffoldUtils.isBindDown(mc.gameSettings.keyBindBack)) {
            forward--;
        }
        return forward;
    }

    private int getStrafeInput() {
        int strafe = 0;
        if (ScaffoldUtils.isBindDown(mc.gameSettings.keyBindLeft)) {
            strafe++;
        }
        if (ScaffoldUtils.isBindDown(mc.gameSettings.keyBindRight)) {
            strafe--;
        }
        return strafe;
    }

    private boolean isMoving() {
        boolean forward = ScaffoldUtils.isBindDown(mc.gameSettings.keyBindForward);
        boolean backward = ScaffoldUtils.isBindDown(mc.gameSettings.keyBindBack);
        boolean left = ScaffoldUtils.isBindDown(mc.gameSettings.keyBindLeft);
        boolean right = ScaffoldUtils.isBindDown(mc.gameSettings.keyBindRight);
        return (forward != backward) || (left != right);
    }

    private boolean isJumpPressed() {
        return ScaffoldUtils.isBindDown(mc.gameSettings.keyBindJump);
    }

    private int updateCardinalSide(float yaw) {
        float quadrantAngle = ((yaw + 180.0F) % 90.0F + 90.0F) % 90.0F;
        if (quadrantAngle > 8.0F && quadrantAngle < 37.0F) {
            cardinalSide = 1;
        } else if (quadrantAngle > 53.0F && quadrantAngle < 82.0F) {
            cardinalSide = -1;
        }
        return cardinalSide;
    }

    private boolean isDiagonalMovement(float yaw) {
        float quadrantAngle = Math.abs(yaw % 90.0F);
        if (diagonalMovement) {
            if (quadrantAngle < 16.0F || quadrantAngle > 74.0F) {
                diagonalMovement = false;
            }
        } else if (quadrantAngle > 24.0F && quadrantAngle < 66.0F) {
            diagonalMovement = true;
        }
        return diagonalMovement;
    }

    private float getInputYaw() {
        return MathHelper.wrapAngleTo180_float(getMovementYaw(getPlayerYaw(), getForwardInput(), getStrafeInput()));
    }

    private boolean isTellyTakeoff() {
        if (mc.thePlayer.onGround && isMoving() && !hasCeilingAbove()) {
            String keepYMode = getActiveKeepYMode();
            boolean keepYEnabled = keepYMode.equals("Telly A") || keepYMode.equals("Telly B");
            boolean tellyEnabled = getTellyMode().equals("Short") || isLongTellyEnabled();
            return (keepYEnabled && keepYStage > 0) || (tellyEnabled && isJumpPressed());
        }
        return false;
    }

    private boolean isManualTellyTakeoff() {
        if (mc.thePlayer.onGround && isMoving() && !hasCeilingAbove() && isJumpPressed()) {
            return getTellyMode().equals("Short") || isLongTellyEnabled();
        }
        return false;
    }

    private boolean isLongTellyEnabled() {
        return getTellyMode().equals("Long");
    }

    private boolean isShortDiagonalJump() {
        double speedX = Math.abs(mc.thePlayer.motionX);
        double speedZ = Math.abs(mc.thePlayer.motionZ);
        return !mc.thePlayer.onGround && getTellyMode().equals("Short") && speedX * speedX + speedZ * speedZ > 0.0016
                && Math.min(speedX, speedZ) > Math.max(speedX, speedZ) * 0.25;
    }

    private boolean isLookLocked() {
        return longTellyMissTicks < LOOK_LOCK_MISS_LIMIT;
    }

    private EnumFacing faceFromDelta(int dx, int dz) {
        if (dx > 0) {
            return EnumFacing.EAST;
        }
        if (dx < 0) {
            return EnumFacing.WEST;
        }
        if (dz > 0) {
            return EnumFacing.SOUTH;
        }
        return EnumFacing.NORTH;
    }

    private boolean intersectsPlayer(Vec3 position, int cx, int cy, int cz) {
        return (double) cx + 1.0 > position.xCoord - 0.3 && (double) cx < position.xCoord + 0.3
                && (double) cy + 1.0 > position.yCoord && (double) cy < position.yCoord + 1.8
                && (double) cz + 1.0 > position.zCoord - 0.3 && (double) cz < position.zCoord + 0.3;
    }

    private Placement findQueueSupport(int supportIndex, boolean upFirst, int cx, int cy, int cz) {
        int supportX;
        int supportZ;
        EnumFacing supportFace;
        int directionIndex = upFirst ? ((supportIndex == 0) ? 4 : supportIndex - 1) : supportIndex;
        int supportY = cy;
        if (directionIndex == 0) {
            supportX = cx - longTellyForwardX;
            supportZ = cz - longTellyForwardZ;
            supportFace = faceFromDelta(longTellyForwardX, longTellyForwardZ);
        } else if (directionIndex == 1) {
            supportX = cx - longTellyLateralX;
            supportZ = cz - longTellyLateralZ;
            supportFace = faceFromDelta(longTellyLateralX, longTellyLateralZ);
        } else if (directionIndex == 2) {
            supportX = cx + longTellyLateralX;
            supportZ = cz + longTellyLateralZ;
            supportFace = faceFromDelta(-longTellyLateralX, -longTellyLateralZ);
        } else if (directionIndex == 3) {
            supportX = cx + longTellyForwardX;
            supportZ = cz + longTellyForwardZ;
            supportFace = faceFromDelta(-longTellyForwardX, -longTellyForwardZ);
        } else {
            supportX = cx;
            supportY = cy - 1;
            supportZ = cz;
            supportFace = EnumFacing.UP;
        }
        return isSolidSupport(supportX, supportY, supportZ) && !isInteractableAt(supportX, supportY, supportZ)
                ? new Placement(new BlockPos(supportX, supportY, supportZ), supportFace) : null;
    }

    private void buildLongTellyQueue(Vec3 motion) {
        resetLongTellyQueue();
        if (ticksSinceGrounded > 3) {
            return;
        }
        Vec3 position = mc.thePlayer.getPositionVector();
        longTellyRowY = MathHelper.floor_double(position.yCoord) - 1;
        double speedX = Math.abs(motion.xCoord);
        double speedZ = Math.abs(motion.zCoord);
        if (speedX * speedX + speedZ * speedZ < 0.01) {
            return;
        }
        int directionX = 0;
        int directionZ = 0;
        if (speedX >= speedZ * 2.4) {
            directionX = (motion.xCoord > 0.0) ? 1 : -1;
        } else if (speedZ >= speedX * 2.4) {
            directionZ = (motion.zCoord > 0.0) ? 1 : -1;
        } else {
            return;
        }
        if (longTellySprintJump && longTellyNeedsSideUpdate) {
            longTellyNeedsSideUpdate = false;

            if (hasLongTellyOrigin) {
                int travelledX = lastGroundX - longTellyOriginX;
                int travelledZ = lastGroundZ - longTellyOriginZ;
                if (travelledX * longTellyLateralX + travelledZ * longTellyLateralZ >= 1) {
                    longTellySide = -longTellySide;
                }
            } else {
                double lean = motion.xCoord * (double) (-directionZ) + motion.zCoord * (double) directionX;
                if (lean > 0.02) {
                    longTellySide = 1;
                } else if (lean < -0.02) {
                    longTellySide = -1;
                }
            }
            longTellyOriginX = lastGroundX;
            longTellyOriginZ = lastGroundZ;
            hasLongTellyOrigin = true;
        }
        longTellyForwardX = directionX;
        longTellyForwardZ = directionZ;
        longTellyLateralX = -directionZ * longTellySide;
        longTellyLateralZ = directionX * longTellySide;
        for (int i = 0; i < 3; i++) {
            int forwardOffset = longTellySprintJump ? i + 1 : i;
            queuedBlocks[i] = new BlockPos(lastGroundX + forwardOffset * directionX,
                    longTellyRowY + (longTellySprintJump ? 0 : 1),
                    lastGroundZ + forwardOffset * directionZ);
        }
        queuedBlockCount = 3;
    }

    private boolean findLongTellyPlacement() {
        EntityPlayerSP player = mc.thePlayer;
        Vec3 position = player.getPositionVector();
        float cameraYaw = yawGridBase;
        queueCursor = 0;
        while (queueCursor < queuedBlockCount && !isReplaceableAt(queuedBlocks[queueCursor])) {
            queueCursor++;
        }
        if (pendingQueueIndex >= 0 && (pendingQueueIndex < queueCursor || pendingQueueIndex >= queuedBlockCount)) {
            pendingQueueIndex = -1;
            queueStallTicks = 0;
        }
        for (int queueIndex = queueCursor; queueIndex < queuedBlockCount; queueIndex++) {
            if ((skippedQueueMask & (1 << queueIndex)) != 0) {
                continue;
            }
            BlockPos queuedBlock = queuedBlocks[queueIndex];
            int cx = queuedBlock.getX();
            int cy = queuedBlock.getY();
            int cz = queuedBlock.getZ();
            if (!isReplaceableAt(queuedBlock)) {
                if (queueIndex == pendingQueueIndex) {
                    pendingQueueIndex = -1;
                }
                continue;
            }
            double distanceX = (double) cx + 0.5 - position.xCoord;
            double distanceZ = (double) cz + 0.5 - position.zCoord;
            if (distanceX * distanceX + distanceZ * distanceZ > 18.0) {
                continue;
            }
            if (intersectsPlayer(position, cx, cy, cz)) {
                continue;
            }
            int firstPass = (queueIndex == pendingQueueIndex) ? 0 : 1;
            boolean upFirst = cy > longTellyRowY
                    || (!player.onGround && player.motionY > 0.0);
            for (int pass = firstPass; pass < 2; pass++) {
                for (int supportIndex = 0; supportIndex < 5; supportIndex++) {
                    Placement support = findQueueSupport(supportIndex, upFirst, cx, cy, cz);
                    if (support == null) {
                        continue;
                    }
                    float candidateYaw;
                    float candidatePitch;
                    if (pass == 0) {
                        candidateYaw = longTellyAimYaw;
                        candidatePitch = findNearestFacePitch(support, candidateYaw, lastSentPitch);
                    } else {
                        float[] candidateYaws = getLongTellyCandidateYaws(support, position, cameraYaw);
                        candidateYaw = Float.NaN;
                        candidatePitch = Float.NaN;
                        for (float baseYaw : candidateYaws) {
                            float jitteredYaw = baseYaw + nextYawJitter();
                            float facePitch = findNearestFacePitch(support, jitteredYaw,
                                    lastSentPitch);
                            if (!Float.isNaN(facePitch)) {
                                candidateYaw = jitteredYaw;
                                candidatePitch = facePitch;
                                break;
                            }
                        }
                    }
                    if (Float.isNaN(candidatePitch)) {
                        continue;
                    }
                    if (queueIndex != pendingQueueIndex) {
                        queueStallTicks = 0;
                    }
                    pendingQueueIndex = queueIndex;
                    pendingPlacement = support;
                    longTellyAimYaw = candidateYaw;
                    longTellyAimPitch = candidatePitch;
                    longTellyYawBucket = Math.round(MathHelper.wrapAngleTo180_float(candidateYaw - cameraYaw) / 45.0F);
                    return true;
                }
            }
        }
        return false;
    }

    private float[] getLongTellyCandidateYaws(Placement placement, Vec3 position, float cameraYaw) {
        double faceCenterX = (double) placement.support.getX() + 0.5 + (double) placement.face.getFrontOffsetX() * 0.5;
        double faceCenterZ = (double) placement.support.getZ() + 0.5 + (double) placement.face.getFrontOffsetZ() * 0.5;
        float faceYaw = (float) Math.toDegrees(
                Math.atan2(-(faceCenterX - position.xCoord), faceCenterZ - position.zCoord));

        int faceBucket = Math.round(MathHelper.wrapAngleTo180_float(faceYaw - cameraYaw) / 45.0F);
        float heldYaw = cameraYaw + (float) longTellyYawBucket * 45.0F;
        float[] candidateYaws = new float[]{
                heldYaw,
                cameraYaw + (float) faceBucket * 45.0F,
                cameraYaw + (float) (faceBucket - 1) * 45.0F,
                cameraYaw + (float) (faceBucket + 1) * 45.0F,
                faceYaw};
        float[] yawScores = new float[candidateYaws.length];
        float backYaw = (float) Math.toDegrees(
                Math.atan2((double) longTellyForwardX, (double) -longTellyForwardZ))
                + (lookingStraightBack ? 0.0F
                : (float) (LOOK_DIAGONAL_BUCKETS * lookSide) * 45.0F);
        for (int first = 0; first < candidateYaws.length; first++) {
            yawScores[first] = isLookLocked()
                    ? Math.abs(MathHelper.wrapAngleTo180_float(candidateYaws[first] - backYaw))
                    + 0.05F
                    * Math.abs(MathHelper.wrapAngleTo180_float(candidateYaws[first] - heldYaw))
                    : Math.abs(MathHelper.wrapAngleTo180_float(candidateYaws[first] - heldYaw));
        }
        for (int first = 0; first < candidateYaws.length; first++) {
            for (int second = first + 1; second < candidateYaws.length; second++) {
                if (yawScores[second] < yawScores[first]) {
                    float previousYaw = candidateYaws[first];
                    candidateYaws[first] = candidateYaws[second];
                    candidateYaws[second] = previousYaw;
                    float previousScore = yawScores[first];
                    yawScores[first] = yawScores[second];
                    yawScores[second] = previousScore;
                }
            }
        }
        return candidateYaws;
    }

    private boolean hasCeilingAbove() {
        Vec3 position = mc.thePlayer.getPositionVector();
        double minY = position.yCoord + 1.0;
        double maxY = position.yCoord + 1.0 + 1.8;
        int y0 = MathHelper.floor_double(minY);
        int y1 = MathHelper.floor_double(maxY - 1.0E-6);
        for (int y = y0; y <= y1; y++) {
            if (hasCornerSupport(position.xCoord, position.zCoord, y)) return true;
        }
        return false;
    }

    private boolean hasJumpPotion() {
        return mc.thePlayer.isPotionActive(Potion.jump);
    }

    private boolean isReplaceable(IBlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.snow_layer) {
            return state.getValue(BlockSnow.LAYERS) == 1;
        }
        return block == Blocks.air || block == Blocks.water || block == Blocks.flowing_water
                || block == Blocks.lava || block == Blocks.flowing_lava || block == Blocks.fire
                || block == Blocks.tallgrass || block == Blocks.deadbush
                || block == Blocks.double_plant || block == Blocks.vine;
    }

    private boolean isReplaceableAt(int x, int y, int z) {
        return isReplaceableAt(new BlockPos(x, y, z));
    }

    private boolean isReplaceableAt(BlockPos position) {
        return isReplaceable(ScaffoldBlockUtils.getBlockState(position));
    }

    private boolean isSolidSupport(int x, int y, int z) {
        return !isReplaceableAt(x, y, z);
    }

    private boolean isInteractableAt(int x, int y, int z) {
        return ScaffoldBlockUtils.isInteractable(ScaffoldBlockUtils.getBlock(x, y, z));
    }

    private Placement findPlacement() {
        debugMissingPlacementReason = 'n';
        EntityPlayerSP player = mc.thePlayer;
        Vec3 position = player.getPositionVector();
        boolean shortDiagonal = isShortDiagonalJump();
        BlockPos target = findPlacementTarget(player, position, shortDiagonal);
        return target == null ? null : findClosestPlacement(target, position, shortDiagonal);
    }

    private BlockPos findPlacementTarget(EntityPlayerSP player, Vec3 position, boolean shortDiagonal) {
        int playerBlockX = MathHelper.floor_double(position.xCoord);
        int playerBlockY = MathHelper.floor_double(position.yCoord);
        int playerBlockZ = MathHelper.floor_double(position.zCoord);
        int targetY = ((keepYStage != 0 && !useCurrentHeight) ? Math.min(playerBlockY, keepYStartHeight) : playerBlockY) - 1;
        int targetX = playerBlockX;
        int targetZ = playerBlockZ;
        if (shortDiagonal) {
            if (!hasPrediction) {
                buildPrediction();
            }
            int ahead = 1;
            while (ahead < 3 && predictedPositions[ahead].yCoord > targetY + 1.0) {
                ahead++;
            }
            if (hasCornerSupport(predictedPositions[ahead].xCoord, predictedPositions[ahead].zCoord, targetY)) {
                debugMissingPlacementReason = 'u';
                return null;
            }
            targetX = MathHelper.floor_double(predictedPositions[ahead].xCoord);
            targetZ = MathHelper.floor_double(predictedPositions[ahead].zCoord);
        } else if (!isReplaceableAt(targetX, targetY, targetZ)) {
            if (!player.onGround && !(isKeepYActive() && keepYStage > 0)) {
                debugMissingPlacementReason = 'u';
                return null;
            }
            Vec3 motion = new Vec3(player.motionX, player.motionY, player.motionZ);
            debugMissingPlacementReason = 'r';
            double horizontalSpeed = ScaffoldUtils.getHorizontalSpeed(player);
            if (horizontalSpeed < 0.01) {
                return null;
            }
            double directionX = motion.xCoord / horizontalSpeed;
            double directionZ = motion.zCoord / horizontalSpeed;
            int previousX = playerBlockX;
            int previousZ = playerBlockZ;
            boolean foundGap = false;
            for (double distance = 0.25; distance <= 2.0 && !foundGap; distance += 0.25) {
                int nextX = MathHelper.floor_double(position.xCoord + directionX * distance);
                int nextZ = MathHelper.floor_double(position.zCoord + directionZ * distance);
                if (nextX == previousX && nextZ == previousZ) {
                    continue;
                }
                nextX = previousX + MathHelper.clamp_int(nextX - previousX, -1, 1);
                nextZ = previousZ + MathHelper.clamp_int(nextZ - previousZ, -1, 1);
                if (nextX != previousX && nextZ != previousZ
                        && !isSolidSupport(previousX, targetY, nextZ) && !isSolidSupport(nextX, targetY, previousZ)) {
                    if (isReplaceableAt(previousX, targetY, nextZ)) {
                        targetX = previousX;
                        targetZ = nextZ;
                    } else if (isReplaceableAt(nextX, targetY, previousZ)) {
                        targetX = nextX;
                        targetZ = previousZ;
                    } else {
                        return null;
                    }
                    foundGap = true;
                } else if (isReplaceableAt(nextX, targetY, nextZ)) {
                    targetX = nextX;
                    targetZ = nextZ;
                    foundGap = true;
                } else if (isSolidSupport(nextX, targetY, nextZ)) {
                    previousX = nextX;
                    previousZ = nextZ;
                } else {
                    return null;
                }
            }
            if (!foundGap) {
                return null;
            }
        }
        return new BlockPos(targetX, targetY, targetZ);
    }

    private Placement findClosestPlacement(BlockPos target, Vec3 position, boolean shortDiagonal) {
        int targetX = target.getX();
        int targetY = target.getY();
        int targetZ = target.getZ();
        double reachSquared = 4.5 * 4.5;
        Placement bestPlacement = null;
        double bestDistance = 0.0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -4; dy <= 0; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    int supportX = targetX + dx;
                    int supportY = targetY + dy;
                    int supportZ = targetZ + dz;
                    if (!(keepYStage == 0 || useCurrentHeight || supportY < keepYStartHeight)) {
                        continue;
                    }
                    double playerOffsetX = (double) supportX + 0.5 - position.xCoord;
                    double playerOffsetY = (double) supportY + 0.5 - position.yCoord;
                    double playerOffsetZ = (double) supportZ + 0.5 - position.zCoord;
                    if (playerOffsetX * playerOffsetX + playerOffsetY * playerOffsetY + playerOffsetZ * playerOffsetZ > reachSquared) {
                        continue;
                    }
                    double targetOffsetX = (double) supportX - (double) targetX;
                    double targetOffsetY = (double) supportY - (double) targetY;
                    double targetOffsetZ = (double) supportZ - (double) targetZ;
                    double targetDistanceSquared = targetOffsetX * targetOffsetX + targetOffsetY * targetOffsetY + targetOffsetZ * targetOffsetZ;
                    if (!shortDiagonal && bestPlacement != null && targetDistanceSquared >= bestDistance) {
                        continue;
                    }
                    BlockPos support = new BlockPos(supportX, supportY, supportZ);
                    IBlockState supportState = ScaffoldBlockUtils.getBlockState(support);
                    if (isReplaceable(supportState) || ScaffoldBlockUtils.isInteractable(supportState.getBlock())) {
                        continue;
                    }
                    EnumFacing side = findBestPlacementFace(supportX, supportY, supportZ, targetX, targetY, targetZ);
                    if (side == null) {
                        continue;
                    }
                    if (shortDiagonal) {
                        if (intersectsPlayer(position, supportX + side.getFrontOffsetX(), supportY + side.getFrontOffsetY(), supportZ + side.getFrontOffsetZ())) {
                            continue;
                        }
                        targetOffsetX += side.getFrontOffsetX();
                        targetOffsetY += side.getFrontOffsetY();
                        targetOffsetZ += side.getFrontOffsetZ();
                        targetDistanceSquared = targetOffsetX * targetOffsetX + targetOffsetY * targetOffsetY + targetOffsetZ * targetOffsetZ;
                    }
                    if (bestPlacement == null || targetDistanceSquared < bestDistance) {
                        bestDistance = targetDistanceSquared;
                        bestPlacement = new Placement(support, side);
                    }
                }
            }
        }
        if (bestPlacement == null) {
            debugMissingPlacementReason = 'n';
            return null;
        }
        return bestPlacement;
    }

    private EnumFacing findBestPlacementFace(int supportX, int supportY, int supportZ, int targetX, int targetY, int targetZ) {
        EnumFacing bestFace = null;
        double bestDistance = 0.0;
        for (EnumFacing face : PLACEMENT_FACES) {
            int blockX = supportX + face.getFrontOffsetX();
            int blockY = supportY + face.getFrontOffsetY();
            int blockZ = supportZ + face.getFrontOffsetZ();
            if (blockY <= targetY && isReplaceableAt(blockX, blockY, blockZ)
                    && (!(isKeepYActive() && keepYStage > 0) || blockY == targetY)) {
                double offsetX = (double) blockX - (double) targetX;
                double offsetY = (double) blockY - (double) targetY;
                double offsetZ = (double) blockZ - (double) targetZ;
                double distanceSquared = offsetX * offsetX + offsetY * offsetY + offsetZ * offsetZ;
                if (bestFace == null || distanceSquared < bestDistance || (distanceSquared == bestDistance && face == EnumFacing.UP)) {
                    bestDistance = distanceSquared;
                    bestFace = face;
                }
            }
        }
        return bestFace;
    }

    private Vec3 raycastFace(Placement placement, float candidateYaw, float candidatePitch) {
        MovingObjectPosition hit = rayCastBlock(candidateYaw, candidatePitch);
        return placement.matches(hit) ? hit.hitVec : null;
    }

    private boolean hasStableFaceAim(Placement placement) {
        return raycastFace(placement, lastBaseYaw, lastBasePitch) != null
                && raycastFace(placement, lastBaseYaw + 0.5F, lastBasePitch) != null
                && raycastFace(placement, lastBaseYaw - 0.5F, lastBasePitch) != null
                && raycastFace(placement, lastBaseYaw,
                RotationUtils.clampPitch(lastBasePitch - 0.35F)) != null
                && raycastFace(placement, lastBaseYaw,
                RotationUtils.clampPitch(lastBasePitch + 0.35F)) != null;
    }

    private Vec3 aimShortDiagonalFace(Placement placement) {
        EntityPlayerSP player = mc.thePlayer;
        double dx = placement.support.getX() + 0.5 + placement.face.getFrontOffsetX() * 0.5 - player.posX;
        double dz = placement.support.getZ() + 0.5 + placement.face.getFrontOffsetZ() * 0.5 - player.posZ;
        float centerYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float[] yaws = {targetYaw, lastSentYaw, centerYaw};
        for (float desiredYaw : yaws) {
            float candidateYaw = quantizeMouseRotation(lastSentYaw + MathHelper.wrapAngleTo180_float(desiredYaw - lastSentYaw), lastSentYaw);
            for (int pass = 0; pass < 2; pass++) {
                float candidatePitch = pass == 0 ? findNearestFacePitch(placement, candidateYaw, targetPitch)
                        : findFacePitch(placement, candidateYaw);
                if (Float.isNaN(candidatePitch)) {
                    continue;
                }
                candidatePitch = RotationUtils.clampPitch(quantizeMouseRotation(candidatePitch, lastSentPitch));
                Vec3 hit = raycastFace(placement, candidateYaw, candidatePitch);
                if (hit != null) {
                    aimYaw(candidateYaw);
                    aimPitch(candidatePitch);
                    lastYawBucket = Math.round(MathHelper.wrapAngleTo180_float(candidateYaw - yawGridBase) / 45.0F);
                    return hit;
                }
            }
        }
        return null;
    }

    private boolean placeKeepYFromRay() {
        MovingObjectPosition hit = rayCastBlock(lastSentYaw, lastSentPitch);
        if (hit == null || hit.sideHit == EnumFacing.DOWN) {
            return false;
        }
        EntityPlayerSP player = mc.thePlayer;
        BlockPos support = hit.getBlockPos();
        BlockPos target = ScaffoldBlockUtils.offsetPos(hit);
        int floorY = MathHelper.floor_double(player.posY);
        int placeY = (useCurrentHeight ? floorY : Math.min(floorY, keepYStartHeight)) - 1;
        if (target.getY() != placeY
                || !isSolidSupport(support.getX(), support.getY(), support.getZ())
                || isInteractableAt(support.getX(), support.getY(), support.getZ())
                || !isReplaceableAt(target.getX(), target.getY(), target.getZ())) {
            return false;
        }
        double dx = target.getX() + 0.5 - player.posX;
        double dz = target.getZ() + 0.5 - player.posZ;
        double leadX = player.motionX * 2.0;
        double leadZ = player.motionZ * 2.0;
        double leadSq = leadX * leadX + leadZ * leadZ;
        double along = leadSq > 0.0001
                ? MathHelper.clamp_double((dx * leadX + dz * leadZ) / leadSq, 0.0, 1.0) : 0.0;
        double offsetX = dx - leadX * along;
        double offsetZ = dz - leadZ * along;
        if (offsetX * offsetX + offsetZ * offsetZ > 1.0) {
            return false;
        }
        return placeBlock(new Placement(support, hit.sideHit))
                && !isReplaceableAt(target.getX(), target.getY(), target.getZ());
    }

    private int getPlacementLimit() {
        return MathHelper.clamp_int((int) multiplace.getInput(), 1, 3);
    }

    private boolean placeBlock(Placement placement) {
        if (placementAttemptsThisTick >= getPlacementLimit()) {
            return false;
        }
        EnumFacing side = placement.face;
        EntityPlayerSP player = mc.thePlayer;
        if (!ScaffoldUtils.nullCheck() || side == null) {
            return false;
        }
        BlockPos support = placement.support;
        BlockPos target = placement.getTarget();
        IBlockState supportState = ScaffoldBlockUtils.getBlockState(support);
        if (isReplaceable(supportState) || supportState.getBlock().isReplaceable(mc.theWorld, support)
                || ScaffoldBlockUtils.isInteractable(supportState.getBlock())
                || !isReplaceable(ScaffoldBlockUtils.getBlockState(target))) {
            return false;
        }
        Vec3 exactHit = raycastFace(placement, lastSentYaw, lastSentPitch);
        if (exactHit == null || !selectPlacementStack(player)) {
            return false;
        }
        ItemStack heldStack = player.getHeldItem();
        ItemBlock item = (ItemBlock) heldStack.getItem();
        if (!ScaffoldBlockUtils.canPlaceBlockOnSide(heldStack, support, side)) {
            return false;
        }
        boolean placed;
        placementAttemptsThisTick++;
        sendingPlacement = true;
        try {
            placed = mc.playerController.onPlayerRightClick(player, mc.theWorld, heldStack, support, side, exactHit);
        } finally {
            sendingPlacement = false;
        }
        placed = placed && ScaffoldBlockUtils.check(target, item.getBlock());
        heldBlockCount = getBlockCount(player.getHeldItem());
        if (placed) {
            placedThisTick = true;
            lastPlacementHit = exactHit;
            lastPlacementTime = System.currentTimeMillis();
            longTellyMissTicks = 0;
            debugPlacementPitchDelta = rotationSentLastTick ? (lastSentPitch - previousSentPitch) : 0.0F;
            if (Math.abs(debugPlacementPitchDelta) > Math.abs(debugMaxPlacementPitchDelta)) {
                debugMaxPlacementPitchDelta = debugPlacementPitchDelta;
            }
            if (isBasicDebugEnabled()) {
                printDebug(String.format("&7placed &f(%d,%d,%d) &7face=&f%s",
                        target.getX(), target.getY(), target.getZ(), side));
            }
            if (!silentSwing.isToggled()) {
                mc.thePlayer.swingItem();
            } else {
                mc.thePlayer.sendQueue.addToSendQueue(new C0APacketAnimation());
            }
        }
        return placed;
    }

    private boolean isUnsupportedAt(double px, double pz) {
        EntityPlayerSP player = mc.thePlayer;
        int y = MathHelper.floor_double(player.getPositionVector().yCoord) - 1;
        return !hasCornerSupport(px, pz, y);
    }

    private boolean hasCornerSupport(double x, double z, int y) {
        return isSolidSupport(MathHelper.floor_double(x - 0.3), y, MathHelper.floor_double(z - 0.3))
                || isSolidSupport(MathHelper.floor_double(x + 0.3), y, MathHelper.floor_double(z - 0.3))
                || isSolidSupport(MathHelper.floor_double(x - 0.3), y, MathHelper.floor_double(z + 0.3))
                || isSolidSupport(MathHelper.floor_double(x + 0.3), y, MathHelper.floor_double(z + 0.3));
    }

    private void syncPosition() {
        syncPosition(new ScaledResolution(mc));
    }

    private void syncPosition(ScaledResolution resolution) {
        int w = Math.max(1, resolution.getScaledWidth());
        int h = Math.max(1, resolution.getScaledHeight());
        if (Float.isNaN(relativePosX) || Float.isNaN(relativePosY)) {
            if (Float.isNaN(posX) || Float.isNaN(posY)) {
                posX = (float) w / 2 + 9;
                posY = (float) h / 2 - (float) mc.fontRendererObj.FONT_HEIGHT / 2 + 1;
            }
            relativePosX = posX / w;
            relativePosY = posY / h;
        }
        posX = relativePosX * w;
        posY = relativePosY * h;
    }

    private void renderBlockCount(int alpha) {
        renderBlockCount(alpha, false);
    }

    private void renderBlockCount(int alpha, boolean editing) {
        int blocks = getTotalBlocks();
        if (editing && blocks == 0) {
            blocks = 64;
        }
        String color = "§";
        if (blocks <= 5) {
            color += "c";
        } else if (blocks <= 15) {
            color += "6";
        } else if (blocks <= 25) {
            color += "e";
        } else {
            color = "";
        }
        int colorAlpha = ScaffoldUtils.mergeAlpha(-1, alpha);
        ScaledResolution scaledResolution = new ScaledResolution(mc);
        syncPosition(scaledResolution);

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        mc.fontRendererObj.drawStringWithShadow(color + blocks + " §rblock" + (blocks == 1 ? "" : "s"),
                posX,
                posY,
                colorAlpha
        );
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    private static final class Placement {
        private final BlockPos support;
        private final EnumFacing face;

        private Placement(BlockPos support, EnumFacing face) {
            this.support = support;
            this.face = face;
        }

        private BlockPos getTarget() {
            return support.offset(face);
        }

        private boolean matches(MovingObjectPosition hit) {
            return hit != null && support.equals(hit.getBlockPos()) && face == hit.sideHit;
        }
    }

    private static final class FaceGeometry {
        private final boolean topFace;
        private final double nearDistance;
        private final double farDistance;
        private final double eyeY;
        private final double surfaceY;

        private FaceGeometry(boolean topFace, double nearDistance, double farDistance, double eyeY, double surfaceY) {
            this.topFace = topFace;
            this.nearDistance = nearDistance;
            this.farDistance = farDistance;
            this.eyeY = eyeY;
            this.surfaceY = surfaceY;
        }
    }

    private class EditScreen extends GuiScreen {
        private GuiButtonExt resetBtn;
        private boolean dragging;
        private float actualX, actualY;
        private float lastActualX, lastActualY;
        private int lastMouseX, lastMouseY;

        @Override
        public void initGui() {
            super.initGui();
            buttonList.add(resetBtn = new GuiButtonExt(1, width - 90, height - 25, 85, 20, "Reset position"));
            syncPosition(new ScaledResolution(mc));
            actualX = posX;
            actualY = posY;
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            ScaledResolution resolution = new ScaledResolution(mc);
            if (!dragging) {
                syncPosition(resolution);
                actualX = posX;
                actualY = posY;
            }

            drawRect(0, 0, width, height, 0xB2000000);
            setAbsolutePosition(actualX, actualY, resolution);
            renderBlockCount(255, true);
            actualX = posX;
            actualY = posY;

            String message = "Edit the position by dragging.";
            int textX = resolution.getScaledWidth() / 2 - fontRendererObj.getStringWidth(message) / 2;
            int textY = resolution.getScaledHeight() / 2 - 20;
            drawColoredString(message, '-', textX, textY, 2L, 0L, true, mc.fontRendererObj);

            try {
                handleInput();
            } catch (IOException ignored) {
            }
            super.drawScreen(mouseX, mouseY, partialTicks);
        }

        @Override
        protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
            super.mouseClickMove(mouseX, mouseY, button, timeSinceLastClick);
            if (button != 0) return;

            if (dragging) {
                actualX = lastActualX + (mouseX - lastMouseX);
                actualY = lastActualY + (mouseY - lastMouseY);
            } else {
                int blocks = getTotalBlocks();
                if (blocks == 0) blocks = 64;
                String text = blocks + " block" + (blocks == 1 ? "" : "s");
                int textWidth = fontRendererObj.getStringWidth(text);
                int textHeight = fontRendererObj.FONT_HEIGHT;
                float minX = posX - 2;
                float minY = posY - 2;
                float maxX = posX + textWidth + 2;
                float maxY = posY + textHeight + 2;
                if (mouseX >= minX && mouseX <= maxX && mouseY >= minY && mouseY <= maxY) {
                    dragging = true;
                    lastMouseX = mouseX;
                    lastMouseY = mouseY;
                    lastActualX = actualX;
                    lastActualY = actualY;
                }
            }
        }

        @Override
        protected void mouseReleased(int mouseX, int mouseY, int state) {
            super.mouseReleased(mouseX, mouseY, state);
            if (state == 0) {
                dragging = false;
            }
        }

        @Override
        public void actionPerformed(GuiButton button) {
            if (button == resetBtn) {
                resetPosition();
                actualX = posX;
                actualY = posY;
            }
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderWorld(RenderWorldLastEvent event) {
        if (!isVisualDebugEnabled() || mc.theWorld == null) {
            return;
        }
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || !rotationSentThisTick) {
            return;
        }

        Vec3 position = player.getPositionVector();
        Vec3 eye = new Vec3(position.xCoord, position.yCoord + (double) player.getEyeHeight(), position.zCoord);
        double yawRad = Math.toRadians((double) lastSentYaw);
        double pitchRad = Math.toRadians((double) lastSentPitch);
        double horizontal = Math.cos(pitchRad);
        Vec3 end = new Vec3(
                eye.xCoord - Math.sin(yawRad) * horizontal * 4.5,
                eye.yCoord - Math.sin(pitchRad) * 4.5,
                eye.zCoord + Math.cos(yawRad) * horizontal * 4.5);

        MovingObjectPosition ray = rayCastBlock(lastSentYaw, lastSentPitch);
        int rayColor = 0xA0FF5555;
        if (ray != null) {
            end = ray.hitVec;
            rayColor = 0xA055FFFF;
        }
        drawLine(eye, end, 2.0F, rayColor);

        if (lastPlacementHit != null && System.currentTimeMillis() - lastPlacementTime <= 750L) {
            double s = 0.09;
            int placeColor = 0xF055FF55;
            drawLine(lastPlacementHit.addVector(-s, 0.0, 0.0),
                    lastPlacementHit.addVector(s, 0.0, 0.0), 3.0F, placeColor);
            drawLine(lastPlacementHit.addVector(0.0, -s, 0.0),
                    lastPlacementHit.addVector(0.0, s, 0.0), 3.0F, placeColor);
            drawLine(lastPlacementHit.addVector(0.0, 0.0, -s),
                    lastPlacementHit.addVector(0.0, 0.0, s), 3.0F, placeColor);
        }
    }

    private void logTickState(EntityPlayerSP player, Vec3 position) {
        if (isVerboseDebugEnabled()) {
            debugTicks++;
            boolean dryStreak = !player.onGround && longTellyMissTicks >= 2;
            if (debugTicks % 20 == 0 || dryStreak) {
                printDebug(String.format(
                        "&7g=&f%b &7twr=&f%b &7iTwr=&f%b &7stage=&f%d &7sY=&f%d &7rot=&f%.0f/%.0f &7cR=&f%b &7blk=&f%d &7mfix=&f%b &7fwd=&f%b &7jmp=&f%b &7ceil=&f%b &7keepY=&f%b &7sprOff=&f%b",
                        player.onGround, tellyJumping, isTellyTakeoff(), keepYStage, keepYStartHeight,
                        lastSentYaw, lastSentPitch, canRotate, heldBlockCount, movementFixActive,
                        isMoving(), isJumpPressed(), hasCeilingAbove(), isKeepYActive(),
                        sprintSuppressed));
                printDebug(String.format(
                        "&7fx=&f%.2f/%.2f &7cand=&f%d &7need=&f%s &7sel=&f%s &7k=&f%d &7eag=&f%b/%.2f &7side=&f%d &7off=&f%.1f &7mv=&f%.1f &7pd=&f%.3f/%.2f &7cps=&f%.1f%c &7ys=&f%.0f/%.0f/%.0f &7lt=&f%s",
                        position.xCoord - Math.floor(position.xCoord), position.zCoord - Math.floor(position.zCoord), debugCandidateCount,
                        neededBlock != null ? (neededBlock.getX() + "," + neededBlock.getZ()) : "-", getAimSelectionDebug(), lastYawBucket,
                        eagleSneaking, debugOverhang, cardinalSide, debugYawGridOffset,
                        debugMovementYawOffset, debugPlacementPitchDelta, debugMaxPlacementPitchDelta, measuredClickCps, clickState,
                        debugSnappedYaw, debugVerifiedYaw, debugSentYaw,
                        getLongTellyDebug()));
            }
        }
    }

    private void updateRotationDebug(Vec3 motion, float cameraYaw) {
        if (motion.xCoord * motion.xCoord + motion.zCoord * motion.zCoord > 0.0016) {
            float moveDir = (float) Math.toDegrees(Math.atan2(-motion.xCoord, motion.zCoord));
            debugMovementYawOffset = MathHelper.wrapAngleTo180_float(moveDir - cameraYaw);
        }

        debugYawGridOffset = Math.abs(MathHelper.wrapAngleTo180_float(targetYaw - yawGridBase
                - (float) Math.round(MathHelper.wrapAngleTo180_float(targetYaw - yawGridBase) / 45.0F) * 45.0F));
    }

    private String getAimSelectionDebug() {
        switch (debugAimSelection) {
            case 1:
                return "A" + debugAimScore;
            case 2:
                return "S" + debugAimScore;
            case 3:
                return "AIR";
            case 4:
                return "LT";
            case 5:
                return "HOLD";
            default:
                return "-";
        }
    }

    private String getLongTellyDebug() {
        if (!(isLongTellyEnabled() && (tellyJumping || isManualTellyTakeoff()))) {
            return "b" + debugPlacementStatus + "/r" + debugLongTellyStatus;
        }
        return (longTellySprintJump ? "S" : "N") + (longTellySide > 0 ? "R" : "L") + ":" + queuedBlockCount
                + "/c" + queueCursor + "/k" + skippedQueueMask
                + "/d" + longTellyMissTicks + "/x" + revertedPlacementCount + "/b" + debugPlacementStatus
                + "/r" + debugLongTellyStatus + "/f" + (pendingPlacement == null ? "-" : pendingPlacement.face);
    }

    private boolean isBasicDebugEnabled() {
        String mode = selectedOption(debugMode);
        return mode.equals("Basic") || mode.equals("Verbose");
    }

    private boolean isVerboseDebugEnabled() {
        return selectedOption(debugMode).equals("Verbose");
    }

    private boolean isVisualDebugEnabled() {
        return selectedOption(debugMode).equals("Visual");
    }

    private void printDebug(String message) {
        ScaffoldUtils.sendRawMessage(ScaffoldUtils.formatColor("&8[&bScaffold&8]&r " + message));
    }

    private void drawLine(Vec3 start, Vec3 end, float width, int color) {
        double viewerX = mc.getRenderManager().viewerPosX;
        double viewerY = mc.getRenderManager().viewerPosY;
        double viewerZ = mc.getRenderManager().viewerPosZ;
        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glLineWidth(width);
        GlStateManager.color((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F,
                (color & 255) / 255.0F, (color >>> 24) / 255.0F);
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex3d(start.xCoord - viewerX, start.yCoord - viewerY, start.zCoord - viewerZ);
        GL11.glVertex3d(end.xCoord - viewerX, end.yCoord - viewerY, end.zCoord - viewerZ);
        GL11.glEnd();
        RenderUtils.resetColor();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glPopMatrix();
    }
}
