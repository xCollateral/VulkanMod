package net.vulkanmod.config;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.vulkanmod.Initializer;
import net.vulkanmod.config.gui.OptionBlock;
import net.vulkanmod.config.option.CyclingOption;
import net.vulkanmod.config.option.Option;
import net.vulkanmod.config.option.OptionPage;
import net.vulkanmod.config.option.RangeOption;
import net.vulkanmod.config.option.SwitchOption;
import net.vulkanmod.render.chunk.build.light.LightMode;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Puts the Riftoptimizer settings (mod id "rift") into the VulkanMod settings screen.
 * Everything goes through reflection on dev.fpsuim.Config, so this jar needs no Riftoptimizer
 * classes at build time and a missing field only hides that one option.
 */
public final class RiftBridge {
    private static Class<?> cfgClass;

    private RiftBridge() {}

    public static boolean isPresent() {
        if (!FabricLoader.getInstance().isModLoaded("rift")) return false;
        try {
            cfgClass = Class.forName("dev.fpsuim.Config");
            return true;
        } catch (Throwable t) {
            Initializer.LOGGER.warn("Riftoptimizer found but its Config class could not be loaded", t);
            return false;
        }
    }

    // ---- reflection helpers ----

    private static Object cfg() throws ReflectiveOperationException {
        return cfgClass.getMethod("get").invoke(null);
    }

