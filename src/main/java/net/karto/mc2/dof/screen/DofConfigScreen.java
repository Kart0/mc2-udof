package net.karto.mc2.dof.screen;

import net.karto.mc2.dof.config.DofConfig;
import net.karto.mc2.dof.config.DofConfigManager;
import net.karto.mc2.dof.shader.DofShaderManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class DofConfigScreen extends Screen {

    private final Screen parent;
    private final DofConfig config = DofConfigManager.getConfig();

    private static final float DEFAULT_SPEED_MULT = 1.0f;
    private static final float DEFAULT_INTENSITY  = 1.0f;

    private AbstractSliderButton gaussianSlider;
    private AbstractSliderButton kawaseSlider;
    private AbstractSliderButton bokehSlider;
    private Button speedResetBtn;

    // El menú completo tiene 9 filas, centradas en vertical. La separación
    // se reduce cuando la pantalla es baja, para que "Save & Close" nunca quede fuera
    // (Minecraft garantiza 240 px de alto salvo en ventanas diminutas).
    private static final int ROW_COUNT     = 9;
    private static final int ROW_HEIGHT    = 20;
    private static final int MAX_ROW_STEP  = 28;
    private static final int SAVE_GAP      = 4;
    private static final int MARGIN        = 20; // arriba deja sitio al título

    private int topY;
    private int rowStep;

    // Posiciones reales de cada fila, usadas también en render()
    private int blurStyleY;
    private int speedY;
    private int intensityY;

    public DofConfigScreen(Screen parent) {
        super(Component.translatable("config.mc2_dof.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        computeLayout();
        int y  = topY;

        // ── Enable DoF ────────────────────────────────────────────────────
        this.addRenderableWidget(
                CycleButton.booleanBuilder(
                        Component.translatable("config.mc2_dof.on"),
                        Component.translatable("config.mc2_dof.off"),
                        config.enabled
                ).create(cx - 100, y, 200, 20,
                        Component.translatable("config.mc2_dof.enable"),
                        (btn, val) -> {
                            config.enabled = val;
                            if (!val) DofShaderManager.invalidate();
                        })
        );
        y += rowStep;

        // ── Near Blur ─────────────────────────────────────────────────────
        this.addRenderableWidget(
                CycleButton.<DofConfig.NearBlurMode>builder(
                                mode -> switch (mode) {
                                    case OFF -> Component.translatable(
                                            "config.mc2_dof.near_blur.off");
                                    case ON  -> Component.translatable(
                                            "config.mc2_dof.near_blur.on");
                                },
                                () -> config.nearBlurMode
                        ).withValues(DofConfig.NearBlurMode.values())
                        .create(cx - 100, y, 200, 20,
                                Component.translatable("config.mc2_dof.near_blur"),
                                (btn, val) -> config.nearBlurMode = val)
        );
        y += rowStep;

        // ── Cinematic Background ─────────────────────────────────────────
        CycleButton<Boolean> cinematicBtn = CycleButton.booleanBuilder(
                Component.translatable("config.mc2_dof.on"),
                Component.translatable("config.mc2_dof.off"),
                config.cinematicBackground
        ).create(cx - 100, y, 200, 20,
                Component.translatable("config.mc2_dof.cinematic_background"),
                (btn, val) -> config.cinematicBackground = val);
        cinematicBtn.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.cinematic_background_tooltip")));
        this.addRenderableWidget(cinematicBtn);
        y += rowStep;

        // ── Show Focus Objective ──────────────────────────────────────────
        this.addRenderableWidget(
                CycleButton.booleanBuilder(
                        Component.translatable("config.mc2_dof.on"),
                        Component.translatable("config.mc2_dof.off"),
                        config.showFocusRect
                ).create(cx - 100, y, 200, 20,
                        Component.translatable("config.mc2_dof.show_focus"),
                        (btn, val) -> config.showFocusRect = val)
        );
        y += rowStep;

        // ── Style + slider de samples ─────────────────────────────────────
        blurStyleY = y;

        gaussianSlider = makeSlider(cx + 60, blurStyleY,
                (config.gaussianSamples - DofConfig.GAUSSIAN_MIN) / (double)(DofConfig.GAUSSIAN_MAX - DofConfig.GAUSSIAN_MIN),
                v -> {
                    int raw = DofConfig.GAUSSIAN_MIN + (int)(v * (DofConfig.GAUSSIAN_MAX - DofConfig.GAUSSIAN_MIN));
                    config.gaussianSamples = Math.max(DofConfig.GAUSSIAN_MIN, (raw / 4) * 4);
                    DofShaderManager.invalidate();
                    return String.valueOf(config.gaussianSamples);
                });
        gaussianSlider.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.samples_tooltip")));

        kawaseSlider = makeSlider(cx + 60, blurStyleY,
                (config.kawaseIterations - DofConfig.KAWASE_MIN) / (double)(DofConfig.KAWASE_MAX - DofConfig.KAWASE_MIN),
                v -> {
                    config.kawaseIterations = DofConfig.KAWASE_MIN + (int)(v * (DofConfig.KAWASE_MAX - DofConfig.KAWASE_MIN));
                    DofShaderManager.invalidate();
                    return String.valueOf(config.kawaseIterations);
                });
        kawaseSlider.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.samples_tooltip")));

        bokehSlider = makeSlider(cx + 60, blurStyleY,
                (config.bokehSamples - DofConfig.BOKEH_MIN) / (double)(DofConfig.BOKEH_MAX - DofConfig.BOKEH_MIN),
                v -> {
                    int raw = DofConfig.BOKEH_MIN + (int)(v * (DofConfig.BOKEH_MAX - DofConfig.BOKEH_MIN));
                    config.bokehSamples = Math.max(DofConfig.BOKEH_MIN, (raw / 4) * 4);
                    DofShaderManager.invalidate();
                    return String.valueOf(config.bokehSamples);
                });
        bokehSlider.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.samples_tooltip")));

        updateSliderVisibility();
        this.addRenderableWidget(gaussianSlider);
        this.addRenderableWidget(kawaseSlider);
        this.addRenderableWidget(bokehSlider);

        // Style — tooltip nativo con Performance/Balanced/Quality
        CycleButton<DofConfig.DofQuality> styleButton =
                CycleButton.<DofConfig.DofQuality>builder(
                                q -> switch (q) {
                                    case PERFORMANCE -> Component.translatable(
                                            "config.mc2_dof.style.dual_kawase");
                                    case BALANCED    -> Component.translatable(
                                            "config.mc2_dof.style.gaussian");
                                    case QUALITY     -> Component.translatable(
                                            "config.mc2_dof.style.bokeh");
                                },
                                () -> config.quality
                        ).withValues(DofConfig.DofQuality.values())
                        .create(cx - 100, blurStyleY, 155, 20,
                                Component.translatable("config.mc2_dof.style"),
                                (btn, val) -> {
                                    config.quality = val;
                                    DofShaderManager.invalidate();
                                    updateSliderVisibility();
                                    updateStyleTooltip(btn, val);
                                });
        updateStyleTooltip(styleButton, config.quality);
        this.addRenderableWidget(styleButton);

        y += rowStep;

        // ── Focus Speed Multiplier ────────────────────────────────────────
        speedY = y;

        speedResetBtn = Button.builder(
                Component.literal("↺"),
                btn -> {
                    config.focusSpeedMultiplier = DEFAULT_SPEED_MULT;
                    DofShaderManager.resetFocus();
                    this.minecraft.setScreen(new DofConfigScreen(parent));
                }
        ).bounds(cx + 82, speedY, 18, 20).build();
        speedResetBtn.visible =
                Math.abs(config.focusSpeedMultiplier - DEFAULT_SPEED_MULT)
                        > 0.05f;

        AbstractSliderButton speedSlider = makeWideSlider(cx - 100, speedY,
                (config.focusSpeedMultiplier - 0.1f) / (4.0f - 0.1f),
                v -> {
                    config.focusSpeedMultiplier =
                            0.1f + (float)v * (4.0f - 0.1f);
                    speedResetBtn.visible =
                            Math.abs(config.focusSpeedMultiplier
                                    - DEFAULT_SPEED_MULT) > 0.05f;
                    DofShaderManager.resetFocus();
                    return speedLabel(config.focusSpeedMultiplier);
                });
        speedSlider.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.focus_speed_tooltip")));

        this.addRenderableWidget(speedSlider);
        this.addRenderableWidget(speedResetBtn);

        y += rowStep;

        // ── Blur Intensity ────────────────────────────────────────────────
        intensityY = y;

        Button intensityResetBtn = Button.builder(
                Component.literal("↺"),
                btn -> {
                    config.blurIntensity = DEFAULT_INTENSITY;
                    this.minecraft.setScreen(new DofConfigScreen(parent));
                }
        ).bounds(cx + 82, intensityY, 18, 20).build();
        intensityResetBtn.visible =
                Math.abs(config.blurIntensity - DEFAULT_INTENSITY) > 0.005f;

        AbstractSliderButton intensitySlider = makeWideSlider(
                cx - 100, intensityY,
                (config.blurIntensity - 0.5f),
                v -> {
                    config.blurIntensity = 0.5f + (float)v;
                    intensityResetBtn.visible =
                            Math.abs(config.blurIntensity - DEFAULT_INTENSITY)
                                    > 0.005f;
                    DofShaderManager.resetFocus();
                    return String.format("%d%%",
                            Math.round(config.blurIntensity * 100));
                });
        intensitySlider.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.intensity_tooltip")));

        this.addRenderableWidget(intensitySlider);
        this.addRenderableWidget(intensityResetBtn);

        y += rowStep;

        // ── Calibrate Focus Area ──────────────────────────────────────────
        boolean inWorld = this.minecraft.level != null;
        Button calibrateBtn = Button.builder(
                Component.translatable("config.mc2_dof.calibrate"),
                btn -> this.minecraft.setScreen(
                        new FocusCalibrationScreen(this))
        ).bounds(cx - 100, y, 200, 20).build();
        calibrateBtn.active = inWorld;
        this.addRenderableWidget(calibrateBtn);
        y += rowStep + SAVE_GAP;

        // ── Save & Close ──────────────────────────────────────────────────
        this.addRenderableWidget(Button.builder(
                Component.translatable("config.mc2_dof.save"),
                btn -> {
                    DofConfigManager.saveConfig();
                    this.minecraft.setScreen(parent);
                }
        ).bounds(cx - 100, y, 200, 20).build());
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private void computeLayout() {
        int steps     = ROW_COUNT - 1;
        int fixed     = ROW_HEIGHT + SAVE_GAP;
        int available = this.height - 2 * MARGIN;

        rowStep = Math.clamp((available - fixed) / steps, ROW_HEIGHT, MAX_ROW_STEP);

        int menuHeight = steps * rowStep + fixed;
        topY = Math.max(0, (this.height - menuHeight) / 2);
    }

    @FunctionalInterface
    interface SliderApply {
        String apply(double value);
    }

    private AbstractSliderButton makeSlider(int x, int y,
                                            double initialValue,
                                            SliderApply applyFn) {
        return new AbstractSliderButton(x, y, 40, 20,
                Component.literal(applyFn.apply(initialValue)),
                initialValue) {
            { updateMessage(); }
            @Override protected void updateMessage() {
                setMessage(Component.literal(applyFn.apply(value)));
            }
            @Override protected void applyValue() {
                setMessage(Component.literal(applyFn.apply(value)));
            }
        };
    }

    private AbstractSliderButton makeWideSlider(int x, int y,
                                                double initialValue,
                                                SliderApply applyFn) {
        return new AbstractSliderButton(x, y, 178, 20,
                Component.literal(applyFn.apply(initialValue)),
                initialValue) {
            { updateMessage(); }
            @Override protected void updateMessage() {
                setMessage(Component.literal(applyFn.apply(value)));
            }
            @Override protected void applyValue() {
                setMessage(Component.literal(applyFn.apply(value)));
            }
        };
    }

    private void updateStyleTooltip(CycleButton<DofConfig.DofQuality> btn,
                                    DofConfig.DofQuality quality) {
        String key = switch (quality) {
            case PERFORMANCE -> "config.mc2_dof.tooltip.performance";
            case BALANCED    -> "config.mc2_dof.tooltip.balanced";
            case QUALITY     -> "config.mc2_dof.tooltip.quality";
        };
        btn.setTooltip(Tooltip.create(Component.translatable(key)));
    }

    private static String speedLabel(float mult) {
        String key;
        if (mult <= 0.15f) key = "config.mc2_dof.speed.glacial";
        else if (mult >= 3.85f) key = "config.mc2_dof.speed.instant";
        else if (Math.abs(mult - 1.0f) < 0.1f) key = "config.mc2_dof.speed.natural";
        else return String.format("%.1f×", mult);

        return Component.translatable(key).getString();
    }

    private void updateSliderVisibility() {
        if (gaussianSlider == null) return;
        gaussianSlider.visible =
                config.quality == DofConfig.DofQuality.BALANCED;
        kawaseSlider.visible   =
                config.quality == DofConfig.DofQuality.PERFORMANCE;
        bokehSlider.visible    =
                config.quality == DofConfig.DofQuality.QUALITY;
    }

    @Override
    public void onClose() {
        DofConfigManager.saveConfig();
        this.minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX,
                       int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);

        int cx = this.width / 2;
        graphics.drawCenteredString(font, this.title,
                cx, topY - 16, 0xFFFFFF);

        String sampleLabel = config.quality == DofConfig.DofQuality.PERFORMANCE
                ? "Iter:" : "Samples:";
        graphics.drawString(font,
                Component.literal(sampleLabel),
                cx + 58 - font.width(sampleLabel) - 2,
                blurStyleY + 6, 0xAAAAAA);

        graphics.drawString(font,
                Component.translatable("config.mc2_dof.focus_speed_label"),
                cx - 100, speedY - 10, 0xAAAAAA);

        graphics.drawString(font,
                Component.translatable("config.mc2_dof.intensity_label"),
                cx - 100, intensityY - 10, 0xAAAAAA);

        if (this.minecraft.level == null) {
            graphics.drawCenteredString(font,
                    Component.translatable("config.mc2_dof.no_world_hint"),
                    cx, intensityY + rowStep + 6, 0xAAAAAA);
        }
    }
}
