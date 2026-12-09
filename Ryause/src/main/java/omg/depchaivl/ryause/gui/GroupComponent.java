package omg.depchaivl.ryause.gui;

import omg.depchaivl.ryause.module.backtracktest.GroupSetting;
import omg.depchaivl.ryause.util.Theme;
import org.lwjgl.opengl.GL11;

public class GroupComponent extends Component {
    private final GroupSetting group;
    private final ModuleComponent parent;
    private float offset;

    public GroupComponent(GroupSetting group, ModuleComponent parent, float offset) {
        this.group = group;
        this.parent = parent;
        this.offset = offset;
    }

    public GroupSetting getSetting() {
        return this.group;
    }

    @Override
    public float getHeight() {
        return 14.0f;
    }

    @Override
    public void setOffset(float offset) {
        this.offset = offset;
    }

    @Override
    public void render(int mouseX, int mouseY) {
        CategoryComponent category = this.parent.categoryComponent;
        GL11.glPushMatrix();
        GL11.glScaled(0.5, 0.5, 0.5);
        mc.fontRendererObj.drawString(this.group.getName(),
                (category.getX() + 4.0f) * 2.0f,
                (category.getY() + this.offset + 4.0f) * 2.0f,
                Theme.SKY.getRGB(0.0D), true);
        GL11.glPopMatrix();
    }
}
