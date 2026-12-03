package omg.depchaivl.ryause.module.player;

import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.ModuleManager;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.SliderSetting;
import omg.depchaivl.ryause.util.BlockUtils;
import omg.depchaivl.ryause.util.ItemUtils;
import omg.depchaivl.ryause.util.KeyUtils;
import omg.depchaivl.ryause.util.PlayerUtils;
import omg.depchaivl.ryause.util.RotationManager;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Native port of the Clutch script: aim at the closest solid block, place against it while falling, and snap the
 * aim back when the clutch is over.
 */
public class ClutchTestModule extends Module {
    private static final Map<String, Integer> BLOCK_SCORE = new HashMap<String, Integer>();
    private static final double HW = 0.3;
    private static final double[][] CORNERS = {{-HW, -HW}, {HW, -HW}, {-HW, HW}, {HW, HW}};

    static {
        BLOCK_SCORE.put("obsidian", 0);
        BLOCK_SCORE.put("end_stone", 1);
        BLOCK_SCORE.put("planks", 2);
        BLOCK_SCORE.put("log", 2);
        BLOCK_SCORE.put("log2", 2);
        BLOCK_SCORE.put("glass", 3);
        BLOCK_SCORE.put("stained_glass", 3);
        BLOCK_SCORE.put("hardened_clay", 4);
        BLOCK_SCORE.put("stained_hardened_clay", 4);
        BLOCK_SCORE.put("stone", 5);
        BLOCK_SCORE.put("wool", 5);
    }

    public static ClutchTestModule instance;
    public static SliderSetting reach, speed, snapbackSpeed, maxDistance, rotationTolerance;
    public static ButtonSetting simulateFuture;

    private float aimYaw, aimPitch;
    private Vec3 targetHitVec;
    private EnumFacing targetSide;
    private BlockPos targetHitBlock;

    private boolean hasAim, resetting, placing, placeQueued;
    private boolean slotWasSwapped, autoClickerWasOn;

    private int prevSlot = -1;
    private int plannedSlot = -1;
    private int lastPlacedX = -999, lastPlacedY = -999, lastPlacedZ = -999;
    private int clutchBlocksPlaced;

    private BlockPos placeHitBlock;
    private EnumFacing placeHitSide;
    private Vec3 placeHitVec;

    private static final class Candidate {
        final double score;
        final BlockPos pos;

        Candidate(double score, BlockPos pos) {
            this.score = score;
            this.pos = pos;
        }
    }

    private static final class Aim {
        final Vec3 hitVec;
        final EnumFacing side;
        final BlockPos hitBlock;
        final float yaw;
        final float pitch;

