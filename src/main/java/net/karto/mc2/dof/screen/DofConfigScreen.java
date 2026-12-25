package net.karto.mc2.dof.screen;

import net.karto.mc2.dof.config.DofConfig;
import net.karto.mc2.dof.config.DofConfigManager;
import net.karto.mc2.dof.shader.DofShaderManager;
//? <1.20.2 {
//import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import net.minecraft.util.Mth;

public class DofConfigScreen extends Screen {

    private final Screen parent;
    private final DofConfig config = DofConfigManager.getConfig();

    private static final float DEFAULT_SPEED_MULT = 1.0f;
    private static final float DEFAULT_INTENSITY  = 1.0f;

    private AbstractSliderButton gaussianSlider;
    private AbstractSliderButton bokehSlider;
    private CycleButton<DofConfig.DofQuality> styleButton;
    private CycleButton<DofConfig.BokehShape> shapeButton;
    private Button speedResetBtn;

    // El menú completo tiene 10 filas, centradas en vertical. La separación
    // se reduce cuando la pantalla es baja, para que "Save & Close" nunca quede fuera
    // (Minecraft garantiza 240 px de alto salvo en ventanas diminutas).
    private static final int ROW_COUNT     = 10;
    private static final int ROW_HEIGHT    = 20;
    private static final int MAX_ROW_STEP  = 28;
    private static final int SAVE_GAP      = 4;
    private static final int MARGIN        = 20;

    private static final int STYLE_WIDTH       = 155;
    private static final int STYLE_WIDTH_BOKEH = 90;
    private static final int STYLE_WIDTH_ALONE = 200;

