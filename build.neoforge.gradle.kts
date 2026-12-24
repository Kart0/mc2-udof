plugins {
	id("mod-platform")
	id("net.neoforged.moddev")
}

stonecutter {
	replacements.string(current.parsed >= "1.21.11") {
		replace("ResourceLocation", "Identifier")
		replace("location()", "identifier()")
		replace("camera.getPosition()", "camera.position()")
		replace("cam.getPosition()", "cam.position()")
		replace("camera.getBlockPosition()", "camera.blockPosition()")
		replace("cam.getLookVector()", "cam.forwardVector()")
		replace("cam.getLeftVector()", "cam.leftVector()")
		replace("cam.getUpVector()", "cam.upVector()")
	}
	replacements.string(current.parsed >= "26.4") {
		replace("Mth.clamp(", "Math.clamp(")
		replace("(graphics, tickCounter) ->", "graphics ->")
		replace("RegisterGuiLayersEvent", "RegisterHudLayersEvent")
	}
	replacements.string(current.parsed >= "26.3") {
		replace("com.mojang.blaze3d.buffers", "com.mojang.renderpearl.api.buffers")
		replace("com.mojang.blaze3d.textures", "com.mojang.renderpearl.api.textures")
		replace("ShaderManager.CompilationCache", "ShaderManager.PostChainCache")
		replace("getCompilationCache", "getPostChains")
		replace("InputConstants.Type.KEYSYM", "InputConstants.Type.KEYBOARD")
	}
	replacements.string(current.parsed >= "26.2") {
		replace("client.screen", "client.gui.screen()")
		replace("client.setScreen(", "client.gui.setScreen(")
		replace("this.minecraft.setScreen(", "this.minecraft.gui.setScreen(")
		replace("getInstance().setScreen(", "getInstance().gui.setScreen(")
		replace("client.gameRenderer.getMainCamera()", "client.gameRenderer.mainCamera()")
		replace("client.getMainRenderTarget()", "client.gameRenderer.mainRenderTarget()")
		replace("getGameRenderState()", "gameRenderState()")
	}
	replacements.string(current.parsed >= "26.1.2") {
		replace("GuiGraphics;", "GuiGraphicsExtractor;")
		replace("GuiGraphics g", "GuiGraphicsExtractor g")
		replace("public void render(", "public void extractRenderState(")
		replace("super.render(", "super.extractRenderState(")
		replace("public void renderBackground(", "public void extractBackground(")
		replace("g.drawString(", "g.text(")
	}
}

platform {
	loader = "neoforge"
	dependencies {
		required("minecraft") {
			forgeLikeVersionRange = servedVersions.let { if (it.size > 1) "[${it.first()},${it.last()}]" else "[${it.single()}]" }
		}
		required("neoforge") {
			forgeLikeVersionRange.set("[${prop("deps.neoforge")},)")
		}
	}
}

neoForge {
	version = prop(if (playsNewest) "newest.neoforge" else "deps.neoforge")
	accessTransformers.from(rootProject.file("src/main/resources/aw/${stonecutter.current.version}.cfg"))
	validateAccessTransformers = true
	// The default one cannot prepare the game from 26.3
	if (sc.current.parsed >= "26.3") neoFormRuntime { version = "2.0.31" }

	if (sc.properties.contains("deps.parchment")) parchment {
		val (mc, ver) = prop("deps.parchment").split(':')
		mappingsVersion = ver
		minecraftVersion = mc
	}

	runs {
		val devJvmArgs = propsList("mod", "dev_jvm_args")
		register("client") {
			client()
			// Apart, because a world opened in a newer version does not go back
			gameDirectory = file(if (playsNewest) "${servedVersions.last()}/run/" else "run/")
			ideName = "NeoForge Client (${stonecutter.current.version})"
			programArgument("--username=Dev")
			// To test with Iris: only in the dev game, NeoForge checks every draw in a way that crashes with a
			// shader pack. On 1.21.11 Iris also needs enableB3DValidationLayer = false in run/config/neoforge-client.toml.
			systemProperty("neoforge.disableGlValidation", "true")
			if (sc.current.parsed >= "26.3") {
				systemProperty("neoforge.disable${if (sc.current.parsed >= "26.4") "RenderPearl" else "Blaze3D"}Validation", "true")
				// Mojang's launcher passes it and the dev game does not
				jvmArguments.addAll("--add-exports", "java.base/jdk.internal.misc=ALL-UNNAMED")
			}
			jvmArguments.addAll(devJvmArgs)
		}
		register("server") {
			server()
			gameDirectory = file("run/")
			ideName = "NeoForge Server (${stonecutter.current.version})"
			jvmArguments.addAll(devJvmArgs)
		}
	}

	mods {
		register(prop("mod.id")) {
			sourceSet(sourceSets["main"])
		}
	}
}

repositories {
	mavenCentral()
	// Where the game's own build of LWJGL is
	if (sc.current.parsed >= "26.4") strictMaven("https://libraries.minecraft.net/", "org.lwjgl") { name = "Mojang" }
	strictMaven("https://api.modrinth.com/maven", "maven.modrinth") { name = "Modrinth" }
}

dependencies {
	// implementation(libs.moulberry.mixinconstraints)
	// jarJar(libs.moulberry.mixinconstraints)
}

tasks.named("createMinecraftArtifacts") {
	dependsOn(tasks.named("stonecutterGenerate"))
}
