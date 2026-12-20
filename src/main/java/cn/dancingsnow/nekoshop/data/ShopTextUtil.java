package cn.dancingsnow.nekoshop.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

public final class ShopTextUtil {
    private ShopTextUtil() {
    }

    public static boolean isEmpty(@Nullable Component component) {
        return component == null
                || (component.getContents() == ComponentContents.EMPTY && component.getSiblings().isEmpty());
    }

    public static Component nonNull(@Nullable Component component) {
        return component == null ? Component.empty() : component;
    }

    public static Component parseComponent(JsonObject obj, String key, Component fallback) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        JsonElement el = obj.get(key);
        if (el.isJsonPrimitive()) {
            String raw = el.getAsString();
            return raw.isBlank() ? fallback : Component.translatable(raw);
        }
        try {
            Component parsed = Component.Serializer.fromJson(el);
            return parsed != null ? parsed : fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    /**
     * Generates a standardized translation key:
     * {@code nekoshop.<namespace>.<type>.<path>[.<suffix>]}
     * For example: {@code kubejs:special} + {@code "category"} -> {@code nekoshop.kubejs.category.special}
     */
    public static String autoTranslationKey(ResourceLocation id, String type, @Nullable String suffix) {
        String normalizedPath = id.getPath().replace('/', '.');
        if (suffix == null || suffix.isBlank()) {
            return "nekoshop." + id.getNamespace() + "." + type + "." + normalizedPath;
        }
        return "nekoshop." + id.getNamespace() + "." + type + "." + normalizedPath + "." + suffix;
    }
}
