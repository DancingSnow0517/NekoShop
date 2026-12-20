package cn.dancingsnow.nekoshop.integration.kubejs.wrapper;

import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import dev.latvian.mods.kubejs.bindings.TextWrapper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.LiteralContents;

import javax.annotation.Nullable;

/**
 * KubeJS TypeWrapper for NekoShop text fields ({@code name}, {@code description}, {@code lockHint}).
 * <ul>
 *     <li>Passing a plain JS {@code string} generates a translatable component with the builder's auto key and the string as fallback.</li>
 *     <li>Passing a {@link Component} (e.g. {@code Text.gold('...')}, {@code Component.translatable(...)}) or JSON component object uses it directly.</li>
 * </ul>
 */
public final class ShopText {
    public static final ShopText EMPTY = new ShopText(Component.empty(), null);

    @Nullable
    private final Component component;
    @Nullable
    private final String fallbackText;

    private ShopText(@Nullable Component component, @Nullable String fallbackText) {
        this.component = component;
        this.fallbackText = fallbackText;
    }

    public static ShopText wrap(@Nullable Object o) {
        if (o == null) {
            return EMPTY;
        }
        if (o instanceof ShopText st) {
            return st;
        }
        if (o instanceof Component c) {
            return new ShopText(c, null);
        }
        if (o instanceof CharSequence cs) {
            return new ShopText(null, cs.toString());
        }
        return new ShopText(TextWrapper.of(o), null);
    }

    public Component resolve(String autoTranslationKey) {
        if (component != null) {
            // Single-node literal component (e.g. Text.lightPurple('...'), Text.of('...').color('#FF66CC')):
            // keep its exact Style while still making it localizable under the auto translation key.
            if (component.getSiblings().isEmpty() && component.getContents() instanceof LiteralContents lit) {
                if (lit.text().isBlank()) {
                    return Component.empty();
                }
                return Component.translatableWithFallback(autoTranslationKey, lit.text()).setStyle(component.getStyle());
            }
            return ShopTextUtil.nonNull(component);
        }
        if (fallbackText == null || fallbackText.isBlank()) {
            return Component.empty();
        }
        return Component.translatableWithFallback(autoTranslationKey, fallbackText);
    }
}
