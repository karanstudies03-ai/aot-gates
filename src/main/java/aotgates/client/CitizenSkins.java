package aotgates.client;

import aotgates.AotGates;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * 144 bundled skins (slim 3px-arm layout) plus any 64x64 slim-arm .png you drop into  .minecraft/config/aotgates/skins/
 * A citizen's skin is chosen from its UUID, so it never changes.
 */
public final class CitizenSkins {
    public static final int BUNDLED = 144;
    private static final List<ResourceLocation> SKINS = new ArrayList<>();
    private static boolean loaded = false;

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        for (int i = 0; i < BUNDLED; i++) {
            SKINS.add(ResourceLocation.fromNamespaceAndPath(AotGates.MOD_ID,
                    String.format("textures/entity/citizen/skin_%03d.png", i)));
        }
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("aotgates").resolve("skins");
        try {
            Files.createDirectories(dir);
            try (Stream<Path> files = Files.list(dir)) {
                files.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".png"))
                        .sorted()
                        .forEach(CitizenSkins::loadCustom);
            }
        } catch (IOException e) {
            System.err.println("[aotgates] could not read custom skins: " + e);
        }
    }

    private static void loadCustom(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage image = NativeImage.read(in);
            if (image.getWidth() != 64 || image.getHeight() != 64) {
                System.err.println("[aotgates] skipped " + file.getFileName() + " (must be 64x64)");
                image.close();
                return;
            }
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(AotGates.MOD_ID, "custom_skin/" + SKINS.size());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
            SKINS.add(id);
        } catch (Exception e) {
            System.err.println("[aotgates] could not load skin " + file.getFileName() + ": " + e);
        }
    }

    public static ResourceLocation forEntity(UUID uuid) {
        ensureLoaded();
        long h = uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits();
        int mixed = (int) (h ^ (h >>> 32));
        return SKINS.get(Math.floorMod(mixed, SKINS.size()));
    }

    private CitizenSkins() {}
}