    private int topY;
    private int rowStep;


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
                booleanButton(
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

        // ── Focus Distance ────────────────────────────────────────────────
        this.addRenderableWidget(
                booleanButton(
                        Component.translatable("config.mc2_dof.focus_distance.infinite"),
                        Component.translatable("config.mc2_dof.focus_distance.normal"),
                        config.infiniteFocus
                ).withTooltip(infinite -> infinite ? Tooltip.create(Component.translatable(
                        "config.mc2_dof.focus_distance.infinite_tooltip")) : null
                ).create(cx - 100, y, 200, 20,
                        Component.translatable("config.mc2_dof.focus_distance"),
                        (btn, val) -> config.infiniteFocus = val)
        );
        y += rowStep;

        // ── Near Blur ─────────────────────────────────────────────────────
        CycleButton<DofConfig.NearBlurMode> nearBlurBtn =
                cycleButton(
                                DofConfig.NearBlurMode.values(),
                                mode -> switch (mode) {
                                    case OFF -> Component.translatable(
                                            "config.mc2_dof.near_blur.off");
                                    case WORLD -> Component.translatable(
                                            "config.mc2_dof.near_blur.world");
                                    case WORLD_AND_PLAYER -> Component.translatable(
                                            "config.mc2_dof.near_blur.world_and_player");
                                },
                                config.nearBlurMode
                        ).create(cx - 100, y, 200, 20,
                                Component.translatable("config.mc2_dof.near_blur"),
                                (btn, val) -> config.nearBlurMode = val);
        nearBlurBtn.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.near_blur_tooltip")));
        this.addRenderableWidget(nearBlurBtn);
        y += rowStep;

        // ── Cinematic Background ─────────────────────────────────────────
        CycleButton<Boolean> cinematicBtn = booleanButton(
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
                booleanButton(
                        Component.translatable("config.mc2_dof.on"),
                        Component.translatable("config.mc2_dof.off"),
                        config.showFocusRect
                ).create(cx - 100, y, 200, 20,
                        Component.translatable("config.mc2_dof.show_focus"),
                        (btn, val) -> config.showFocusRect = val)
        );
        y += rowStep;

        // ── Style + slider de samples ─────────────────────────────────────
        int blurStyleY = y;

        gaussianSlider = makeSamplesSlider(cx + 60, blurStyleY, config.gaussianSamples,
                DofConfig.GAUSSIAN_MIN, DofConfig.GAUSSIAN_MAX, 4,
                v -> config.gaussianSamples = v, v -> v);
        bokehSlider = makeSamplesSlider(cx + 60, blurStyleY, config.bokehRings(),
                DofConfig.BOKEH_MIN_RINGS, DofConfig.BOKEH_MAX_RINGS, 1,
                v -> config.bokehSamples = DofConfig.samplesInRings(v),
                DofConfig::samplesInRings);

        this.addRenderableWidget(gaussianSlider);
        this.addRenderableWidget(bokehSlider);

        // Style — tooltip nativo con Performance/Balanced/Quality
        styleButton =
                cycleButton(
                                DofConfig.DofQuality.values(),
                                q -> switch (q) {
                                    case PERFORMANCE -> Component.translatable(
                                            "config.mc2_dof.style.dual_kawase");
                                    case BALANCED    -> Component.translatable(
                                            "config.mc2_dof.style.gaussian");
                                    case QUALITY     -> Component.translatable(
                                            "config.mc2_dof.style.bokeh");
                                },
                                config.quality
                        ).create(cx - 100, blurStyleY, STYLE_WIDTH, 20,
                                Component.translatable("config.mc2_dof.style"),
                                (btn, val) -> {
                                    config.quality = val;
                                    updateStyleRow();
                                    updateStyleTooltip(btn, val);
                                });
        updateStyleTooltip(styleButton, config.quality);
        this.addRenderableWidget(styleButton);

        // Forma de las luces — solo con Bokeh, en el lugar que cede Style
        shapeButton = cycleButton(
                        DofConfig.BokehShape.values(),
                        shape -> switch (shape) {
                            case CIRCULAR  -> Component.translatable(
                                    "config.mc2_dof.shape.circle");
                            case HEXAGONAL -> Component.translatable(
                                    "config.mc2_dof.shape.hexagon");
                        },
                        config.bokehShape
                ).displayOnlyValue()
                .create(cx - 5, blurStyleY, 60, 20,
                        Component.translatable("config.mc2_dof.shape_tooltip"),
                        (btn, val) -> config.bokehShape = val);
        shapeButton.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.shape_tooltip")));
        this.addRenderableWidget(shapeButton);
        updateStyleRow();

        y += rowStep;

        // ── Focus Speed Multiplier ────────────────────────────────────────
        int speedY = y;

        speedResetBtn = Button.builder(
                Component.literal("↺"),
                btn -> {
                    config.focusSpeedMultiplier = DEFAULT_SPEED_MULT;
                    this.minecraft.gui.setScreen(new DofConfigScreen(parent));
                }
        ).bounds(cx + 82, speedY, 18, 20).build();
        Widgets.show(speedResetBtn, Math.abs(config.focusSpeedMultiplier - DEFAULT_SPEED_MULT)
                        > 0.05f);

        AbstractSliderButton speedSlider = makeSlider(cx - 100, speedY, 178,
                (config.focusSpeedMultiplier - 0.1f) / (4.0f - 0.1f),
                v -> {
                    config.focusSpeedMultiplier =
                            0.1f + (float)v * (4.0f - 0.1f);
                    Widgets.show(speedResetBtn, Math.abs(config.focusSpeedMultiplier
                                    - DEFAULT_SPEED_MULT) > 0.05f);
                },
                () -> labelled("config.mc2_dof.focus_speed_label",
                        speedLabel(config.focusSpeedMultiplier)));
        speedSlider.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.focus_speed_tooltip")));

        this.addRenderableWidget(speedSlider);
        this.addRenderableWidget(speedResetBtn);

        y += rowStep;

        // ── Blur Intensity ────────────────────────────────────────────────
        int intensityY = y;

        Button intensityResetBtn = Button.builder(
                Component.literal("↺"),
                btn -> {
                    config.blurIntensity = DEFAULT_INTENSITY;
                    this.minecraft.gui.setScreen(new DofConfigScreen(parent));
                }
        ).bounds(cx + 82, intensityY, 18, 20).build();
        Widgets.show(intensityResetBtn, Math.abs(config.blurIntensity - DEFAULT_INTENSITY) > 0.005f);

        AbstractSliderButton intensitySlider = makeSlider(
                cx - 100, intensityY, 178,
                (config.blurIntensity - 0.5f),
                v -> {
                    config.blurIntensity = 0.5f + (float)v;
                    Widgets.show(intensityResetBtn, Math.abs(config.blurIntensity - DEFAULT_INTENSITY)
                                    > 0.005f);
                },
                () -> labelled("config.mc2_dof.intensity_label",
                        String.format("%d%%",
                                Math.round(config.blurIntensity * 100))));
        intensitySlider.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.intensity_tooltip")));

        this.addRenderableWidget(intensitySlider);
        this.addRenderableWidget(intensityResetBtn);

        y += rowStep;

        // ── Calibrate Focus Area ──────────────────────────────────────────
        boolean inWorld = this.minecraft.level != null;
        Button calibrateBtn = Button.builder(
                Component.translatable("config.mc2_dof.calibrate"),
                btn -> this.minecraft.gui.setScreen(
                        new FocusCalibrationScreen(this))
        ).bounds(cx - 100, y, 200, 20).build();
        calibrateBtn.active = inWorld;
        if (!inWorld) {
            calibrateBtn.setTooltip(Tooltip.create(
                    Component.translatable("config.mc2_dof.no_world_hint")));
        }
        this.addRenderableWidget(calibrateBtn);
        y += rowStep + SAVE_GAP;

        // ── Save & Close ──────────────────────────────────────────────────
        this.addRenderableWidget(Button.builder(
                Component.translatable("config.mc2_dof.save"),
                btn -> {
                    DofConfigManager.saveConfig();
                    this.minecraft.gui.setScreen(parent);
                }
        ).bounds(cx - 100, y, 200, 20).build());
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private static CycleButton.Builder<Boolean> booleanButton(Component on, Component off,
                                                              boolean initial) {
        //? >=1.21.11 {
        return CycleButton.booleanBuilder(on, off, initial);
        //?} else {
        //return CycleButton.booleanBuilder(on, off).withInitialValue(initial);
        //?}
    }

    private static <T> CycleButton.Builder<T> cycleButton(T[] values, Function<T, Component> text,
                                                          T initial) {
        //? >=1.21.11 {
        return CycleButton.builder(text, initial).withValues(values);
        //?} else {
        /*// Los valores van antes: el botón busca entre ellos la posición del inicial en ese momento
        return CycleButton.builder(text).withValues(values).withInitialValue(initial);
        *///?}
    }

    private void computeLayout() {
        int steps     = ROW_COUNT - 1;
        int fixed     = ROW_HEIGHT + SAVE_GAP;
        int available = this.height - 2 * MARGIN;

        rowStep = Math.clamp((available - fixed) / steps, ROW_HEIGHT, MAX_ROW_STEP);

        int menuHeight = steps * rowStep + fixed;
        topY = Math.max(0, (this.height - menuHeight) / 2);
    }

    /** Un slider que solo cambia algo cuando el jugador lo mueve. */
    private AbstractSliderButton makeSlider(int x, int y, int width,
                                            double initialValue,
                                            DoubleConsumer onChange,
                                            Supplier<String> label) {
        return new AbstractSliderButton(x, y, width, 20,
                Component.literal(label.get()), initialValue) {
            @Override protected void updateMessage() {
                setMessage(Component.literal(label.get()));
            }
            @Override protected void applyValue() {
                onChange.accept(value);
            }
        };
    }

    private AbstractSliderButton makeSamplesSlider(int x, int y, int current,
                                                   int min, int max, int step,
                                                   IntConsumer onChange,
                                                   IntUnaryOperator shown) {
        int[] samples = {current};
        AbstractSliderButton slider = makeSlider(x, y, 40,
                (current - min) / (double) (max - min),
                v -> {
                    int raw = min + (int) Math.round(v * (max - min));
                    samples[0] = Math.max(min, raw / step * step);
                    onChange.accept(samples[0]);
                },
                () -> String.valueOf(shown.applyAsInt(samples[0])));
        slider.setTooltip(Tooltip.create(
                Component.translatable("config.mc2_dof.samples_tooltip")));
        return slider;
    }

    private void updateStyleTooltip(AbstractWidget btn,
                                    DofConfig.DofQuality quality) {
        String key = switch (quality) {
            case PERFORMANCE -> "config.mc2_dof.tooltip.performance";
            case BALANCED    -> "config.mc2_dof.tooltip.balanced";
            case QUALITY     -> "config.mc2_dof.tooltip.quality";
        };
        btn.setTooltip(Tooltip.create(Component.translatable(key)));
    }

    private static String labelled(String labelKey, String value) {
        return Component.translatable(labelKey).getString() + " " + value;
    }

    private static String speedLabel(float mult) {
        String key;
        if (mult <= 0.15f) key = "config.mc2_dof.speed.glacial";
        else if (mult >= 3.85f) key = "config.mc2_dof.speed.instant";
        else if (Math.abs(mult - 1.0f) < 0.1f) key = "config.mc2_dof.speed.natural";
        else return String.format("%.1f×", mult);

        return Component.translatable(key).getString();
    }

    private void updateStyleRow() {
        boolean bokeh = config.quality == DofConfig.DofQuality.QUALITY;
        // Dual Kawase no tiene muestras que ajustar
        styleButton.setWidth(switch (config.quality) {
            case PERFORMANCE -> STYLE_WIDTH_ALONE;
            case BALANCED    -> STYLE_WIDTH;
            case QUALITY     -> STYLE_WIDTH_BOKEH;
        });
        Widgets.show(shapeButton, bokeh);
        Widgets.show(gaussianSlider, config.quality == DofConfig.DofQuality.BALANCED);
        Widgets.show(bokehSlider, bokeh);
    }

    //? <1.20.2 {
    /*// Aquí el juego todavía no dibuja el fondo por su cuenta
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }
    *///?}

    @Override
    public void onClose() {
        DofConfigManager.saveConfig();
        this.minecraft.gui.setScreen(parent);
    }
}
