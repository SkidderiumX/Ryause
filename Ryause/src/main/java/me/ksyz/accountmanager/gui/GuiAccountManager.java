/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.gui.FontRenderer
 *  net.minecraft.client.gui.Gui
 *  net.minecraft.client.gui.GuiButton
 *  net.minecraft.client.gui.GuiMultiplayer
 *  net.minecraft.client.gui.GuiScreen
 *  net.minecraft.client.gui.GuiSlot
 *  org.apache.commons.lang3.StringUtils
 *  org.lwjgl.input.Keyboard
 */
package me.ksyz.accountmanager.gui;

import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import me.ksyz.accountmanager.AccountManager;
import me.ksyz.accountmanager.auth.Account;
import me.ksyz.accountmanager.auth.AccountType;
import me.ksyz.accountmanager.auth.CrackedAuth;
import me.ksyz.accountmanager.auth.AccountLogin;
import me.ksyz.accountmanager.auth.SessionManager;
import me.ksyz.accountmanager.gui.GuiAddAccount;
import me.ksyz.accountmanager.utils.BanHelper;
import me.ksyz.accountmanager.utils.Notification;
import me.ksyz.accountmanager.utils.TextFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import org.apache.commons.lang3.StringUtils;
import org.lwjgl.input.Keyboard;

