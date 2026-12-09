package omg.depchaivl.ryause.module.backtracktest;

import java.lang.reflect.Field;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec3;

public final strictfp class TimingAccess {
    private static final Field X = ReflectionHelper.findField(EntityOtherPlayerMP.class, "otherPlayerMPX", "field_71185_c");
    private static final Field Y = ReflectionHelper.findField(EntityOtherPlayerMP.class, "otherPlayerMPY", "field_71182_d");
    private static final Field Z = ReflectionHelper.findField(EntityOtherPlayerMP.class, "otherPlayerMPZ", "field_71183_e");
    private static final Field TICKS = ReflectionHelper.findField(EntityOtherPlayerMP.class,
            "otherPlayerMPPosRotationIncrements", "field_71184_b");
    private static final Field YAW = ReflectionHelper.findField(EntityOtherPlayerMP.class, "otherPlayerMPYaw", "field_71180_f");

    private TimingAccess() {
    }

    public static strictfp Vec3 position(Entity entity) {
        return new Vec3(entity.posX, entity.posY, entity.posZ);
    }

    public static strictfp Vec3 server(Entity entity) {
        if (!(entity instanceof EntityOtherPlayerMP)) {
            return position(entity);
        }
        try {
            return new Vec3(X.getDouble(entity), Y.getDouble(entity), Z.getDouble(entity));
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static strictfp int interpolationTicks(Entity entity) {
        if (!(entity instanceof EntityOtherPlayerMP)) {
            return 0;
        }
        try {
            return TICKS.getInt(entity);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static strictfp double serverYaw(Entity entity) {
        if (!(entity instanceof EntityOtherPlayerMP)) {
            return entity.rotationYaw;
        }
        try {
            return YAW.getDouble(entity);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static strictfp boolean facingPlayer(ClientContext context) {
        Vec3 self = position(context.player());
        for (EntityPlayer player : context.world().playerEntities) {
            if (player != context.player() && !(squared(self, position(player)) > 36.0D)) {
                float angle = RotationMath.wrap(RotationMath.angles(self, position(player))[0] - context.player().rotationYaw);
                if (!(RotationMath.abs(angle) > 90.0F)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static strictfp double squared(Vec3 first, Vec3 second) {
        double x = first.xCoord - second.xCoord;
        double y = first.yCoord - second.yCoord;
        double z = first.zCoord - second.zCoord;
        return z * z + (x * x + y * y);
    }
}
