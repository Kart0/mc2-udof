package net.karto.mc2.dof.config;

public class DofConfig {

    public boolean enabled = true;
    public boolean showFocusRect    = false;
    public boolean cursorFocus = false; // false = rectángulo, true = cursor
    public boolean cinematicBackground = false;

    public enum DofQuality { PERFORMANCE, BALANCED, QUALITY }
    public DofQuality quality = DofQuality.BALANCED;

    public float focusWidth  = 0.4f;
    public float focusHeight = 0.2f;

    public float focusSpeedMultiplier = 1.0f;

    // Multiplicador del radio de blur — 0.5 (50%) a 1.5 (150%), 1.0 = 100%
    public float blurIntensity = 1.0f;

    // Rangos de los sliders; al cargar se usan los mismos límites
    public static final int GAUSSIAN_MIN = 24, GAUSSIAN_MAX = 48;
    public static final int KAWASE_MIN   = 5,  KAWASE_MAX   = 12;
    public static final int BOKEH_MIN    = 36, BOKEH_MAX    = 90;

    public int gaussianSamples  = 32;
    public int kawaseIterations = 8;
    public int bokehSamples     = 60;

    // El Bokeh muestrea en anillos de 6, 12, 18... puntos: 3 anillos son 36, 4 son 60 y 5 son 90
    public static final int BOKEH_MIN_RINGS = 3, BOKEH_MAX_RINGS = 5;

    public static int samplesInRings(int rings) {
        return 3 * rings * (rings + 1);
    }

    public int bokehRings() {
        int rings = BOKEH_MIN_RINGS;
        while (rings < BOKEH_MAX_RINGS && samplesInRings(rings + 1) <= bokehSamples) rings++;
        return rings;
    }

    // El orden es el que recibe el shader: 0 círculo, 1 hexágono
    public enum BokehShape { CIRCULAR, HEXAGONAL }
    public BokehShape bokehShape = BokehShape.CIRCULAR;
    public enum NearBlurMode { OFF, ON }
    public NearBlurMode nearBlurMode = NearBlurMode.OFF;
}