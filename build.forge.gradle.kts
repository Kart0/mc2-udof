plugins {
	id("mod-platform")
	id("net.neoforged.moddev.legacyforge")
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
	// The code is kept with the names of the newest version, so Forge has to know them all to undo them
	replacements.string(current.parsed >= "26.4") {
		replace("Mth.clamp(", "Math.clamp(")
		replace("(graphics, tickCounter) ->", "graphics ->")
	}
	replacements.string(current.parsed >= "26.3") {
		replace("com.mojang.blaze3d.buffers", "com.mojang.renderpearl.api.buffers")
		replace("com.mojang.blaze3d.textures", "com.mojang.renderpearl.api.textures")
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
	loader = "forge"
	dependencies {
		required("minecraft") {
			forgeLikeVersionRange = "[${prop("deps.minecraft")}]"
		}
		required("forge") {
			forgeLikeVersionRange.set("[${prop("deps.forge")},)")
		}
	}
}

legacyForge {
	enable {
		forgeVersion = "${prop("deps.minecraft")}-${prop("deps.forge")}"
		// On GitHub it is off by default, and then the game keeps parameters with repeated names that Java 17
		// cannot extend from an anonymous class
		isDisableRecompilation = false
	}

	validateAccessTransformers = true

	accessTransformers.from(
		rootProject.file("src/main/resources/aw/${sc.current.version}.cfg")
	)

	val devJvmArgs = propsList("mod", "dev_jvm_args")
	runs {
		register("client") {
			client()
			gameDirectory = file("run/")
			ideName = "Forge Client (${sc.current.version})"
			programArgument("--username=Dev")
			jvmArguments.addAll(devJvmArgs)
		}
		register("server") {
			server()
			gameDirectory = file("run/")
			ideName = "Forge Server (${sc.current.version})"
			jvmArguments.addAll(devJvmArgs)
		}
	}


	mods {
		register(prop("mod.id")) {
			sourceSet(sourceSets["main"])
		}
	}
}

mixin {
	add(sourceSets.main.get(), "${prop("mod.id")}.mixins.refmap.json")
	config("${prop("mod.id")}.mixins.json")
}

// Third-party mods to test with go in devmods/<version>-forge/ instead of run/mods, so that they get
// the names the test game uses. Only a mod that comes from a repository does, hence the flatDir.
val devModsDir = rootProject.file("devmods/${sc.current.project}")
val devMods = devModsDir.listFiles()?.filter { it.extension == "jar" }.orEmpty()

repositories {
	mavenCentral()
	flatDir { dirs(devModsDir) }
	strictMaven("https://api.modrinth.com/maven", "maven.modrinth") { name = "Modrinth" }
}

dependencies {
	annotationProcessor("org.spongepowered:mixin:${libs.versions.mixin.get()}:processor")
	devMods.forEach { modRuntimeOnly("devmods:${it.nameWithoutExtension}:local") }

	// implementation(libs.moulberry.mixinconstraints)
	// jarJar(libs.moulberry.mixinconstraints)
}

sourceSets {
	main {
		resources.srcDir(
			"${rootDir}/versions/datagen/${sc.current.version}/src/main/generated"
		)
	}
}

tasks.named("createMinecraftArtifacts") {
	dependsOn(tasks.named("stonecutterGenerate"))
}
