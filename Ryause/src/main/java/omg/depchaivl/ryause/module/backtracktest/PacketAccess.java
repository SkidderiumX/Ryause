package omg.depchaivl.ryause.module.backtracktest;

import java.lang.reflect.Field;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S19PacketEntityStatus;

public final class PacketAccess {
    private static final Field STATUS_ID =
            ReflectionHelper.findField(S19PacketEntityStatus.class, "entityId", "field_149164_a");
    private static final Field RELATIVE_ID =
            ReflectionHelper.findField(S14PacketEntity.class, "entityId", "field_149074_a");

    private PacketAccess() {
    }

    public static int statusId(S19PacketEntityStatus packet) {
        return integer(STATUS_ID, packet);
    }

    public static int relativeId(S14PacketEntity packet) {
        return integer(RELATIVE_ID, packet);
    }

    private static int integer(Field field, Object packet) {
        try {
            return field.getInt(packet);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
