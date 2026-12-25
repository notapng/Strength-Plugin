package de.notapng.strength;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

final class StrengthStore {

    private final Path file;
    private final Logger logger;
    private final YamlConfiguration data = new YamlConfiguration();

    // Fails on a broken file instead of silently overwriting it with an empty one
    StrengthStore(File file, Logger logger) throws IOException, InvalidConfigurationException {
        this.file = file.toPath();
        this.logger = logger;
        if (file.exists()) {
            data.load(file);
        }
    }

    OptionalInt get(UUID player) {
        String key = player.toString();
        return data.isInt(key) ? OptionalInt.of(data.getInt(key)) : OptionalInt.empty();
    }

    void set(UUID player, int strength) {
        data.set(player.toString(), strength);
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temp, data.saveToString(), StandardCharsets.UTF_8);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Could not save " + file, e);
        }
    }
}
