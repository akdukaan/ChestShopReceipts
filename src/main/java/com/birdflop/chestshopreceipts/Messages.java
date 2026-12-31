package com.birdflop.chestshopreceipts;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.Configuration;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

final class Messages {
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private final Map<String, String> messages = new HashMap<>();

    Messages(Configuration config, Logger logger) {
        Configuration defaults = Objects.requireNonNull(config.getDefaults());
        for (String key : Objects.requireNonNull(defaults.getConfigurationSection("messages")).getKeys(false)) {
            String path = "messages." + key;
            String message = Objects.requireNonNull(config.getString(path));
            try {
                MINI_MESSAGE.deserialize(message);
            } catch (ParsingException e) {
                logger.warning("Invalid " + path + " in config.yml, using the default: " + e.getMessage());
                message = defaults.getString(path, "");
            }
            messages.put(key, message);
        }
    }

    String raw(String key) {
        return Objects.requireNonNull(messages.get(key), key);
    }

    Component get(String key, TagResolver... placeholders) {
        return MINI_MESSAGE.deserialize(raw(key), placeholders);
    }

    void send(Audience audience, String key, TagResolver... placeholders) {
        if (!raw(key).isEmpty()) {
            audience.sendMessage(get(key, placeholders));
        }
    }
}
