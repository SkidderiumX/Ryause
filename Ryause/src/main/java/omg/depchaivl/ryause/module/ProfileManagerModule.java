package omg.depchaivl.ryause.module;

import omg.depchaivl.ryause.client.Chat;
import omg.depchaivl.ryause.client.ClientConfig;
import omg.depchaivl.ryause.client.ProfileRepo;
import omg.depchaivl.ryause.client.Profiles;
import omg.depchaivl.ryause.gui.OnlineProfilesScreen;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.util.TimerUtils;

import java.awt.Desktop;
import java.io.File;

public class ProfileManagerModule extends Module {
    private final TimerUtils pressTimer = new TimerUtils();
    public static ButtonSetting createProfile, loadProfiles, browseOnline, browseCommunity, openFolder, removeDefault;

    public ProfileManagerModule(Category category, int key) {
        super(Profiles.MANAGER_NAME, category, key);
    }

    @Override
    public void link() {
        createProfile = (ButtonSetting) ModuleManager.setting(this, "Create profile");
        loadProfiles = (ButtonSetting) ModuleManager.setting(this, "Load profiles");
        browseOnline = (ButtonSetting) ModuleManager.setting(this, "Browse online");
        browseCommunity = (ButtonSetting) ModuleManager.setting(this, "Browse user profiles");
        openFolder = (ButtonSetting) ModuleManager.setting(this, "Open folder");
        removeDefault = (ButtonSetting) ModuleManager.setting(this, "Remove default profile");
    }

    private boolean cooldown() {
        if (this.pressTimer.within(500L)) {
            Chat.print("&cYou are on cooldown.");
            return false;
        }
        this.pressTimer.reset();
        return true;
    }

    @Override
    public void guiButtonToggled(ButtonSetting b) {
        if (b == createProfile) {
            if (this.cooldown()) {
                String name = Profiles.freeName();
                if (name.isEmpty()) {
                    Chat.print("&cCannot override existing profile!");
                } else if (Profiles.create(name)) {
                    Chat.print("&7Created profile: &b" + name);
                } else {
                    Chat.print("&cError creating profile: &b" + name);
                }
            }
        } else if (b == loadProfiles) {
            if (this.cooldown()) {
                Profiles.loadAll();
                if (Profiles.profiles.isEmpty()) {
                    Chat.print("&7No profiles found.");
                } else {
                    int n = Profiles.profiles.size();
                    Chat.print("&7Loaded &b" + n + " &7profile" + (n == 1 ? "." : "s."));
                }
            }
        } else if (b == browseOnline) {
            if (this.cooldown()) {
                ProfileRepo.openOfficial();
                mc.addScheduledTask(() -> mc.displayGuiScreen(new OnlineProfilesScreen()));
            }
        } else if (b == browseCommunity) {
            if (this.cooldown()) {
                ProfileRepo.openCommunity();
                mc.addScheduledTask(() -> mc.displayGuiScreen(new OnlineProfilesScreen()));
            }
        } else if (b == openFolder) {
            File file = new File(ClientConfig.DIR, "profiles");
            try {
                Desktop.getDesktop().open(file);
            } catch (Exception exception) {
                file.mkdirs();
                Chat.print("&cError locating profiles folder, recreated.");
            }
        } else if (b == removeDefault) {
            if (ClientConfig.defaultProfile == null) {
                Chat.print("&7No default profile set.");
            } else {
                Chat.print("&7Removed default profile: &b" + ClientConfig.defaultProfile);
                ClientConfig.defaultProfile = null;
                ClientConfig.save();
            }
        }
    }
}
