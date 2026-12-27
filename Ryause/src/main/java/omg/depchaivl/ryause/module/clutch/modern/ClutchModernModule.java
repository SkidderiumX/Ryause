package omg.depchaivl.ryause.module.clutch.modern;

import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.ModuleManager;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.SliderSetting;
import omg.depchaivl.ryause.util.BlockUtils;
import omg.depchaivl.ryause.util.ItemUtils;
import omg.depchaivl.ryause.util.PlayerUtils;
import omg.depchaivl.ryause.util.RotationUtils;
import omg.depchaivl.ryause.util.TimerUtils;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.Vec3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Native port of Breeze's {@code ModuleAutoClutch} ({@code rip.breeze.client.module.movement}).
 *
 * <p>Breeze's source drives everything from its {@code MotionEvent}: it saves the hotbar slot, looks for a solid
 * block near the player, aims at the face where a clutch block can go, and right-clicks that face. Ryause asks the
 * active rotation provider for its rotation through {@link #getRotations(float, float)} before the motion packet is
 * sent, so the same work is done there. {@link #onPreUpdate()} only keeps the slot bookkeeping alive for the ticks
 * where no rotation is requested.
 *
 * <p>{@code BlockTarget} is Breeze's own utility and was not included with the deobfuscated module. The helper at
 * the bottom of this file reconstructs the calls the module makes ({@code findBlocksAround}, {@code isValid},
 * {@code getX/Y/Z}, {@code getYOffset()}); it returns replaceable positions around the player, highest first, which
 * is what the original scoring loop expects from its {@code yOffset < -2.0} break.
 */
public class ClutchModernModule extends Module {
    /** Breeze's slot-restore delay, in milliseconds. */
    private static final long RESTORE_DELAY_MS = 100L;
    /** Breeze uses a fixed 4.5 block ray for the placement check, independent of the Reach setting. */
    private static final double PLACE_REACH = 4.5;

    public static ClutchModernModule instance;
    public static SliderSetting reach;
    public static ButtonSetting look, safeWalk;

    private final TimerUtils timer = new TimerUtils();

    private BlockTarget currentTarget;
    private BlockPos startPos;
    private BlockPos targetPos;
    private int previousSlot = -1;
    private boolean slotSwapped;

    public ClutchModernModule(int key) {
        super("Clutch (Modern)", Category.player, key);
        instance = this;
    }

    @Override
    public void link() {
        reach = (SliderSetting) ModuleManager.setting(this, "Reach");
        look = (ButtonSetting) ModuleManager.setting(this, "Look");
        safeWalk = (ButtonSetting) ModuleManager.setting(this, "SafeWalk");
    }

    @Override
    public void onEnable() {
        this.reset();
        this.timer.clear();
    }

    @Override
    public void onDisable() {
        this.forceRestoreSlot();
        this.reset();
    }

    @Override
    public void onPreUpdate() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        if (!canClutch()) {
            this.restoreSlotWhenDue();
        }
    }

    @Override
    public float[] getRotations(float yaw, float pitch) {
        if (mc.thePlayer == null || mc.theWorld == null || !canClutch()) {
            this.restoreSlotWhenDue();
            return null;
        }

        BlockTarget[] targets = BlockTarget.findBlocksAround(mc.thePlayer, 20, 0.5);

        // Breeze's guard: when the next target is valid it stops aiming and gives the slot back. The original loop
        // deliberately looks at targets[1..] because targets[0] is the block the player is already over.
        boolean blockValid = false;
        for (int i = 1; i < targets.length; ++i) {
            BlockTarget target = targets[i];
            if (blockValid) {
                this.restoreSlotWhenDue();
                return null;
            }
            blockValid = target.isValid();
        }

        if (!this.calculateClutchPosition(targets)) {
            this.restoreSlotWhenDue();
            return null;
        }

        int blockSlot = findBlockSlot();
        if (blockSlot != -1 && PlayerUtils.currentSlot() != blockSlot) {
            if (!this.slotSwapped) {
                this.previousSlot = PlayerUtils.currentSlot();
                this.slotSwapped = true;
            }
            PlayerUtils.setSlot(blockSlot, true);
            this.timer.reset();
        }

        if (blockSlot == -1 && this.timer.passed(RESTORE_DELAY_MS)) {
            this.forceRestoreSlot();
            return null;
        }

        ItemStack held = mc.thePlayer.getHeldItem();
        // Breeze refuses to clutch while a sword is in hand so it cannot accidentally attack.
        if (held != null && held.getItem() instanceof ItemSword) {
            return null;
        }

        int diffX = this.targetPos.getX() - this.startPos.getX();
        int diffZ = this.targetPos.getZ() - this.startPos.getZ();
        Vec3i directionVec = new Vec3i(
                Math.abs(diffX) >= Math.abs(diffZ) ? -Integer.signum(diffX) : 0,
                0,
                Math.abs(diffZ) > Math.abs(diffX) ? -Integer.signum(diffZ) : 0);

        EnumFacing placementFacing = null;
        for (EnumFacing facing : EnumFacing.values()) {
            if (facing.getDirectionVec().equals(directionVec)) {
                placementFacing = facing;
                break;
            }
        }
        if (placementFacing == null) {
            return null;
        }

        Vec3 halfVec = new Vec3(0.5 * directionVec.getX(), 0.5 * directionVec.getY(), 0.5 * directionVec.getZ());
        Vec3 hitVec = new Vec3(this.targetPos.getX(), this.targetPos.getY(), this.targetPos.getZ())
                .addVector(0.5, 0.5, 0.5)
                .add(halfVec);

        float[] rotations = this.rotationsTo(hitVec);
        // Breeze re-runs the entity variant when the first rotation is less than 45 degrees away. Both helpers
        // resolve to the same eye-to-point rotation, so keep the branch for parity.
        if (rotations[0] - yaw < 45.0f) {
            rotations = this.rotationsToEntity(hitVec);
        }

        float[] smoothed = this.smooth(rotations, yaw, pitch);
        if (look.isToggled()) {
            mc.thePlayer.rotationYaw = smoothed[0];
            mc.thePlayer.rotationPitch = smoothed[1];
        }

        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        Vec3 lookVec = RotationUtils.getVectorForRotation(smoothed[0], smoothed[1]);
        Vec3 endPos = eyes.addVector(lookVec.xCoord * PLACE_REACH, lookVec.yCoord * PLACE_REACH, lookVec.zCoord * PLACE_REACH);
        MovingObjectPosition mop = mc.theWorld.rayTraceBlocks(eyes, endPos);

        if (mop != null && BlockUtils.samePos(mop.getBlockPos(), this.targetPos) && mop.sideHit == placementFacing) {
            ItemStack itemStack = mc.thePlayer.getHeldItem();
            if (itemStack != null && mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld,
                    itemStack, this.targetPos, placementFacing, hitVec)) {
                mc.thePlayer.swingItem();
            }
        }

        return smoothed;
    }

    /** Breeze's {@code calculateClutchPosition}: score solid anchors around the closest targets. */
    private boolean calculateClutchPosition(BlockTarget[] targets) {
        BlockPos bestPos = null;
        BlockPos bestStartPos = null;
        BlockTarget bestTarget = null;
        double minDistance = 0.0;

        for (BlockTarget target : targets) {
            if (target.getYOffset() < -2.0) {
                break;
            }

            BlockPos searchCenter = new BlockPos(target.getX(), target.getY() - 1.25, target.getZ());

            for (int x = -3; x <= 3; ++x) {
                for (int z = -3; z <= 3; ++z) {
                    BlockPos checkPos = searchCenter.add(x, 0, z);
                    if (!isBlockSolid(checkPos)) {
                        continue;
                    }

                    double distSq = distanceSq(searchCenter, checkPos);
                    float[] aim = this.rotationsTo(new Vec3(checkPos.getX() + 0.5, checkPos.getY() + 0.5, checkPos.getZ() + 0.5));
                    double yawDiff = Math.abs(Math.abs(aim[0]) - Math.abs(mc.thePlayer.rotationYaw));
                    if (yawDiff > 100.0) {
                        continue;
                    }

                    double weightedDist = distSq * Math.sqrt(Math.abs(target.getYOffset()));
                    if (bestPos == null || weightedDist < minDistance) {
                        bestPos = checkPos;
                        bestStartPos = searchCenter;
                        minDistance = weightedDist;
                        bestTarget = target;
                    }
                }
            }
        }

        if (bestPos != null) {
            if (bestStartPos.equals(bestPos)) {
                return false;
            }
            this.startPos = bestStartPos;
            this.targetPos = bestPos;
            this.currentTarget = bestTarget;
            return true;
        }
        return false;
    }

    /** Breeze's rotation speed: {@code (Reach / 10)^1.5 * 180} degrees per tick. */
    private float rotationSpeed() {
        return (float) (Math.pow(reach.getInput() / 10.0, 1.5) * 180.0);
    }

    private float[] smooth(float[] target, float currentYaw, float currentPitch) {
        float speed = this.rotationSpeed();
        float deltaYaw = MathHelper.wrapAngleTo180_float(target[0] - currentYaw);
        float deltaPitch = target[1] - currentPitch;

        float yaw = currentYaw + MathHelper.clamp_float(deltaYaw, -speed, speed);
        float pitch = MathHelper.clamp_float(currentPitch + MathHelper.clamp_float(deltaPitch, -speed, speed), -90.0f, 90.0f);
        return new float[]{yaw, pitch};
    }

    private float[] rotationsTo(Vec3 vec) {
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        double dx = vec.xCoord - eyes.xCoord;
        double dy = vec.yCoord - eyes.yCoord;
        double dz = vec.zCoord - eyes.zCoord;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        yaw = ((yaw % 360.0f) + 360.0f) % 360.0f;
        if (yaw > 180.0f) {
            yaw -= 360.0f;
        }
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, MathHelper.clamp_float(pitch, -90.0f, 90.0f)};
    }

    private float[] rotationsToEntity(Vec3 vec) {
        return this.rotationsTo(vec);
    }

    /** Breeze checks creative, water/lava, the fall speed, ground and Fly before doing anything. */
    private static boolean canClutch() {
        if (mc.thePlayer.capabilities.isCreativeMode || mc.thePlayer.isInWater() || mc.thePlayer.isInLava()) {
            return false;
        }
        if (!(mc.thePlayer.motionY < -2.0) || mc.thePlayer.onGround) {
            return false;
        }
        Module fly = ModuleManager.get("Fly");
        return fly == null || !fly.isEnabled();
    }

    private static int findBlockSlot() {
        int slot = -1;
        int most = 0;
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && ItemUtils.isScaffoldBlock(stack) && stack.stackSize > most) {
                most = stack.stackSize;
                slot = i;
            }
        }
        return slot;
    }

    private static boolean isBlockSolid(BlockPos pos) {
        return !BlockUtils.getBlock(pos).getMaterial().isReplaceable();
    }

    private static double distanceSq(BlockPos a, BlockPos b) {
        double dx = (double) a.getX() - (double) b.getX();
        double dy = (double) a.getY() - (double) b.getY();
        double dz = (double) a.getZ() - (double) b.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    private void restoreSlotWhenDue() {
        if (this.slotSwapped && this.timer.passed(RESTORE_DELAY_MS)) {
            this.forceRestoreSlot();
        }
    }

    private void forceRestoreSlot() {
        if (this.slotSwapped) {
            if (this.previousSlot != -1 && this.previousSlot != PlayerUtils.currentSlot()) {
                PlayerUtils.setSlot(this.previousSlot, true);
            }
            this.slotSwapped = false;
        }
        this.previousSlot = -1;
        this.startPos = null;
        this.targetPos = null;
        this.currentTarget = null;
    }

    private void reset() {
        this.startPos = null;
        this.targetPos = null;
        this.currentTarget = null;
        this.previousSlot = -1;
        this.slotSwapped = false;
    }

    /**
     * Reconstructed {@code rip.breeze.client.utils.BlockTarget}. Breeze's source only needs four members:
     * a position, the vertical offset used for scoring and the {@code isValid()} landing check.
     */
    private static final class BlockTarget {
        final BlockPos pos;
        final double yOffset;
        final double distanceSq;

        BlockTarget(BlockPos pos, double yOffset, double distanceSq) {
            this.pos = pos;
            this.yOffset = yOffset;
            this.distanceSq = distanceSq;
        }

        double getYOffset() {
            return this.yOffset;
        }

        int getX() {
            return this.pos.getX();
        }

        int getY() {
            return this.pos.getY();
        }

        int getZ() {
            return this.pos.getZ();
        }

        /** True when the player is already arriving on the solid block under this position. */
        boolean isValid() {
            if (isBlockSolid(this.pos) || !isBlockSolid(this.pos.down())) {
                return false;
            }
            int playerX = MathHelper.floor_double(mc.thePlayer.posX);
            int playerY = MathHelper.floor_double(mc.thePlayer.posY);
            int playerZ = MathHelper.floor_double(mc.thePlayer.posZ);
            return this.pos.getX() == playerX
                    && this.pos.getY() == playerY
                    && this.pos.getZ() == playerZ
                    && (double) this.pos.getY() + 1.0 >= mc.thePlayer.posY - 0.5;
        }

        static BlockTarget[] findBlocksAround(EntityPlayer player, int radius, double step) {
            List<BlockTarget> targets = new ArrayList<BlockTarget>();
            int playerX = MathHelper.floor_double(player.posX);
            int playerY = MathHelper.floor_double(player.posY);
            int playerZ = MathHelper.floor_double(player.posZ);

            // Breeze passes 20, but a placement is only useful within its 4.5 block ray and the anchor search is
            // three blocks wide, so positions farther than eight blocks away can never be selected.
            int scanRadius = Math.min(radius, 8);
            double radiusSq = (double) scanRadius * (double) scanRadius;

            // Breeze's caller breaks once yOffset drops below -2, so only the layers around the feet matter.
            for (int y = playerY + 2; y >= playerY - 3; --y) {
                for (int x = playerX - scanRadius; x <= playerX + scanRadius; ++x) {
                    for (int z = playerZ - scanRadius; z <= playerZ + scanRadius; ++z) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (!BlockUtils.isReplaceable(pos)) {
                            continue;
                        }
                        double dx = (double) x + 0.5 - player.posX;
                        double dz = (double) z + 0.5 - player.posZ;
                        double distSq = dx * dx + dz * dz;
                        if (distSq > radiusSq) {
                            continue;
                        }
                        targets.add(new BlockTarget(pos, ((double) y + step) - player.posY, distSq));
                    }
                }
            }

            Collections.sort(targets, new Comparator<BlockTarget>() {
                @Override
                public int compare(BlockTarget a, BlockTarget b) {
                    int byHeight = Double.compare(b.yOffset, a.yOffset);
                    return byHeight != 0 ? byHeight : Double.compare(a.distanceSq, b.distanceSq);
                }
            });
            return targets.toArray(new BlockTarget[0]);
        }
    }
}
