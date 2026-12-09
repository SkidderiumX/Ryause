package omg.depchaivl.ryause.module.backtracktest;

import java.awt.Color;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.AxisAlignedBB;
import omg.depchaivl.ryause.util.Render3D;
import org.lwjgl.opengl.GL11;

public final class BacktrackEspRenderer {
    private BacktrackEspRenderer() {
    }

    public static void draw(AxisAlignedBB box, Color color) {
        GL11.glPushAttrib(1048575);
        GL11.glPushMatrix();
        try {
            GL11.glEnable(3042);
            GL11.glBlendFunc(770, 771);
            GL11.glDisable(3553);
            GL11.glDisable(2896);
            GL11.glLineWidth(1.5F);
            Render3D.filledBox(box, color.getRed() / 255.0F, color.getGreen() / 255.0F,
                    color.getBlue() / 255.0F, 0.35F);
            GL11.glColor4f(color.getRed() / 255.0F, color.getGreen() / 255.0F,
                    color.getBlue() / 255.0F, 1.0F);
            outline(box);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void outline(AxisAlignedBB box) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer renderer = tessellator.getWorldRenderer();
        renderer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);
        line(renderer, box.minX, box.minY, box.minZ, box.maxX, box.minY, box.minZ);
        line(renderer, box.maxX, box.minY, box.minZ, box.maxX, box.minY, box.maxZ);
        line(renderer, box.maxX, box.minY, box.maxZ, box.minX, box.minY, box.maxZ);
        line(renderer, box.minX, box.minY, box.maxZ, box.minX, box.minY, box.minZ);
        line(renderer, box.minX, box.maxY, box.minZ, box.maxX, box.maxY, box.minZ);
        line(renderer, box.maxX, box.maxY, box.minZ, box.maxX, box.maxY, box.maxZ);
        line(renderer, box.maxX, box.maxY, box.maxZ, box.minX, box.maxY, box.maxZ);
        line(renderer, box.minX, box.maxY, box.maxZ, box.minX, box.maxY, box.minZ);
        line(renderer, box.minX, box.minY, box.minZ, box.minX, box.maxY, box.minZ);
        line(renderer, box.maxX, box.minY, box.minZ, box.maxX, box.maxY, box.minZ);
        line(renderer, box.maxX, box.minY, box.maxZ, box.maxX, box.maxY, box.maxZ);
        line(renderer, box.minX, box.minY, box.maxZ, box.minX, box.maxY, box.maxZ);
        tessellator.draw();
    }

    private static void line(WorldRenderer renderer, double x1, double y1, double z1,
                             double x2, double y2, double z2) {
        renderer.pos(x1, y1, z1).endVertex();
        renderer.pos(x2, y2, z2).endVertex();
    }
}
