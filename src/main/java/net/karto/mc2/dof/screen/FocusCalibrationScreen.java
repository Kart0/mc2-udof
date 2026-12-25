package net.karto.mc2.dof.screen;

import net.karto.mc2.dof.config.DofConfig;
import net.karto.mc2.dof.config.DofConfigManager;
import net.karto.mc2.dof.shader.DofShaderManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
//? >=1.21.11 {
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?} else {
//import com.mojang.blaze3d.platform.InputConstants;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public class FocusCalibrationScreen extends Screen {

    private final Screen parent;
    private DofConfig config;

    private boolean draggingWidth  = false;
    private boolean draggingHeight = false;
    private boolean hasChanges     = false;

    private static final int SLIDER_H       = 14;
    private static final int SLIDER_PADDING = 40;
    private static final int HANDLE_W       = 10;
    private static final int LABEL_GAP      = 16;

    private static final float DEFAULT_WIDTH  = 0.4f;
    private static final float DEFAULT_HEIGHT = 0.2f;

    private Button resetButton;

    public FocusCalibrationScreen(Screen parent) {
        super(Component.literal("Focus Calibration"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        config = DofConfigManager.getConfig();

        hasChanges = Math.abs(config.focusWidth - DEFAULT_WIDTH) > 0.001f
                || Math.abs(config.focusHeight - DEFAULT_HEIGHT) > 0.001f;

        // ── Reset button — esquina superior izquierda ─────────────────────
        resetButton = Button.builder(
                Component.literal("↺"),
                btn -> {
                    config.focusWidth  = DEFAULT_WIDTH;
                    config.focusHeight = DEFAULT_HEIGHT;
                    DofShaderManager.RECT_HALF_W = DEFAULT_WIDTH;
                    DofShaderManager.RECT_HALF_H = DEFAULT_HEIGHT;
                    hasChanges = false;
                    Widgets.show(resetButton, false);
                }
        ).bounds(8, 8, 20, 20).build();
        Widgets.show(resetButton, hasChanges);
        this.addRenderableWidget(resetButton);

        // ── Focus mode toggle — esquina inferior derecha ──────────────────
        Button focusModeBtn = Button.builder(
        getFocusModeLabel(),
                btn -> {
                    config.cursorFocus = !config.cursorFocus;
                    btn.setMessage(getFocusModeLabel());
                    DofConfigManager.saveConfig();
                }
        ).bounds(width - 128, height - 24, 120, 20).build();
        this.addRenderableWidget(focusModeBtn);
    }

    private Component getFocusModeLabel() {
        return Component.translatable(config.cursorFocus
                ? "config.mc2_dof.focus_mode.cursor"
                : "config.mc2_dof.focus_mode.area");
    }

    // ── Slider ANCHO ──────────────────────────────────────────────────────

    private int widthSliderX()   { return SLIDER_PADDING + HANDLE_W / 2; }
    private int widthSliderY()   { return SLIDER_PADDING + LABEL_GAP; }
    private int widthSliderLen() { return width - SLIDER_PADDING * 2 - HANDLE_W; }

    private float widthToHandle(float v) {
        return (v - 0.05f) / 0.95f * widthSliderLen();
    }
    private float handleToWidth(float px) {
        return Math.clamp(px / widthSliderLen() * 0.95f + 0.05f, 0.05f, 1.0f);
    }

    // ── Slider ALTO ───────────────────────────────────────────────────────

    private int heightSliderX()   { return width - SLIDER_PADDING - HANDLE_W / 2; }
    private int heightSliderY()   { return SLIDER_PADDING * 2 + SLIDER_H + LABEL_GAP * 2; }
    private int heightSliderLen() { return height - heightSliderY() - SLIDER_PADDING; }

    private float heightToHandle(float v) {
        return (v - 0.05f) / 0.95f * heightSliderLen();
    }
    private float handleToHeight(float px) {
        return Math.clamp(px / heightSliderLen() * 0.95f + 0.05f, 0.05f, 1.0f);
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private void drawTextWithBg(GuiGraphicsExtractor g, String text, int x, int y,
                                int textColor) {
        int w = font.width(text);
        int h = font.lineHeight;
        g.fill(x - 2, y - 1, x + w + 2, y + h + 1, 0xAA000000);
        g.text(font, text, x, y, textColor);
    }

    private void drawSliderBg(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x - 4, y - 4, x + w + 4, y + h + 4, 0xAA000000);
    }

    // ── Render ─────────────────────────────────────────────────────────────

    //? >=1.20.2 {
    @Override
    //? >=26.4 {
    public void extractBackground(GuiGraphicsExtractor graphics) {
    //?} else {
    /*public void extractBackground(GuiGraphicsExtractor graphics, int mouseX,
                                 int mouseY, float partialTick) {
    *///?}
        // Sin fondo — mundo visible. Antes de 1.20.2 solo hay fondo si la pantalla lo pide
    }
    //?}

    @Override
    //? >=26.4 {
    public void extractRenderState(GuiGraphicsExtractor graphics) {
    //?} else {
    /*public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX,
                       int mouseY, float partialTick) {
    *///?}

        // Sliders solo visibles en modo área
        if (!config.cursorFocus) {
            int wx  = widthSliderX();
            int wy  = widthSliderY();
            int wl  = widthSliderLen();
            int whx = wx + (int) widthToHandle(config.focusWidth);

            int hx  = heightSliderX();
            int hy  = heightSliderY();
            int hl  = heightSliderLen();
            int hhy = hy + (int) heightToHandle(config.focusHeight);

            // Slider ANCHO
            drawSliderBg(graphics, wx, wy, wl, SLIDER_H);
            String widthLabel = Component.translatable("config.mc2_dof.focus_width")
                    .getString() + ": " + String.format("%.2f", config.focusWidth);
            drawTextWithBg(graphics, widthLabel, wx, wy - LABEL_GAP, 0xFFFFFFFF);
            graphics.fill(wx, wy + SLIDER_H / 2 - 1,
                    wx + wl, wy + SLIDER_H / 2 + 1, 0x88FFFFFF);
            graphics.fill(whx - HANDLE_W / 2, wy,
                    whx + HANDLE_W / 2, wy + SLIDER_H,
                    draggingWidth ? 0xFFFF8800 : 0xFFFFFFFF);

            // Slider ALTO
            drawSliderBg(graphics, hx - SLIDER_H / 2, hy, SLIDER_H, hl);
            String heightLabel = Component.translatable("config.mc2_dof.focus_height")
                    .getString() + ":";
            String heightValue = String.format("%.2f", config.focusHeight);
            drawTextWithBg(graphics, heightLabel,
                    hx - font.width(heightLabel) / 2, hy - LABEL_GAP * 2, 0xFFFFFFFF);
            drawTextWithBg(graphics, heightValue,
                    hx - font.width(heightValue) / 2, hy - LABEL_GAP, 0xFFFFFFFF);
            graphics.fill(hx - 1, hy, hx + 1, hy + hl, 0x88FFFFFF);
            graphics.fill(hx - SLIDER_H / 2, hhy - HANDLE_W / 2,
                    hx + SLIDER_H / 2, hhy + HANDLE_W / 2,
                    draggingHeight ? 0xFFFF8800 : 0xFFFFFFFF);
        }

        // ESC hint — esquina inferior izquierda
        drawTextWithBg(graphics,
                Component.translatable("config.mc2_dof.esc_save").getString(),
                8, height - font.lineHeight - 4, 0xAAFFFFFF);

        // Rectángulo o punto focal
        renderFocusRect(graphics);

        //? >=26.4 {
        super.extractRenderState(graphics);
        //?} else {
        //super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        //?}
    }

    private void renderFocusRect(GuiGraphicsExtractor graphics) {
        int cx = width  / 2;
        int cy = height / 2;

        if (config.cursorFocus) {
            // Punto central — 4x4 px naranja
            graphics.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xAAFF8800);
            return;
        }

        int rectW = (int)(width  * DofShaderManager.RECT_HALF_W
                * DofShaderManager.RECT_DISPLAY_W);
        int rectH = (int)(height * DofShaderManager.RECT_HALF_H
                * DofShaderManager.RECT_DISPLAY_H);

        int x1 = cx - rectW / 2;
        int y1 = cy - rectH / 2;
        int x2 = cx + rectW / 2;
        int y2 = cy + rectH / 2;

        int color  = 0xAAFF8800;
        int corner = 6;

        graphics.fill(x1,          y1, x1 + corner, y1 + 1,      color);
        graphics.fill(x1,          y1, x1 + 1,      y1 + corner, color);
        graphics.fill(x2 - corner, y1, x2,          y1 + 1,      color);
        graphics.fill(x2 - 1,      y1, x2,          y1 + corner, color);
        graphics.fill(x1,          y2 - 1,      x1 + corner, y2, color);
        graphics.fill(x1,          y2 - corner, x1 + 1,      y2, color);
        graphics.fill(x2 - corner, y2 - 1,      x2,          y2, color);
        graphics.fill(x2 - 1,      y2 - corner, x2,          y2, color);
    }

    // ── Input ──────────────────────────────────────────────────────────────

    private void markChanged() {
        hasChanges = Math.abs(config.focusWidth - DEFAULT_WIDTH) > 0.001f
                || Math.abs(config.focusHeight - DEFAULT_HEIGHT) > 0.001f;
        if (resetButton != null) Widgets.show(resetButton, hasChanges);
    }

    //? >=1.21.11 {
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
        return startDrag(event.x(), event.y(), event.button())
                || super.mouseClicked(event, bl);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event,
                                double deltaX, double deltaY) {
        return drag(event.x(), event.y())
                || super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        stopDrag();
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent keyEvent) {
        if (keyEvent.isEscape()) {
            saveAndClose();
            return true;
        }
        return super.keyPressed(keyEvent);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return startDrag(mouseX, mouseY, button)
                || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double deltaX, double deltaY) {
        return drag(mouseX, mouseY)
                || super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        stopDrag();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            saveAndClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
    *///?}

    private boolean startDrag(double mouseX, double mouseY, int button) {
        // En modo cursor no hay sliders
        if (button != 0 || config.cursorFocus) return false;

        int wx = widthSliderX();
        int wy = widthSliderY();
        if (mouseY >= wy - 4 && mouseY <= wy + SLIDER_H + 4
                && mouseX >= wx && mouseX <= wx + widthSliderLen()) {
            config.focusWidth = handleToWidth((float)(mouseX - wx));
            DofShaderManager.RECT_HALF_W = config.focusWidth;
            draggingWidth = true;
            markChanged();
            return true;
        }

        int hx = heightSliderX();
        int hy = heightSliderY();
        if (mouseX >= hx - SLIDER_H && mouseX <= hx + SLIDER_H
                && mouseY >= hy && mouseY <= hy + heightSliderLen()) {
            config.focusHeight = handleToHeight((float)(mouseY - hy));
            DofShaderManager.RECT_HALF_H = config.focusHeight;
            draggingHeight = true;
            markChanged();
            return true;
        }

        return false;
    }

    private boolean drag(double mouseX, double mouseY) {
        if (!config.cursorFocus) {
            if (draggingWidth) {
                config.focusWidth = handleToWidth(
                        (float)(mouseX - widthSliderX()));
                DofShaderManager.RECT_HALF_W = config.focusWidth;
                markChanged();
                return true;
            }
            if (draggingHeight) {
                config.focusHeight = handleToHeight(
                        (float)(mouseY - heightSliderY()));
                DofShaderManager.RECT_HALF_H = config.focusHeight;
                markChanged();
                return true;
            }
        }
        return false;
    }

    private void stopDrag() {
        draggingWidth  = false;
        draggingHeight = false;
    }

    private void saveAndClose() {
        DofConfigManager.saveConfig();
        Minecraft.getInstance().gui.setScreen(parent);
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
}