    private static Field field(String key) {
        try {
            return cfgClass.getField(key);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static int getInt(String key) {
        try {
            return ((Number) field(key).get(cfg())).intValue();
        } catch (Throwable t) {
            return 0;
        }
    }

    private static void setInt(String key, int v) {
        try {
            Field f = field(key);
            Object c = cfg();
            if (f.getType() == double.class) f.setDouble(c, v);
            else f.setInt(c, v);
        } catch (Throwable ignored) {
        }
    }

    private static boolean getBool(String key) {
        try {
            return field(key).getBoolean(cfg());
        } catch (Throwable t) {
            return false;
        }
    }

    private static void setBool(String key, boolean v) {
        try {
            field(key).setBoolean(cfg(), v);
        } catch (Throwable ignored) {
        }
    }

    private static String getString(String key) {
        try {
            Object o = field(key).get(cfg());
            return o == null ? "" : o.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Writes config/rift.json. Runs after every Apply in the settings screen. */
    public static void save() {
        try {
            Object c = cfg();
            c.getClass().getMethod("save").invoke(c);
        } catch (Throwable t) {
            Initializer.LOGGER.warn("Could not save Riftoptimizer config", t);
        }
    }

    // ---- option builders (return null when the Rift field does not exist) ----

    private static Option<?> sw(String name, String key, String tip) {
        if (field(key) == null) return null;
        return new SwitchOption(Component.literal(name), v -> setBool(key, v), () -> getBool(key))
                .setTooltip(v -> Component.literal(tip));
    }

    private static Option<?> rng(String name, String key, int min, int max, int step, String tip) {
        if (field(key) == null) return null;
        return new RangeOption(Component.literal(name), min, max, step,
                v -> Component.literal(v == 0 && min == 0 ? "Off" : String.valueOf(v)),
                v -> setInt(key, v), () -> getInt(key))
                .setTooltip(v -> Component.literal(tip));
    }

    private static OptionBlock block(Option<?>... options) {
        List<Option<?>> list = new ArrayList<>();
        for (Option<?> o : options) if (o != null) list.add(o);
        return new OptionBlock("", list.toArray(new Option<?>[0]));
    }

    private static OptionPage page(String name, OptionBlock... blocks) {
        return new OptionPage(name, blocks);
    }

    // ---- pages ----

    public static List<OptionPage> getPages() {
        List<OptionPage> pages = new ArrayList<>();
        pages.add(presetsPage());
        pages.add(cullingPage());
        pages.add(particlesPage());
        pages.add(soundPage());
        pages.add(systemPage());
        return pages;
    }

    private static OptionPage presetsPage() {
        String[] names = {"auto", "extreme", "potato", "mobile", "balanced", "quality"};
        Option<?> preset = new CyclingOption<>(Component.literal("Rift Preset"), names,
                RiftBridge::applyPreset, () -> getString("profile").toLowerCase())
                .setTranslator(v -> Component.literal(v.toUpperCase()))
                .setTooltip(v -> Component.literal(
                        "Sets Riftoptimizer AND VulkanMod options together. Change only this, press Apply, then reopen the menu."));
        return page("Presets", block(preset));
    }

    private static OptionPage cullingPage() {
        Option<?> master = field("entityCulling") == null ? null
                : new SwitchOption(Component.literal("Entity Culling"),
                v -> {
                    setBool("entityCulling", v);
                    Initializer.CONFIG.entityCulling = v;
                },
                () -> getBool("entityCulling"))
                .setTooltip(v -> Component.literal("Rift and VulkanMod entity culling together (same switch)."));
        return page("Culling",
                block(master,
                        sw("Occlusion Culling", "occlusionCulling", "Skip entities hidden behind walls."),
                        rng("Occlusion Interval", "occlusionInterval", 1, 6, 1, "Ticks between visibility checks. Higher = faster."),
                        rng("Entity Cull Range", "entityCullDistance", 24, 128, 2, "All entities, blocks."),
                        rng("Item Cull Range", "itemCullDistance", 8, 48, 1, "Dropped items and XP, blocks."),
                        rng("Tiny Entity Range", "tinyEntityDistance", 0, 64, 2, "Tiny and baby mobs, blocks. 0 = off."),
                        rng("Max Entities Per Frame", "maxEntitiesPerFrame", 0, 500, 10, "Far entities past this count are skipped. 0 = off."),
                        rng("Name Tag Range", "nameTagDistance", 8, 64, 2, "Hide far name tags, blocks.")),
                block(rng("TNT Range", "tntDistance", 0, 64, 2, "TNT and falling blocks, blocks. 0 = off."),
                        rng("Vehicle Range", "vehicleDistance", 0, 64, 2, "Boats and minecarts, blocks. 0 = off."),
                        rng("Far Tick Range", "farTickDistance", 0, 96, 2, "Entities beyond this tick every 2nd tick. 0 = off."),
                        rng("Very Far Tick Range", "veryFarTickDistance", 0, 160, 5, "Entities beyond this tick every 4th tick. 0 = off."),
                        rng("Beacon Range", "beaconDistance", 0, 128, 4, "Beacon beam range (vanilla 256). 0 = vanilla."),
                        rng("End Portal Range", "endPortalDistance", 0, 128, 4, "End portal range (vanilla 256). 0 = vanilla.")));
    }

    private static OptionPage particlesPage() {
        return page("Particles",
                block(rng("Particle Amount %", "particlePercent", 0, 100, 5, "Share of particles that spawn."),
                        rng("Particle Range", "particleDistance", 0, 64, 2, "Hide particles farther than this, blocks. 0 = off."),
                        rng("Particles Per Tick", "particlesPerTick", 0, 500, 10, "Hard cap against explosion lag. 0 = off."),
                        rng("Particle View Angle", "particleViewAngle", 0, 180, 5, "Drop particles outside this angle of your view. 0 = off."),
                        sw("Sprint Thinning", "fastMoveParticleThinning", "30% fewer particles while sprinting."),
                        sw("Low FPS Thinning", "lowFpsThinning", "Halve particles while FPS is under 30."),
                        sw("Skip Behind You", "skipBehindParticles", "No particles behind the camera."),
                        sw("Hide Own Potion Fx", "hideOwnPotionParticles", "No potion swirl in first person.")),
                block(rng("Rain %", "rainParticlePercent", 0, 100, 5, "Rain splash particles."),
                        rng("Explosion %", "explosionParticlePercent", 0, 100, 5, "Explosion and poof smoke."),
                        rng("Block Break %", "blockBreakParticlePercent", 0, 100, 5, "Block breaking debris."),
                        rng("Combat Hit %", "combatParticlePercent", 0, 100, 5, "Crit, sweep, damage particles."),
                        rng("Firework %", "fireworkParticlePercent", 0, 100, 5, "Firework sparks."),
                        rng("Portal Enchant %", "portalParticlePercent", 0, 100, 5, "Nether portal and enchanting table."),
                        rng("Biome Ambient %", "biomeAmbientParticlePercent", 0, 100, 5, "Ash and spores."),
                        rng("Dust Snow %", "dustParticlePercent", 0, 100, 5, "Redstone dust and snowflakes."),
                        rng("Emote %", "emoteParticlePercent", 0, 100, 5, "Hearts, notes, villager sparks.")),
                block(rng("Fire Smoke Range", "ambientParticleDistance", 0, 48, 2, "Fire, smoke, campfire, blocks. 0 = off."),
                        rng("Underwater Range", "underwaterParticleDistance", 0, 32, 2, "Bubbles and splash, blocks. 0 = off."),
                        rng("Drip Range", "dripParticleDistance", 0, 32, 2, "Water and lava drips, blocks. 0 = off."),
                        rng("Far Potion Range", "farPotionParticleDistance", 0, 48, 2, "Potion swirls on others, blocks. 0 = off.")));
    }

    private static OptionPage soundPage() {
        return page("Sound",
                block(rng("Sounds Per Tick", "soundsPerTick", 0, 48, 1, "Max new sounds per tick (farms). 0 = off."),
                        rng("Sound Range", "soundDistance", 0, 64, 2, "Drop quiet sounds beyond this, blocks. 0 = off."),
                        rng("Sound Dedupe ms", "soundDedupMs", 0, 200, 5, "Drop the same sound repeated within this time. 0 = off."),
                        sw("Drop Faint Sounds", "dropFaintSounds", "Skip nearly silent sounds.")));
    }

    private static OptionPage systemPage() {
        Option<?> anim = field("textureAnimations") == null ? null
                : new SwitchOption(Component.literal("Texture Animations"),
                v -> {
                    setBool("textureAnimations", v);
                    Initializer.CONFIG.textureAnimations = v;
                },
                () -> getBool("textureAnimations"))
                .setTooltip(v -> Component.literal("Water, lava, fire animation. OFF saves GPU. Rift and VulkanMod together."));

        Option<?> hudPos = field("hudPosition") == null ? null
                : new CyclingOption<>(Component.literal("FPS HUD Position"), new Integer[]{0, 1, 2, 3},
                v -> setInt("hudPosition", v), () -> getInt("hudPosition"))
                .setTranslator(v -> Component.literal(new String[]{"Top left", "Top right", "Bottom left", "Bottom right"}[Math.floorMod(v, 4)]));

        return page("System",
                block(sw("FPS HUD", "hudEnabled", "Own FPS counter on screen (works even when the launcher counter shows 0)."),
                        hudPos,
                        anim),
                block(sw("Dynamic FPS", "dynamicFps", "Lower FPS in background."),
                        rng("Background FPS", "backgroundFps", 1, 30, 1, "Limit while unfocused."),
                        rng("Menu FPS", "menuFps", 0, 90, 5, "Limit while a menu is open. 0 = off."),
                        rng("AFK FPS", "afkFps", 0, 45, 5, "Limit when idle. 0 = off."),
                        rng("AFK Seconds", "afkSeconds", 15, 300, 5, "Idle time before AFK FPS."),
                        rng("Loading FPS", "loadingFps", 0, 60, 5, "Limit while loading (more CPU for loading). 0 = off."),
                        sw("Power Saver", "powerSaver", "Caps FPS and keeps the governor higher."),
                        rng("Power Saver FPS", "powerSaverFps", 10, 60, 5, "FPS cap while Power Saver is on.")),
                block(sw("Adaptive Governor", "adaptiveGovernor", "Trims entity and particle load when FPS dips."),
                        rng("Target FPS", "targetFps", 20, 120, 5, "Governor keeps FPS above this."),
                        sw("Adaptive Weather", "adaptiveWeather", "Weather radius 3 under heavy load."),
                        sw("Adaptive Clouds", "adaptiveClouds", "Clouds off under extreme load."),
                        sw("Adaptive Particles", "adaptiveParticleMode", "Minimal particles under extreme load."),
                        sw("Adaptive Shadows", "adaptiveShadows", "Entity shadows off while FPS < 40.")),
                block(sw("Fast Menu Background", "fastMenuBackground", "Flat dark menu background in a world, no blur."),
                        sw("Skip World In Menus", "skipWorldInMenus", "No 3D world behind Advancements."),
                        sw("Skip World Loading", "skipWorldDuringLoading", "No 3D world behind the loading screen."),
                        sw("Smart RAM Cleanup", "smartGc", "Clean RAM in menus when usage is high."),
                        sw("GC On Exit", "gcOnExit", "Free memory when leaving a world."),
                        sw("Thread Priority", "threadPriority", "Higher priority for the render thread.")));
    }

    // ---- presets ----

    /** Applies a Riftoptimizer preset, then moves the VulkanMod options that overlap with it to match. */
    private static void applyPreset(String name) {
        try {
            Minecraft mc = Minecraft.getInstance();
            Class<?> pc = Class.forName("dev.fpsuim.Profile");
            Object profile = pc.getMethod("byName", String.class).invoke(null, name);
            Method apply = null;
            for (Method m : pc.getMethods()) {
                if (m.getName().equals("apply") && m.getParameterCount() == 1) apply = m;
            }
            if (apply == null) return;
            apply.invoke(profile, mc);

            String p = ((Enum<?>) profile).name();
            boolean low = p.equals("EXTREME") || p.equals("POTATO") || p.equals("MOBILE");
            Config vk = Initializer.CONFIG;
            vk.advCulling = low ? 1 : 2;
            vk.entityCulling = getBool("entityCulling");
            vk.textureAnimations = getBool("textureAnimations");
            boolean ao = mc.options.ambientOcclusion().get();
            if (!ao) vk.ambientOcclusion = LightMode.FLAT;
            else if (vk.ambientOcclusion == LightMode.FLAT) vk.ambientOcclusion = LightMode.SMOOTH;
            vk.write();
            if (mc.levelRenderer != null) mc.levelRenderer.allChanged();
        } catch (Throwable t) {
            Initializer.LOGGER.warn("Could not apply Riftoptimizer preset", t);
        }
    }
}
