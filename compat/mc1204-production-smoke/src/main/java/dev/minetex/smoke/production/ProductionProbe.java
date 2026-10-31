package dev.minetex.smoke.production;

import dev.minetex.smoke.SmokeStartup;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.jar.JarFile;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.versions.forge.ForgeVersion;

/** Proves production SRG mode and identifies the artifact actually discovered by Forge. */
public final class ProductionProbe {
    private static boolean verified;

    private ProductionProbe() {}

    public static boolean verify(Minecraft minecraft) {
        if (verified) {
            return true;
        }
        if (!SmokeStartup.isReady(minecraft) || minecraft.getOverlay() != null) {
            return false;
        }
        require(FMLLoader.isProduction(), "Forge must report a production runtime");
        require("srg".equals(FMLLoader.getNaming()), "Forge naming must be srg");
        String gameVersion = SharedConstants.getCurrentVersion().getId();
        String forgeVersion = ForgeVersion.getVersion();
        JsonObject expected = expectedTarget();
        require(expected.get("minecraft").getAsString().equals(gameVersion),
                "unexpected running Minecraft: " + gameVersion);
        String combinedVersion = gameVersion + "-" + forgeVersion;
        require(expected.get("forge").getAsString().equals(combinedVersion),
                "unexpected running Forge: " + combinedVersion);
        require(combinedVersion.equals(FMLLoader.versionInfo().mcAndForgeVersion()),
                "Forge loader version metadata must match the running target");
        ModList mods = ModList.get();
        require(mods != null, "Forge ModList must exist");
        require(mods.getModObjectById(ProductionSmokeMod.MOD_ID).orElse(null)
                        instanceof ProductionSmokeMod,
                "production fixture must be constructed as an ordinary Forge mod");
        require(mods.getModContainerById("minetex").isPresent(), "MineTeX must be loaded");
        var info = mods.getModFileById("minetex");
        require(info != null, "Forge must expose MineTeX's loaded ModFile");
        try {
            Path artifact = info.getFile().getFilePath().toRealPath();
            require(artifact.getFileSystem().equals(FileSystems.getDefault())
                            && Files.isRegularFile(artifact)
                            && artifact.getFileName().toString().endsWith(".jar"),
                    "loaded MineTeX must be a physical JAR, not classes or a virtual path: " + artifact);
            try (JarFile jar = new JarFile(artifact.toFile())) {
                require(jar.getEntry("META-INF/mods.toml") != null,
                        "loaded MineTeX artifact must contain its Forge mod metadata");
            }
            String hash = sha256(artifact);
            String configuredScreenshot = System.getProperty("minetex.smoke.screenshot");
            require(configuredScreenshot != null && !configuredScreenshot.isBlank(),
                    "production screenshot destination must be supplied");
            Path screenshot = Path.of(configuredScreenshot);
            require(screenshot.isAbsolute(), "production screenshot destination must be absolute");
            Path report = screenshot.resolveSibling("forge-srg-runtime.json");
            JsonObject evidence = new JsonObject();
            evidence.addProperty("minecraft", gameVersion);
            evidence.addProperty("forge", gameVersion + "-" + forgeVersion);
            evidence.addProperty("production", FMLLoader.isProduction());
            evidence.addProperty("naming", FMLLoader.getNaming());
            evidence.addProperty("artifact_sha256", hash);
            evidence.addProperty("artifact_path", artifact.toString());
            Files.createDirectories(report.getParent());
            Files.writeString(report, new GsonBuilder().setPrettyPrinting().create().toJson(evidence) + "\n");
            System.out.println("MINETEX_PRODUCTION_SMOKE runtime=production naming=srg artifact="
                    + artifact + " sha256=" + hash + " report=" + report);
            verified = true;
            return true;
        } catch (IOException | NoSuchAlgorithmException exception) {
            throw new IllegalStateException("MINETEX_PRODUCTION_SMOKE cannot identify loaded artifact", exception);
        }
    }

    private static JsonObject expectedTarget() {
        try (InputStream input = ProductionSmokeMod.class.getResourceAsStream("/minetex-production-target.json")) {
            require(input != null, "fixture must embed its exact expected target");
            JsonElement document = new JsonParser().parse(new InputStreamReader(input, StandardCharsets.UTF_8));
            require(document.isJsonObject(), "fixture target must be a JSON object");
            JsonObject expected = document.getAsJsonObject();
            require(expected.size() == 2, "fixture target must contain only Minecraft and Forge versions");
            for (String name : new String[] {"minecraft", "forge"}) {
                require(expected.has(name) && expected.get(name).isJsonPrimitive()
                                && expected.getAsJsonPrimitive(name).isString(),
                        "fixture target must contain a string " + name);
            }
            return expected;
        } catch (IOException exception) {
            throw new IllegalStateException("MINETEX_PRODUCTION_SMOKE cannot read fixture target", exception);
        }
    }

    private static String sha256(Path artifact) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(artifact)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                digest.update(buffer, 0, count);
            }
        }
        StringBuilder hash = new StringBuilder(64);
        for (byte value : digest.digest()) {
            hash.append(Character.forDigit((value >>> 4) & 15, 16));
            hash.append(Character.forDigit(value & 15, 16));
        }
        return hash.toString();
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new IllegalStateException("MINETEX_PRODUCTION_SMOKE FAIL: " + description);
        }
    }
}
