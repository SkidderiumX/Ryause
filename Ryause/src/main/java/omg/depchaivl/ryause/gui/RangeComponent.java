package omg.depchaivl.ryause.gui;

import omg.depchaivl.ryause.module.backtracktest.RangeSetting;
import omg.depchaivl.ryause.util.RenderUtils;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

public class RangeComponent extends Component {
    private final RangeSetting setting;
    private final ModuleComponent parent;
    private float offset;
    private int dragging = -1;

    public RangeComponent(RangeSetting setting, ModuleComponent parent, float offset) {
        this.setting = setting;
        this.parent = parent;
        this.offset = offset;
    }

    public RangeSetting getSetting() {
        return this.setting;
    }

    @Override
    public float getHeight() {
        return 17.0f;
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
        float top = category.getY() + this.offset;
        if (y <= top || y >= top + 16.0f) {
            return false;
        }
        float left = category.getX() + 4.0f;
        float width = category.getWidth() - 8.0f;
        float lowX = left + width * (float) this.fraction(this.setting.getMinimum());
        float highX = left + width * (float) this.fraction(this.setting.getMaximum());
        this.dragging = Math.abs(x - lowX) <= Math.abs(x - highX) ? 0 : 1;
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
        double value = this.setting.getMin() + fraction * (this.setting.getMax() - this.setting.getMin());
        if (this.dragging == 0) {
            this.setting.setMinimum(Math.min(value, this.setting.getMaximum()));
        } else {
            this.setting.setMaximum(Math.max(value, this.setting.getMinimum()));
        }
    }

    private double fraction(double value) {
        double span = this.setting.getMax() - this.setting.getMin();
        return span <= 0.0D ? 0.0D : Math.max(0.0D, Math.min(1.0D,
                (value - this.setting.getMin()) / span));
    }

    @Override
    public void render(int mouseX, int mouseY) {
        CategoryComponent category = this.parent.categoryComponent;
        float left = category.getX() + 4.0f;
        float top = category.getY() + this.offset + 11.0f;
        float right = category.getX() + category.getWidth() - 4.0f;
        RenderUtils.roundedRect(left, top, right, top + 4.0f, 4.0f, -12302777);
        float lowX = left + (right - left) * (float) this.fraction(this.setting.getMinimum());
        float highX = left + (right - left) * (float) this.fraction(this.setting.getMaximum());
        int color = Color.getHSBColor((float) (System.currentTimeMillis() % 11000L) / 11000.0f, 0.75f, 0.9f).getRGB();
        RenderUtils.roundedRect(lowX, top, highX, top + 4.0f, 4.0f, color);
        RenderUtils.rect(lowX - 1.0f, top - 2.0f, lowX + 1.0f, top + 6.0f, -1);
        RenderUtils.rect(highX - 1.0f, top - 2.0f, highX + 1.0f, top + 6.0f, -1);
        GL11.glPushMatrix();
        GL11.glScaled(0.5, 0.5, 0.5);
        mc.fontRendererObj.drawStringWithShadow(
                this.setting.getName() + ": §b" + this.setting.getDisplay(),
                (category.getX() + 4.0f) * 2.0f,
                (category.getY() + this.offset + 3.0f) * 2.0f, -1);
        GL11.glPopMatrix();
    }
}
