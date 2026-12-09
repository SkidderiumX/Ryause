package omg.depchaivl.ryause.module.backtracktest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.ModuleManager;
import omg.depchaivl.ryause.module.combat.AimAssistModule;
import java.util.function.Predicate;

public final class TargetCombatStatus {
    private boolean valid;
    private boolean reducing;
    private EntityPlayer target;
    private double distanceSquared;

    public EntityPlayer target() {
        return this.target;
    }

    public double distanceSquared() {
        return this.distanceSquared;
    }

    public void select(ClientContext context) {
        this.select(context, new Predicate<EntityPlayer>() {
            @Override
            public boolean test(EntityPlayer player) {
                return GameplayHelper.hostile(player);
            }
        });
    }

    public void select(ClientContext context, Predicate<EntityPlayer> hostile) {
        this.valid = false;
        if (!context.ready()) {
            this.target = null;
            return;
        }
        Vec3 eye = new Vec3(context.player().posX, context.player().posY + 1.62D, context.player().posZ);
        EntityPlayer chosen = null;
        MovingObjectPosition hit = context.minecraft().objectMouseOver;
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && hit.entityHit instanceof EntityOtherPlayerMP) {
            EntityPlayer player = (EntityPlayer) hit.entityHit;
            if (hostile.test(player) && !(0.0F >= player.getHealth())) {
                chosen = player;
            }
        }
        if (chosen == null) {
            Module aimAssist = ModuleManager.get("AimAssist");
            if (aimAssist instanceof AimAssistModule) {
                Entity aim = ((AimAssistModule) aimAssist).getTarget();
                if (aim instanceof EntityPlayer) {
                    chosen = (EntityPlayer) aim;
                }
            }
        }
        if (chosen != null) {
            this.target = chosen;
            this.distanceSquared = boxDistance(eye, chosen);
            return;
        }
        double best = 225.0D;
        for (EntityPlayer player : context.world().playerEntities) {
            if (player != context.player() && hostile.test(player)
                    && !(0.0F >= player.getHealth()) && !player.isPlayerSleeping()) {
                double distance = boxDistance(eye, player);
                if (!(distance > best)) {
                    float[] angle = RotationMath.angles(eye, new Vec3(player.posX, player.posY, player.posZ));
                    float yaw = RotationMath.wrap(angle[0] - context.player().rotationYaw);
                    float pitch = angle[1] - context.player().rotationPitch;
                    float metric = yaw * yaw;
                    metric += pitch;
                    metric += pitch;
                    if (!(metric > 4900.0F)) {
                        best = distance;
                        chosen = player;
                    }
                }
            }
        }
        this.target = chosen;
        if (chosen != null) {
            this.distanceSquared = best;
        }
    }

    private static double boxDistance(Vec3 eye, Entity entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox().expand(0.1D, 0.1D, 0.1D);
        double x = RotationMath.clamp(box.minX, box.maxX, eye.xCoord) - eye.xCoord;
        double y = RotationMath.clamp(box.minY, box.maxY, eye.yCoord) - eye.yCoord;
        double z = RotationMath.clamp(box.minZ, box.maxZ, eye.zCoord) - eye.zCoord;
        return z * z + (x * x + y * y);
    }

    public void clear() {
        this.valid = false;
        this.target = null;
        this.distanceSquared = 0.0D;
    }

    public void reset() {
        this.valid = false;
    }

    public void prepare(ClientContext context) {
        if (!this.valid) {
            MovingObjectPosition hit = context.minecraft().objectMouseOver;
            if (context.ready() && hit != null
                    && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) {
                this.sample(true,
                        new Vec3(context.player().posX, context.player().posY + 1.62D, context.player().posZ),
                        hit.hitVec,
                        context.player().motionX,
                        context.player().motionY,
                        context.player().motionZ,
                        context.player().rotationYaw,
                        context.player().moveForward,
                        context.player().moveStrafing,
                        context.player().onGround ? context.player().getAIMoveSpeed() : 0.026F);
            } else {
                this.sample(false, null, null, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F, 0.0F, 0.0F);
            }
        }
    }

    public void sample(boolean entityHit, Vec3 eye, Vec3 hit, double x, double y, double z,
                       float yaw, float forward, float sideways, float speed) {
        if (!this.valid) {
            this.reducing = true;
            if (entityHit) {
                double[] movement = RotationMath.movement(yaw, forward, sideways, speed);
                double normalX = x + movement[0];
                double normalY = y;
                double normalZ = movement[1] + z;
                double reducedX = x * 0.6D + movement[0];
                double reducedY = y;
                double reducedZ = movement[1] + 0.6D * z;
                double reducedDistance = squared(eye.xCoord + reducedX, eye.yCoord + reducedY,
                        reducedZ + eye.zCoord, hit);
                double normalDistance = squared(eye.xCoord + normalX, eye.yCoord + normalY,
                        normalZ + eye.zCoord, hit);
                this.reducing = normalDistance > reducedDistance;
            }
            this.valid = true;
        }
    }

    private static double squared(double x, double y, double z, Vec3 hit) {
        x -= hit.xCoord;
        y -= hit.yCoord;
        z -= hit.zCoord;
        return z * z + (x * x + y * y);
    }

    public SemanticEvent event(int type, boolean use) {
        if (!this.valid && !use) {
            throw new IllegalStateException("Attack status must be prepared before dispatch");
        }
        SemanticEvent event = new SemanticEvent(type);
        event.active = !use;
        event.reducing = this.reducing;
        return event;
    }

    public static Minecraft minecraft() {
        return Minecraft.getMinecraft();
    }
}