        Aim(Vec3 hitVec, EnumFacing side, BlockPos hitBlock, float yaw, float pitch) {
            this.hitVec = hitVec;
            this.side = side;
            this.hitBlock = hitBlock;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    private static final class AimCandidate {
        final double cost;
        final float yaw;
        final float pitch;

        AimCandidate(double cost, float yaw, float pitch) {
            this.cost = cost;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    public ClutchTestModule(int key) {
        super("Clutch Test", Category.player, key);
        instance = this;
    }

    @Override
    public void link() {
        reach = (SliderSetting) ModuleManager.setting(this, "Reach");
        speed = (SliderSetting) ModuleManager.setting(this, "Speed");
        snapbackSpeed = (SliderSetting) ModuleManager.setting(this, "Snapback Speed");
        maxDistance = (SliderSetting) ModuleManager.setting(this, "Max distance");
        rotationTolerance = (SliderSetting) ModuleManager.setting(this, "Rotation Tolerance");
        simulateFuture = (ButtonSetting) ModuleManager.setting(this, "Simulate future position");
    }

    @Override
    public void onEnable() {
        this.hasAim = false;
        this.resetting = false;
        this.placing = false;
        this.placeQueued = false;
        this.slotWasSwapped = false;
        this.autoClickerWasOn = false;
        this.prevSlot = -1;
        this.plannedSlot = -1;
        this.lastPlacedX = this.lastPlacedY = this.lastPlacedZ = -999;
        this.clutchBlocksPlaced = 0;
        this.aimYaw = 0.0f;
        this.aimPitch = 0.0f;
        this.targetHitVec = null;
        this.targetSide = null;
        this.targetHitBlock = null;
        this.placeHitBlock = null;
        this.placeHitSide = null;
        this.placeHitVec = null;
    }

    @Override
    public void onDisable() {
        this.placeQueued = false;
        this.placeHitBlock = null;
        this.placeHitSide = null;
        this.placeHitVec = null;
        this.disablePlacing();
        this.hasAim = false;
        this.resetting = false;
        this.targetHitVec = null;
        this.targetSide = null;
        this.targetHitBlock = null;
        this.plannedSlot = -1;
    }

    @Override
    public void onPreUpdate() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        if (this.placeQueued) {
            this.placeQueued = false;
            this.placeNow();
        }

        if (mc.currentScreen != null || mc.isGamePaused()) {
            this.clearAim();
            this.disablePlacing();
            return;
        }

        if (mc.thePlayer.onGround) {
            this.clutchBlocksPlaced = 0;
        }

        BlockPos below = new BlockPos(
                MathHelper.floor_double(mc.thePlayer.posX),
                MathHelper.floor_double(mc.thePlayer.posY) - 1,
                MathHelper.floor_double(mc.thePlayer.posZ));
        boolean needsClutch = canPlaceThrough(BlockUtils.getBlock(below));

        if (!needsClutch) {
            this.disablePlacing();
            if (mc.thePlayer.onGround && this.hasAim) {
                this.clearAim();
            }
            return;
        }

        int weakSlot = pickBlockSlot();
        if (weakSlot == -1) {
            this.disablePlacing();
            return;
        }
        this.plannedSlot = weakSlot;

        Aim aim = this.clutchAim();
        if (aim != null) {
            this.targetHitVec = aim.hitVec;
            this.targetSide = aim.side;
            this.targetHitBlock = aim.hitBlock;
            this.aimYaw = aim.yaw;
            this.aimPitch = aim.pitch;
            this.hasAim = true;
            this.resetting = false;
        }

        if (this.hasAim && !this.placing) {
            this.enablePlacing();
        }

        if (this.placing) {
            KeyUtils.release(mc.gameSettings.keyBindAttack);
            KeyUtils.release(mc.gameSettings.keyBindUseItem);
            this.equipPlannedSlot();
        }
    }

    @Override
    public float[] getRotations(float yaw, float pitch) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return null;
        }

        if (mc.currentScreen != null || mc.isGamePaused()) {
            this.disablePlacing();
            return null;
        }

        float serverYaw = RotationManager.lastYaw;
        float serverPitch = RotationManager.lastPitch;

        if (this.resetting) {
            this.aimYaw = mc.thePlayer.rotationYaw;
            this.aimPitch = mc.thePlayer.rotationPitch;
            float[] sm = this.smoothed(this.aimYaw, this.aimPitch, true, serverYaw, serverPitch);
            if (Math.abs(sm[0] - this.aimYaw) < 0.5f && Math.abs(sm[1] - this.aimPitch) < 0.5f) {
                this.resetting = false;
                return null;
            }
            return sm;
        }

        if (!this.hasAim) {
            return null;
        }

        float[] sm = this.smoothed(this.aimYaw, this.aimPitch, false, serverYaw, serverPitch);

        if (this.placing && this.targetHitVec != null) {
            MovingObjectPosition hit = PlayerUtils.rayTraceBlocks(reach.getInput(), sm[0], sm[1]);
            if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && this.sameHit(hit)) {
                int blocks = (int) maxDistance.getInput();
                if (blocks == 0 || this.clutchBlocksPlaced < blocks) {
                    double tolerance = rotationTolerance.getInput();
                    if (Math.abs(sm[0] - serverYaw) <= tolerance && Math.abs(sm[1] - serverPitch) <= tolerance) {
                        this.placeQueued = true;
                        this.placeHitBlock = hit.getBlockPos();
                        this.placeHitSide = hit.sideHit;
                        this.placeHitVec = hit.hitVec;
                    }
                }
            }
        }

