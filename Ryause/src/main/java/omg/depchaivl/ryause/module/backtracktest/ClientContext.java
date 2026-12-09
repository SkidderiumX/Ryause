package omg.depchaivl.ryause.module.backtracktest;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;

public final class ClientContext {
    private final Minecraft minecraft;
    private BooleanSupplier guiEnabled = new BooleanSupplier() {
        @Override
        public boolean getAsBoolean() {
            return false;
        }
    };

    public ClientContext(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    public Minecraft minecraft() {
        return this.minecraft;
    }

    public EntityPlayerSP player() {
        return this.minecraft.thePlayer;
    }

    public WorldClient world() {
        return this.minecraft.theWorld;
    }

    public boolean ready() {
        return this.player() != null && this.world() != null;
    }

    public void setGuiEnabled(BooleanSupplier guiEnabled) {
        this.guiEnabled = guiEnabled;
    }

    public boolean inputReady() {
        return this.ready() && this.minecraft.inGameHasFocus
                && this.minecraft.currentScreen == null
                && !this.guiEnabled.getAsBoolean();
    }
}
