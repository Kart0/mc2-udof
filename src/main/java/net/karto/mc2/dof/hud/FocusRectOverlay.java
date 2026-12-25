package net.karto.mc2.dof.hud;

import net.karto.mc2.dof.config.DofConfig;
import net.karto.mc2.dof.config.DofConfigManager;
import net.karto.mc2.dof.shader.DofShaderManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The corner marks that show the focus area on the HUD. */
public class FocusRectOverlay {

	public static void render(GuiGraphicsExtractor graphics) {
		DofConfig config = DofConfigManager.getConfig();
		if (!config.enabled || !config.showFocusRect || config.cursorFocus) return;

		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.gui.screen() != null) return;

		int screenW = graphics.guiWidth();
		int screenH = graphics.guiHeight();

		int rectW = (int) (screenW * DofShaderManager.RECT_HALF_W * DofShaderManager.RECT_DISPLAY_W);
		int rectH = (int) (screenH * DofShaderManager.RECT_HALF_H * DofShaderManager.RECT_DISPLAY_H);
		int cx = screenW / 2;
		int cy = screenH / 2;

		int x1 = cx - rectW / 2;
		int y1 = cy - rectH / 2;
		int x2 = cx + rectW / 2;
		int y2 = cy + rectH / 2;

		int color = DofShaderManager.isActive() ? 0xAAFF8800 : 0x66FFFFFF;
		int corner = 5;

		graphics.fill(x1, y1, x1 + corner, y1 + 1, color);
		graphics.fill(x1, y1, x1 + 1, y1 + corner, color);
		graphics.fill(x2 - corner, y1, x2, y1 + 1, color);
		graphics.fill(x2 - 1, y1, x2, y1 + corner, color);
		graphics.fill(x1, y2 - 1, x1 + corner, y2, color);
		graphics.fill(x1, y2 - corner, x1 + 1, y2, color);
		graphics.fill(x2 - corner, y2 - 1, x2, y2, color);
		graphics.fill(x2 - 1, y2 - corner, x2, y2, color);
	}
}