        return sm;
    }

    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        if (this.placing && event.button > -1) {
            event.setCanceled(true);
        }
    }

    private void placeNow() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        if (this.placeHitBlock == null || this.placeHitSide == null || this.placeHitVec == null) {
            return;
        }
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null) {
            return;
        }
        if (mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, held,
                this.placeHitBlock, this.placeHitSide, this.placeHitVec)) {
            if (this.placeHitSide != EnumFacing.UP) {
                ++this.clutchBlocksPlaced;
            }
            this.lastPlacedX = this.placeHitBlock.getX();
            this.lastPlacedY = this.placeHitBlock.getY();
            this.lastPlacedZ = this.placeHitBlock.getZ();
            mc.thePlayer.swingItem();
        }
    }

    private void enablePlacing() {
        if (this.placing) {
            return;
        }
        this.placing = true;
        this.slotWasSwapped = false;
        this.prevSlot = PlayerUtils.currentSlot();

        Module autoClicker = ModuleManager.get("AutoClicker");
        this.autoClickerWasOn = autoClicker != null && autoClicker.isEnabled();
        if (this.autoClickerWasOn) {
            autoClicker.disable();
        }
    }

    private void disablePlacing() {
        if (!this.placing) {
            return;
        }

        if (mc.thePlayer != null && this.slotWasSwapped && this.prevSlot != -1 && this.prevSlot != PlayerUtils.currentSlot()) {
            PlayerUtils.setSlot(this.prevSlot, true);
        }

        this.placing = false;
        this.slotWasSwapped = false;
        this.prevSlot = -1;
        this.plannedSlot = -1;

        if (mc.thePlayer != null && mc.currentScreen == null) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindAttack.getKeyCode(), Mouse.isButtonDown(0));
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), Mouse.isButtonDown(1));
        }

        if (this.autoClickerWasOn) {
            Module autoClicker = ModuleManager.get("AutoClicker");
            if (autoClicker != null && !autoClicker.isEnabled()) {
                autoClicker.enable();
            }
            this.autoClickerWasOn = false;
        }
    }

    private void clearAim() {
        this.targetHitVec = null;
        this.targetSide = null;
        this.targetHitBlock = null;
        this.lastPlacedX = this.lastPlacedY = this.lastPlacedZ = -999;
        this.clutchBlocksPlaced = 0;
        if (this.hasAim) {
            this.resetting = true;
        }
        this.hasAim = false;
    }

    private Aim clutchAim() {
        Vec3 pos = new Vec3(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
        Vec3 eye = pos.addVector(0.0, (double) mc.thePlayer.getEyeHeight(), 0.0);
        double reachDistance = reach.getInput();

        boolean simulate = simulateFuture.isToggled();
        Vec3 futurePos = simulate ? this.simulateFuturePosition(pos) : pos;

        int feetX = MathHelper.floor_double(pos.xCoord);
        int feetY = MathHelper.floor_double(pos.yCoord);
        int feetZ = MathHelper.floor_double(pos.zCoord);
        int minX = feetX - 5, maxX = feetX + 4;
        int minZ = feetZ - 5, maxZ = feetZ + 4;
        int maxY = feetY - 1;
        int minY = feetY - 4;

        List<Candidate> candidates = new ArrayList<Candidate>();
        for (int y = maxY; y >= minY; --y) {
            for (int x = minX; x <= maxX; ++x) {
                for (int z = minZ; z <= maxZ; ++z) {
                    BlockPos block = new BlockPos(x, y, z);
                    if (canPlaceThrough(BlockUtils.getBlock(block))) {
                        continue;
                    }

                    double currentDistance = distanceToAabb(pos, block);
                    double futureDistance = distanceToAabb(futurePos, block);
                    double score = simulate ? currentDistance * 0.3 + futureDistance * 0.7 : currentDistance;
                    if (x == this.lastPlacedX && y == this.lastPlacedY && z == this.lastPlacedZ) {
                        score *= 0.95;
                    }
                    candidates.add(new Candidate(score, block));
                }
            }
        }

        candidates.sort(new Comparator<Candidate>() {
            @Override
            public int compare(Candidate a, Candidate b) {
                return Double.compare(a.score, b.score);
            }
        });

        ItemStack held = mc.thePlayer.inventory.getStackInSlot(this.plannedSlot);
        if (!BlockUtils.isBlockItem(held)) {
            return null;
        }

        for (Candidate candidate : candidates) {
            boolean underPlayer = isBlockUnderPlayer(candidate.pos, pos);
            Aim result = this.getBestRotationsToBlock(held, candidate.pos, eye, reachDistance, underPlayer);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private Aim getBestRotationsToBlock(ItemStack held, BlockPos block, Vec3 eye, double reachDistance, boolean underPlayer) {
        final double inset = 0.05;
        final double step = 0.2;
        final double jitter = step * 0.1;

        boolean faceSouth = Math.abs(eye.zCoord - (double) (block.getZ() + 1)) < Math.abs(eye.zCoord - (double) block.getZ());
        boolean faceEast = Math.abs(eye.xCoord - (double) (block.getX() + 1)) < Math.abs(eye.xCoord - (double) block.getX());

        float baseYaw = normYaw(RotationManager.lastYaw);
        float basePitch = RotationManager.lastPitch;
        int steps = (int) Math.round(1.0 / step);

        List<AimCandidate> candidates = new ArrayList<AimCandidate>();
        candidates.add(new AimCandidate(0.0, baseYaw, basePitch));

        for (int r = 0; r <= steps; ++r) {
            double v = clamp((double) r * step + randomDouble(-jitter, jitter), 0.0, 1.0);

            for (int c = 0; c <= steps; ++c) {
                double u = clamp((double) c * step + randomDouble(-jitter, jitter), 0.0, 1.0);

                if (underPlayer) {
                    float[] top = rotationsWrapped(eye,
                            (double) block.getX() + u,
                            (double) block.getY() + 1.0 - inset,
                            (double) block.getZ() + v);
                    candidates.add(new AimCandidate(aimCost(baseYaw, basePitch, top[0], top[1]), top[0], top[1]));
                }

                float[] sideZ = rotationsWrapped(eye,
                        (double) block.getX() + u,
                        (double) block.getY() + v,
                        faceSouth ? (double) block.getZ() + 1.0 - inset : (double) block.getZ() + inset);
                candidates.add(new AimCandidate(aimCost(baseYaw, basePitch, sideZ[0], sideZ[1]), sideZ[0], sideZ[1]));

                float[] sideX = rotationsWrapped(eye,
                        faceEast ? (double) block.getX() + 1.0 - inset : (double) block.getX() + inset,
                        (double) block.getY() + v,
                        (double) block.getZ() + u);
                candidates.add(new AimCandidate(aimCost(baseYaw, basePitch, sideX[0], sideX[1]), sideX[0], sideX[1]));
            }
        }

        candidates.sort(new Comparator<AimCandidate>() {
            @Override
            public int compare(AimCandidate a, AimCandidate b) {
                return Double.compare(a.cost, b.cost);
            }
        });

        for (AimCandidate candidate : candidates) {
            float targetYaw = unwrapYaw(candidate.yaw, RotationManager.lastYaw);
            float targetPitch = candidate.pitch;

            MovingObjectPosition ray = PlayerUtils.rayTraceBlocks(reachDistance, targetYaw, targetPitch);
            if (ray == null || ray.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
                continue;
            }

            EnumFacing face = ray.sideHit;
            if (face == EnumFacing.DOWN) {
                continue;
            }
            if (face == EnumFacing.UP && !underPlayer) {
                continue;
            }
            if (!BlockUtils.samePos(ray.getBlockPos(), block)) {
                continue;
            }
            if (!BlockUtils.canPlace(ray, held)) {
                continue;
            }

            return new Aim(ray.hitVec, face, ray.getBlockPos(), targetYaw, targetPitch);
        }

        return null;
    }

    private Vec3 simulateFuturePosition(Vec3 start) {
        double x = start.xCoord;
        double y = start.yCoord;
        double z = start.zCoord;
        double motionX = mc.thePlayer.motionX;
        double motionY = mc.thePlayer.motionY;
        double motionZ = mc.thePlayer.motionZ;

        for (int tick = 0; tick < 20; ++tick) {
            motionY = (motionY - 0.08) * 0.98;
            x += motionX;
            y += motionY;
            z += motionZ;
            motionX *= 0.91;
            motionZ *= 0.91;

            if (y < start.yCoord - 2.0) {
                break;
            }
            if (landedAt(x, y, z)) {
                break;
            }
        }

        return new Vec3(x, y, z);
    }

    private static boolean landedAt(double x, double y, double z) {
        if (y < 0.0) {
            return true;
        }
        Block block = BlockUtils.getBlock(new BlockPos(x, y - 0.001, z));
        return block.getMaterial().isSolid();
    }

    private static boolean isBlockUnderPlayer(BlockPos block, Vec3 pos) {
        if (block.getY() >= MathHelper.floor_double(pos.yCoord)) {
            return false;
        }
        for (double[] corner : CORNERS) {
            int x = MathHelper.floor_double(pos.xCoord + corner[0]);
            int z = MathHelper.floor_double(pos.zCoord + corner[1]);
            if (block.getX() == x && block.getZ() == z) {
                return true;
            }
        }
        return false;
    }

    private static double distanceToAabb(Vec3 pos, BlockPos block) {
        double minX = block.getX(), maxX = block.getX() + 1.0;
        double minY = block.getY(), maxY = block.getY() + 1.0;
        double minZ = block.getZ(), maxZ = block.getZ() + 1.0;
        double x = clamp(pos.xCoord, minX, maxX);
        double y = clamp(pos.yCoord, minY, maxY);
        double z = clamp(pos.zCoord, minZ, maxZ);
        double dx = pos.xCoord - x;
        double dy = pos.yCoord - y;
        double dz = pos.zCoord - z;
        return dx * dx + dy * dy + dz * dz;
    }

    private boolean sameHit(MovingObjectPosition hit) {
        if (this.targetHitBlock == null || this.targetSide == null || this.targetHitVec == null) {
            return false;
        }
        if (!BlockUtils.samePos(hit.getBlockPos(), this.targetHitBlock) || hit.sideHit != this.targetSide) {
            return false;
        }
        double dx = hit.hitVec.xCoord - this.targetHitVec.xCoord;
        double dy = hit.hitVec.yCoord - this.targetHitVec.yCoord;
        double dz = hit.hitVec.zCoord - this.targetHitVec.zCoord;
        return dx * dx + dy * dy + dz * dz < 1.0E-9;
    }

    private void equipPlannedSlot() {
        int current = PlayerUtils.currentSlot();
        if (this.plannedSlot != -1 && this.plannedSlot != current) {
            PlayerUtils.setSlot(this.plannedSlot, true);
            this.slotWasSwapped = true;
        }
    }

    private static int pickBlockSlot() {
        int best = -1;
        int bestScore = Integer.MIN_VALUE;

        for (int slot = 8; slot >= 0; --slot) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || stack.stackSize == 0) {
                continue;
            }

            Integer score = BLOCK_SCORE.get(ItemUtils.name(stack));
            if (score == null) {
                continue;
            }

            if (score > bestScore) {
                bestScore = score;
                best = slot;
            }
        }
        return best;
    }

    private float[] smoothed(float targetYaw, float targetPitch, boolean snapback, float serverYaw, float serverPitch) {
        float currentYaw = serverYaw;
        float currentPitch = serverPitch;

        float deltaYaw = targetYaw - currentYaw;
        float deltaPitch = targetPitch - currentPitch;

        if (Math.abs(deltaYaw) < 0.1f) {
            currentYaw = targetYaw;
        }
        if (Math.abs(deltaPitch) < 0.1f) {
            currentPitch = targetPitch;
        }
        if (currentYaw == targetYaw && currentPitch == targetPitch) {
            return new float[]{currentYaw, currentPitch};
        }

        float maxStep = (float) (snapback ? snapbackSpeed.getInput() : speed.getInput());
        float random = 20.0f;
        if (random > 0.0f) {
            float factor = 1.0f - (float) randomDouble(0.0, (double) random / 100.0);
            maxStep *= factor;
        }

        float totalDelta = Math.abs(deltaYaw) + Math.abs(deltaPitch);
        if (totalDelta <= maxStep) {
            currentYaw = targetYaw;
            currentPitch = targetPitch;
        } else {
            float scale = maxStep / totalDelta;
            currentYaw += deltaYaw * scale;
            currentPitch += deltaPitch * scale;
        }

        return new float[]{currentYaw, currentPitch};
    }

    private static boolean canPlaceThrough(Block block) {
        return block == Blocks.air || block == Blocks.fire || block instanceof BlockLiquid;
    }

    private static double aimCost(float baseYaw, float basePitch, float yaw, float pitch) {
        return Math.abs((double) wrapYawDelta(baseYaw, yaw)) + Math.abs((double) (pitch - basePitch));
    }

    private static float[] rotationsWrapped(Vec3 eye, double x, double y, double z) {
        double dx = x - eye.xCoord;
        double dy = y - eye.yCoord;
        double dz = z - eye.zCoord;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        yaw = normYaw(yaw);
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    private static float normYaw(float yaw) {
        yaw = ((yaw % 360.0f) + 360.0f) % 360.0f;
        return yaw > 180.0f ? yaw - 360.0f : yaw;
    }

    private static float wrapYawDelta(float base, float target) {
        float delta = target - base;
        while (delta <= -180.0f) {
            delta += 360.0f;
        }
        while (delta > 180.0f) {
            delta -= 360.0f;
        }
        return delta;
    }

    private static float unwrapYaw(float yaw, float previousYaw) {
        return previousYaw + ((((yaw - previousYaw + 180.0f) % 360.0f) + 360.0f) % 360.0f - 180.0f);
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : (value > max ? max : value);
    }

    private static double randomDouble(double min, double max) {
        return min + Math.random() * (max - min);
    }
}