public class GuiAccountManager
extends GuiScreen {
    protected final GuiScreen previousScreen;
    private GuiButton loginButton = null;
    private GuiButton deleteButton = null;
    private GuiButton cancelButton = null;
    private GuiButton restoreButton = null;
    private GuiAccountList guiAccountList = null;
    public static Notification notification = null;
    private int selectedAccount = -1;
    private ExecutorService executor = null;
    private CompletableFuture<Void> task = null;

    public GuiAccountManager(GuiScreen previousScreen) {
        this.previousScreen = previousScreen;
    }

    public GuiAccountManager(GuiScreen previousScreen, Notification notification) {
        this.previousScreen = previousScreen;
        GuiAccountManager.notification = notification;
    }

    public void initGui() {
        AccountManager.load();
        Keyboard.enableRepeatEvents((boolean)true);
        this.buttonList.clear();
        if (SessionManager.getLaunchSession() != null) {
            String launchName = SessionManager.getLaunchSession().getUsername();
            String label = "Restore: " + launchName;
            int restoreWidth = Math.min(220, this.fontRendererObj.getStringWidth(label) + 12);
            this.restoreButton = new GuiButton(
                    4,
                    this.width - restoreWidth - 6,
                    6,
                    restoreWidth,
                    20,
                    label
            );
            this.buttonList.add(this.restoreButton);
        } else {
            this.restoreButton = null;
        }
        this.loginButton = new GuiButton(0, this.width / 2 - 150 - 4, this.height - 52, 150, 20, "Login");
        this.buttonList.add(this.loginButton);
        this.buttonList.add(new GuiButton(1, this.width / 2 + 4, this.height - 52, 150, 20, "Add"));
        this.deleteButton = new GuiButton(2, this.width / 2 - 150 - 4, this.height - 28, 150, 20, "Delete");
        this.buttonList.add(this.deleteButton);
        this.cancelButton = new GuiButton(3, this.width / 2 + 4, this.height - 28, 150, 20, "Cancel");
        this.buttonList.add(this.cancelButton);
        this.guiAccountList = new GuiAccountList(this.mc, this.height - 64);
        this.guiAccountList.registerScrollButtons(11, 12);
        this.updateScreen();
    }

    public void onGuiClosed() {
        Keyboard.enableRepeatEvents((boolean)false);
        if (this.task != null && !this.task.isDone()) {
            this.task.cancel(true);
            this.executor.shutdownNow();
        }
    }

    public void updateScreen() {
        if (this.loginButton != null && this.deleteButton != null) {
            this.deleteButton.enabled = this.selectedAccount >= 0;
            this.loginButton.enabled = this.deleteButton.enabled;
            if (this.task != null && !this.task.isDone()) {
                this.loginButton.enabled = false;
            }
        }
        this.updateRestoreButtonState();
    }

    private void updateRestoreButtonState() {
        if (this.restoreButton == null) {
            return;
        }
        this.restoreButton.enabled = !SessionManager.isUsingLaunchSession()
                && (this.task == null || this.task.isDone());
    }

    public void drawScreen(int mouseX, int mouseY, float renderPartialTicks) {
        if (this.guiAccountList != null) {
            this.guiAccountList.drawScreen(mouseX, mouseY, renderPartialTicks);
        }
        super.drawScreen(mouseX, mouseY, renderPartialTicks);
        this.drawCenteredString(this.fontRendererObj, TextFormatting.translate(String.format("&rLumiere Account Manager &8(&7%s&8)&r", AccountManager.accounts.size())), this.width / 2, 20, -1);
        String text = TextFormatting.translate(String.format("&7Username: &3%s&r", SessionManager.get().getUsername()));
        this.mc.currentScreen.drawString(this.mc.fontRendererObj, text, 3, 3, -1);
        if (notification != null && !notification.isExpired()) {
            String notificationText = notification.getMessage();
            Gui.drawRect((int)(this.mc.currentScreen.width / 2 - this.mc.fontRendererObj.getStringWidth(notificationText) / 2 - 3), (int)4, (int)(this.mc.currentScreen.width / 2 + this.mc.fontRendererObj.getStringWidth(notificationText) / 2 + 3), (int)(7 + this.mc.fontRendererObj.FONT_HEIGHT + 2), (int)0x64000000);
            this.mc.currentScreen.drawCenteredString(this.mc.fontRendererObj, notification.getMessage(), this.mc.currentScreen.width / 2, 7, -1);
        }
    }

    public void handleMouseInput() throws IOException {
        if (this.guiAccountList != null) {
            this.guiAccountList.handleMouseInput();
        }
        super.handleMouseInput();
    }

    protected void keyTyped(char typedChar, int keyCode) {
        switch (keyCode) {
            case 200: {
                if (this.selectedAccount <= 0) break;
                --this.selectedAccount;
                if (!GuiAccountManager.isCtrlKeyDown()) break;
                Collections.swap(AccountManager.accounts, this.selectedAccount, this.selectedAccount + 1);
                AccountManager.save();
                break;
            }
            case 208: {
                if (this.selectedAccount >= AccountManager.accounts.size() - 1) break;
                ++this.selectedAccount;
                if (!GuiAccountManager.isCtrlKeyDown()) break;
                Collections.swap(AccountManager.accounts, this.selectedAccount, this.selectedAccount - 1);
                AccountManager.save();
                break;
            }
            case 28: {
                this.actionPerformed(this.loginButton);
                break;
            }
            case 211: {
                this.actionPerformed(this.deleteButton);
                break;
            }
            case 1: {
                this.actionPerformed(this.cancelButton);
            }
        }
        if (GuiAccountManager.isKeyComboCtrlC((int)keyCode) && this.selectedAccount >= 0) {
            GuiAccountManager.setClipboardString((String)AccountManager.accounts.get(this.selectedAccount).getUsername());
        }
    }

    protected void actionPerformed(GuiButton button) {
        if (button == null) {
            return;
        }
        if (button.enabled) {
            switch (button.id) {
                case 0: {
                    Account account;
                    String username;
                    if (this.task != null && !this.task.isDone()) break;
                    if (this.executor == null) {
                        this.executor = Executors.newSingleThreadExecutor();
                    }
                    String string = username = StringUtils.isBlank((CharSequence)(account = AccountManager.accounts.get(this.selectedAccount)).getUsername()) ? "???" : account.getUsername();
                    if (account.getType() == AccountType.CRACKED) {
                        boolean loginSuccess = CrackedAuth.login(account.getUsername());
                        notification = loginSuccess ? new Notification(TextFormatting.translate(String.format("&aSuccessful login! (%s)&r", account.getUsername())), 5000L) : new Notification(TextFormatting.translate(String.format("&cFailed to log in! (%s)&r", account.getUsername())), 5000L);
                        this.updateScreen();
                        return;
                    }
                    notification = new Notification(TextFormatting.translate(String.format("&7Fetching your Minecraft profile... (%s)&r", username)), -1L);
                    final Account loginAccount = account;
                    this.updateScreen();
                    this.task = AccountLogin.login(loginAccount, this.executor)
                            .whenComplete((ignored, error) -> this.mc.addScheduledTask(this::updateScreen));
                    break;
                }
                case 1: {
                    this.mc.displayGuiScreen((GuiScreen)new GuiAddAccount(this.previousScreen));
                    break;
                }
                case 2: {
                    if (this.selectedAccount <= -1 || this.selectedAccount >= AccountManager.accounts.size()) break;
                    AccountManager.accounts.remove(this.selectedAccount);
                    AccountManager.save();
                    this.selectedAccount = -1;
                    this.updateScreen();
                    break;
                }
                case 3: {
                    this.mc.displayGuiScreen(this.previousScreen);
                    break;
                }
                case 4: {
                    SessionManager.restoreLaunchSession();
                    notification = new Notification(
                            TextFormatting.translate(String.format(
                                    "&aRestored launch session (%s)&r",
                                    SessionManager.get().getUsername()
                            )),
                            5000L
                    );
                    this.updateScreen();
                    break;
                }
                default: {
                    this.guiAccountList.actionPerformed(button);
                }
            }
        }
    }

    class GuiAccountList
    extends GuiSlot {
        public GuiAccountList(Minecraft mc, int listBottom) {
            super(mc, GuiAccountManager.this.width, GuiAccountManager.this.height, 32, listBottom, 16);
        }

        protected int getSize() {
            return AccountManager.accounts.size();
        }

        protected boolean isSelected(int slotIndex) {
            return slotIndex == GuiAccountManager.this.selectedAccount;
        }

        protected int getScrollBarX() {
            return (this.width + this.getListWidth()) / 2 + 2;
        }

        public int getListWidth() {
            return 308;
        }

        protected int getContentHeight() {
            return AccountManager.accounts.size() * 16;
        }

        protected void elementClicked(int slotIndex, boolean isDoubleClick, int mouseX, int mouseY) {
            GuiAccountManager.this.selectedAccount = slotIndex;
            GuiAccountManager.this.updateScreen();
            if (isDoubleClick) {
                GuiAccountManager.this.actionPerformed(GuiAccountManager.this.loginButton);
            }
        }

        protected void drawBackground() {
            GuiAccountManager.this.drawDefaultBackground();
        }

        protected void drawSlot(int entryID, int x, int int_4, int k, int mouseXIn, int mouseYIn) {
            FontRenderer fr = GuiAccountManager.this.fontRendererObj;
            Account account = AccountManager.accounts.get(entryID);
            String username = account.getUsername();
            if (StringUtils.isBlank((CharSequence)username)) {
                username = "&7&l?";
            }
            if (SessionManager.get() != null) {
                if (account.getType() == AccountType.CRACKED && username.equals(SessionManager.get().getUsername())) {
                    username = String.format("&a&l%s", username);
                } else if (account.getType() != AccountType.CRACKED && account.getUsername().equals(SessionManager.get().getUsername())) {
                    username = String.format("&a&l%s", username);
                }
            }
            String accountTypeSuffix;
            switch (account.getType()) {
                case CRACKED:
                    accountTypeSuffix = " &7(Cracked)";
                    break;
                case COOKIE:
                    accountTypeSuffix = " &7(Cookie)";
                    break;
                case REFRESH:
                    accountTypeSuffix = " &7(Refresh)";
                    break;
                case TOKEN:
                    accountTypeSuffix = " &7(Token)";
                    break;
                default:
                    accountTypeSuffix = " &7(Premium)";
                    break;
            }
            String translatedUsername = TextFormatting.translate(String.format("&r%s", username));
            String translatedSuffix = TextFormatting.translate(accountTypeSuffix);
            GuiAccountManager.this.drawString(fr, translatedUsername, x + 2, int_4 + 2, -1);
            GuiAccountManager.this.drawString(fr, translatedSuffix, x + 2 + fr.getStringWidth(translatedUsername), int_4 + 2, -1);
            String unban = TextFormatting.translate(String.format("&r%s&r", BanHelper.formatBanStatus(account.getUnban())));
            GuiAccountManager.this.drawString(fr, unban, x + this.getListWidth() - 5 - fr.getStringWidth(unban), int_4 + 2, -1);
        }
    }
}
