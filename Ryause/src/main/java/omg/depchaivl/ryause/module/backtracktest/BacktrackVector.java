package omg.depchaivl.ryause.module.backtracktest;

import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

public class BacktrackVector {
    public static final BacktrackVector ZERO = new BacktrackVector(0, 0, 0);

    public double x;
    public double y;
    public double z;

    public BacktrackVector(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public BacktrackVector(Vec3 vec3) {
        this(vec3.xCoord, vec3.yCoord, vec3.zCoord);
    }

    public BacktrackVector(Entity entity) {
        this(entity.posX, entity.posY, entity.posZ);
    }

    public BacktrackVector(BlockPos blockPos) {
        this(blockPos.getX() + 0.5D, blockPos.getY() + 0.5D, blockPos.getZ() + 0.5D);
    }

    public boolean equals(BacktrackVector vector) {
        if (this == vector) {
            return true;
        }
        return this.x == vector.x && this.y == vector.y && this.z == vector.z;
    }

    public BacktrackVector offset(double x, double y, double z) {
        return new BacktrackVector(this.x + x, this.y + y, this.z + z);
    }

    public static BacktrackVector convert(BlockPos blockPos) {
        return blockPos == null ? null : new BacktrackVector(blockPos.getX(), blockPos.getY(), blockPos.getZ());
    }

    public double distanceTo(BacktrackVector vector) {
        double deltaX = this.x - vector.x;
        double deltaY = this.y - vector.y;
        double deltaZ = this.z - vector.z;
        return MathHelper.sqrt_double(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
    }

    public double distanceTo(Vec3 vector) {
        double deltaX = this.x - vector.xCoord;
        double deltaY = this.y - vector.yCoord;
        double deltaZ = this.z - vector.zCoord;
        return MathHelper.sqrt_double(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
    }

    public double distanceTo(Entity entity) {
        double deltaX = this.x - entity.posX;
        double deltaY = this.y - entity.posY;
        double deltaZ = this.z - entity.posZ;
        return MathHelper.sqrt_double(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
    }

    public double distanceToSq(BacktrackVector vector) {
        double deltaX = this.x - vector.x;
        double deltaY = this.y - vector.y;
        double deltaZ = this.z - vector.z;
        return deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
    }

    public double x() {
        return this.x;
    }

    public double y() {
        return this.y;
    }

    public double z() {
        return this.z;
    }

    public BacktrackVector add(BacktrackVector vector) {
        return this.add(vector.x(), vector.y(), vector.z());
    }

    public BacktrackVector add(double x, double y, double z) {
        return new BacktrackVector(this.x() + x, this.y() + y, this.z() + z);
    }

    public BacktrackVector subtract(BacktrackVector vector) {
        return this.add(new BacktrackVector(-vector.x(), -vector.y(), -vector.z()));
    }

    public double relative(EnumFacing.Axis axis) {
        switch (axis) {
            case X:
                return this.x();
            case Y:
                return this.y();
            case Z:
                return this.z();
            default:
                return 0.0D;
        }
    }

    public Vec3 toVec3() {
        return new Vec3(this.x, this.y, this.z);
    }

    @Override
    public String toString() {
        return "BacktrackVector{x=" + this.x + ", y=" + this.y + ", z=" + this.z + "}";
    }
}
