package omg.depchaivl.ryause.module.backtracktest;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

public class AttackEntityEvent {
    public final EntityPlayer entityPlayer;
    public final Entity target;

    public AttackEntityEvent(EntityPlayer entityPlayer, Entity target) {
        this.entityPlayer = entityPlayer;
        this.target = target;
    }
}
