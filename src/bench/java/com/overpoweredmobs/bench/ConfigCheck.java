package com.overpoweredmobs.bench;

import com.overpoweredmobs.OverpoweredMobs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class ConfigCheck {
    private ConfigCheck() {}

    private static int command(CommandSourceStack admin, String command) {
        int[] result = {-1};
        admin.getServer().getCommands().performPrefixedCommand(
            admin.withCallback((success, value) -> result[0] = value), "opm " + command);
        return result[0];
    }

    static void run(GameTestHelper test, CommandSourceStack admin) {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("overpoweredmobs.json");
        try {
            // Only exercise the private GameTest fixture created by the smoke task.
            Path root = Path.of(System.getProperty("opm.bench.jar")).toRealPath().getParent().getParent();
            if (!path.toRealPath().startsWith(root.resolve("smoke-run"))) {
                throw new IllegalStateException("Refusing to alter config outside the smoke run");
            }
            String original = Files.readString(path);
            try {
                test.assertTrue(command(admin, "set zombie health 2.75") == 1, "Config save failed");
                String saved = Files.readString(path);
                for (boolean startup : new boolean[]{false, true}) {
                    String broken = "{\"recoverable\":\"keep me\",";
                    Files.writeString(path, broken);
                    if (startup) OverpoweredMobs.setConfig(null);
                    test.assertTrue(command(admin, "reload") == 0, "Malformed config accepted");
                    var fallback = OverpoweredMobs.getConfig();
                    double health = fallback.getEffectiveFor("minecraft:zombie").healthMultiplier();
                    boolean mode = fallback.isTestMode();
                    test.assertTrue(command(admin, "test") == 0 && command(admin, "set zombie health 7") == 0,
                        "A command overwrote a malformed config");
                    test.assertTrue(Files.readString(path).equals(broken) && fallback.isTestMode() == mode
                        && fallback.getEffectiveFor("minecraft:zombie").healthMultiplier() == health,
                        "Failed command changed disk or in-memory settings");
                }
                Files.writeString(path, saved);
                test.assertTrue(command(admin, "reload") == 1
                    && OverpoweredMobs.getConfig().getEffectiveFor("minecraft:zombie").healthMultiplier() == 2.75,
                    "Reload did not replace defaults from disk");
                test.assertTrue(command(admin, "set zombie health 3") == 1, "Writes stayed blocked after recovery");
                Files.writeString(path, "{");
                test.assertTrue(command(admin, "reload") == 0 && command(admin, "reset") == 1
                    && command(admin, "set zombie health 2.75") == 1, "Explicit reset failed");
            } finally {
                Files.writeString(path, original);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
