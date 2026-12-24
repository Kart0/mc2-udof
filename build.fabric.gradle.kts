plugins {
	id("mod-platform")
	id("dev.kikugie.loom-back-compat")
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
		replace("FabricDataOutput", "FabricPackOutput")
		replace("GuiGraphics;", "GuiGraphicsExtractor;")
		replace("GuiGraphics g", "GuiGraphicsExtractor g")
		replace("public void render(", "public void extractRenderState(")
		replace("super.render(", "super.extractRenderState(")
		replace("public void renderBackground(", "public void extractBackground(")
		replace("g.drawString(", "g.text(")
		replace("keybinding.v1.KeyBindingHelper", "keymapping.v1.KeyMappingHelper")
		replace("KeyBindingHelper::registerKeyBinding", "KeyMappingHelper::registerKeyMapping")
		replace("ClientCommandManager.literal", "ClientCommands.literal")
	}
}

// Minecraft before 1.20.5 ships LWJGL 3.3.1, which cannot run on Java 19 or later. Loom sees Gradle's newer Java
// and swaps in LWJGL 3.3.2, which Sodium 0.5 refuses to start with. So those versions run on the Java they were
// made for, and Loom is told so, which leaves their own LWJGL in place.
if (sc.current.parsed < "1.20.5") {
	val runtimeJava = 17
	extra["fabric.loom.runtimeJavaCompatibilityVersion"] = runtimeJava.toString()
	tasks.withType<JavaExec>().configureEach {
		javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(runtimeJava) }
	}
}

platform {
	loader = "fabric"
	dependencies {
		required("minecraft") {
			fabricLikeVersionRange = servedVersions.let { if (it.size > 1) ">=${it.first()} <=${it.last()}" else it.single() }
		}
		required("fabric-api") {
			slug("fabric-api")
			fabricLikeVersionRange = ">=${prop("deps.fabric-api")}"
		}
		required("fabricloader") {
			fabricLikeVersionRange = ">=${prop("deps.fabric-loader")}"
		}
		optional("modmenu") {}
	}
}

loom {
	accessWidenerPath = rootProject.file("src/main/resources/aw/${sc.current.version}.accesswidener")
	val devJvmArgs = propsList("mod", "dev_jvm_args")
	runs.named("client") {
		client()
		generateRunConfig.set(true)
		// Apart, because a world opened in a newer version does not go back
		runDirectory.set(layout.projectDirectory.dir(if (playsNewest) "${servedVersions.last()}/run" else "run"))
		programArguments.add("--username=Dev")
		jvmArguments.addAll(devJvmArgs)
		// From 26.3 the game compiles its shaders with native code that needs a bigger stack: without this, which
		// Mojang's launcher passes and Loom does not, it can close while loading without a crash report.
		if (sc.current.parsed >= "26.3")
			jvmArguments.addAll("-XX:StackShadowPages=32", "--add-exports", "java.base/jdk.internal.misc=ALL-UNNAMED")
		displayName.set("Fabric Client")
	}
	runs.named("server") {
		server()
		generateRunConfig.set(true)
		runDirectory.set(layout.projectDirectory.dir("run"))
		jvmArguments.addAll(devJvmArgs)
		displayName.set("Fabric Server")
	}
}

repositories {
	mavenCentral()
	strictMaven("https://maven.terraformersmc.com/", "com.terraformersmc") { name = "TerraformersMC" }
	strictMaven("https://api.modrinth.com/maven", "maven.modrinth") { name = "Modrinth" }
}

// Third-party mods to test with go in devmods/<version>-fabric/ instead of run/mods, so that Loom gives
// them this version's names. On NeoForge they go in run/mods as they are.
val devMods = rootProject.file("devmods/${sc.current.project}")
	.listFiles()?.filter { it.extension == "jar" }.orEmpty()

configurations.all {
	resolutionStrategy {
		force("net.fabricmc:fabric-loader:${prop("deps.fabric-loader-dev")}")
	}
}

dependencies {
	minecraft("com.mojang:minecraft:${if (playsNewest) servedVersions.last() else prop("deps.minecraft")}")
	if (sc.current.parsed < "26") {
		mappings(loom.layered {
			officialMojangMappings()
			if (sc.properties.contains("deps.parchment"))
				parchment("org.parchmentmc.data:parchment-${prop("deps.parchment")}@zip")
		})
	}
	modImplementation("net.fabricmc:fabric-loader:${prop("deps.fabric-loader-dev")}")
	// implementation(libs.moulberry.mixinconstraints)
	// include(libs.moulberry.mixinconstraints)
	modImplementation("net.fabricmc.fabric-api:fabric-api:${prop(if (playsNewest) "newest.fabric-api" else "deps.fabric-api")}")
	// Optional dependency: compiled against for its settings button, shipped by nobody.
	modCompileOnly("com.terraformersmc:modmenu:${prop("deps.modmenu")}")
	modLocalRuntime("com.terraformersmc:modmenu:${prop("deps.modmenu")}")
	devMods.forEach { jar ->
		modLocalRuntime(files(jar))
		// The libraries inside it, which Loom leaves out. Its Fabric API modules come with fabric-api.
		runtimeOnly(zipTree(jar).matching { include("META-INF/jars/*.jar"); exclude("META-INF/jars/fabric-*.jar") })
	}
}
