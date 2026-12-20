package omg.depchaivl.ryause.module.scaffold;

/**
 * Implemented by MixinItemRenderer. Lets modules cancel the equipped-item
 * animation update/reset for one tick (used by Scaffold Test's spoofed item).
 */
public interface IMixinItemRenderer {
    void setCancelUpdate(boolean cancel);

    void setCancelReset(boolean reset);
}
