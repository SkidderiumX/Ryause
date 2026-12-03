package me.ksyz.accountmanager;

import me.ksyz.accountmanager.auth.Account;
import me.ksyz.accountmanager.auth.SessionManager;
import me.ksyz.accountmanager.gui.GuiAccountManager;
import me.ksyz.accountmanager.utils.BanHelper;
import me.ksyz.accountmanager.utils.TextFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.Session;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.apache.commons.lang3.StringUtils;

import java.lang.reflect.Field;

public class Events {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final int ACCOUNTS_BUTTON_ID = 16900;
    private static GuiDisconnected lastBanParseScreen = null;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            SessionManager.captureLaunchSession();
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || mc.currentScreen == null) {
            return;
        }
        if (mc.currentScreen instanceof GuiSelectWorld || mc.currentScreen instanceof GuiMultiplayer) {
            Session session = SessionManager.get();
            if (session == null) {
                return;
            }
            String text = TextFormatting.translate(String.format("&7Username: &3%s&r", session.getUsername()));
            GlStateManager.disableLighting();
            mc.currentScreen.drawString(mc.fontRendererObj, text, 3, 3, -1);
            GlStateManager.enableLighting();
        }
    }

    @SubscribeEvent
    public void initGuiEvent(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof GuiSelectWorld || event.gui instanceof GuiMultiplayer) {
            event.buttonList.add(new GuiButton(ACCOUNTS_BUTTON_ID, event.gui.width - 106, 6, 100, 20, "Accounts"));
        }
        if (event.gui instanceof GuiDisconnected) {
            handleDisconnectScreen((GuiDisconnected) event.gui);
        }
    }

    @SubscribeEvent
    public void onDrawScreen(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!(event.gui instanceof GuiDisconnected)) {
            lastBanParseScreen = null;
            return;
        }

        GuiDisconnected screen = (GuiDisconnected) event.gui;
        if (screen == lastBanParseScreen) {
            return;
        }

        lastBanParseScreen = screen;
        handleDisconnectScreen(screen);
    }

    private static void handleDisconnectScreen(GuiDisconnected screen) {
        try {
            Field messageField = ReflectionHelper.findField(
                    GuiDisconnected.class,
                    "message",
                    "field_146304_f"
            );
            IChatComponent messageComponent = (IChatComponent) messageField.get(screen);
            if (messageComponent == null) {
                return;
            }

            // Match ksyz AccountManager: formatted text first
            Long unbanTime = BanHelper.parseDisconnectMessage(messageComponent.getFormattedText());
            if (unbanTime == null) {
                unbanTime = BanHelper.parseDisconnectMessage(messageComponent.getUnformattedText());
            }
            if (unbanTime == null) {
                return;
            }

            applyBanToCurrentAccount(unbanTime);
        } catch (Exception e) {
            System.err.println("[AccountManager] Failed to parse ban message: " + e.getMessage());
        }
    }

    private static void applyBanToCurrentAccount(long unbanTime) {
        String username = getCurrentUsername();
        if (StringUtils.isBlank(username)) {
            return;
        }

        AccountManager.load();
        boolean matched = false;
        for (Account account : AccountManager.accounts) {
            if (!username.equals(account.getUsername())) {
                continue;
            }
            account.setUnban(unbanTime);
            matched = true;
        }

        if (matched) {
            AccountManager.save();
        }
    }

    private static String getCurrentUsername() {
        Session session = SessionManager.get();
        if (session != null && StringUtils.isNotBlank(session.getUsername())) {
            return session.getUsername();
        }
        return mc.getSession() != null ? mc.getSession().getUsername() : null;
    }

    @SubscribeEvent
    public void onClick(GuiScreenEvent.ActionPerformedEvent event) {
        if ((event.gui instanceof GuiSelectWorld || event.gui instanceof GuiMultiplayer)
                && event.button.id == ACCOUNTS_BUTTON_ID) {
            event.setCanceled(true);
            mc.displayGuiScreen(new GuiAccountManager(event.gui));
        }
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        ServerData serverData = mc.getCurrentServerData();
        if (serverData == null) {
            return;
        }

        String serverIP = serverData.serverIP;
        if (!serverIP.endsWith("hypixel.net") && !serverIP.endsWith("hypixel.io")) {
            return;
        }

        String username = getCurrentUsername();
        if (StringUtils.isBlank(username)) {
            return;
        }

        AccountManager.load();
        for (Account account : AccountManager.accounts) {
            if (!username.equals(account.getUsername())) {
                continue;
            }
            account.setUnban(0L);
        }
        AccountManager.save();
    }
}
