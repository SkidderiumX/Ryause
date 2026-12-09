package omg.depchaivl.ryause.gui;

import omg.depchaivl.ryause.module.backtracktest.ColorSetting;
import omg.depchaivl.ryause.util.RenderUtils;
import org.lwjgl.opengl.GL11;

public class ColorComponent extends Component {
    private final ColorSetting setting;
    private final ModuleComponent parent;
    private float offset;
    private int dragging = -1;

    public ColorComponent(ColorSetting setting, ModuleComponent parent, float offset) {
        this.setting = setting;
        this.parent = parent;
        this.offset = offset;
    }

    public ColorSetting getSetting() {
        return this.setting;
    }

    @Override
    public float getHeight() {
        return 38.0f;
    }

    @Override
    public void setOffset(float offset) {
        this.offset = offset;
    }

    @Override
    public void mouseReleased(int x, int y, int button) {
        this.dragging = -1;
    }

    @Override
    public void onGuiClosed() {
        this.dragging = -1;
    }

    @Override
    public boolean mouseClicked(int x, int y, int button) {
        if (!this.parent.opened || button != 0) {
            return false;
        }
        CategoryComponent category = this.parent.categoryComponent;
        float top = category.getY() + this.offset + 11.0f;
        int channel = (int) ((y - top) / 8.0f);
        if (channel < 0 || channel > 2 || y < top) {
            return false;
        }
        this.dragging = channel;
        this.drag(x);
        return true;
    }

    @Override
    public void updatePosition(int mouseX, int mouseY) {
        if (this.dragging >= 0) {
            this.drag(mouseX);
        }
    }

    private void drag(int mouseX) {
        CategoryComponent category = this.parent.categoryComponent;
        float left = category.getX() + 4.0f;
        float width = category.getWidth() - 8.0f;
        double fraction = Math.max(0.0D, Math.min(1.0D, (mouseX - left) / width));
        this.setting.setChannel(this.dragging, (int) Math.round(fraction * 255.0D));
    }

    @Override
    public void render(int mouseX, int mouseY) {
        CategoryComponent category = this.parent.categoryComponent;
        GL11.glPushMatrix();
        GL11.glScaled(0.5, 0.5, 0.5);
        mc.fontRendererObj.drawStringWithShadow(
                this.setting.getName() + ": §b#" + this.setting.getDisplay(),
                (category.getX() + 4.0f) * 2.0f,
                (category.getY() + this.offset + 3.0f) * 2.0f, -1);
        GL11.glPopMatrix();
        float left = category.getX() + 4.0f;
        float right = category.getX() + category.getWidth() - 4.0f;
        float top = category.getY() + this.offset + 11.0f;
        for (int channel = 0; channel < 3; channel++) {
            float y = top + channel * 8.0f;
            RenderUtils.roundedRect(left, y, right, y + 5.0f, 4.0f, -12302777);
            float fill = left + (right - left) * (this.setting.getChannel(channel) / 255.0f);
            int color = channel == 0 ? 0xFFFF4040 : channel == 1 ? 0xFF40FF40 : 0xFF4040FF;
            RenderUtils.roundedRect(left, y, fill, y + 5.0f, 4.0f, color);
        }
    }
}
