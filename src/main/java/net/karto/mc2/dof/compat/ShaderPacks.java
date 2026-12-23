package net.karto.mc2.dof.compat;

import net.karto.mc2.dof.DepthOfFieldMod;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/** Whether Iris is drawing with a shader pack. Iris is optional, so its API is only looked up here. */
public final class ShaderPacks {

	private static final BooleanSupplier IN_USE = findIris();

	private ShaderPacks() {
	}

	public static boolean inUse() {
		return IN_USE.getAsBoolean();
	}

	private static BooleanSupplier findIris() {
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Object iris = api.getMethod("getInstance").invoke(null);
			Method inUse = api.getMethod("isShaderPackInUse");
			return () -> {
				try {
					return (boolean) inUse.invoke(iris);
				} catch (ReflectiveOperationException e) {
					return false;
				}
			};
		} catch (ClassNotFoundException e) {
			return () -> false; // not installed
		} catch (ReflectiveOperationException | LinkageError e) {
			DepthOfFieldMod.LOGGER.warn("Could not ask Iris about its shader packs", e);
			return () -> false;
		}
	}
}
