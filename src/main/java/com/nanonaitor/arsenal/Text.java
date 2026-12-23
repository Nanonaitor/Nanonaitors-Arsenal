package com.nanonaitor.arsenal;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Text in the player's language. The English stands in the code, names its line in the language files and is
 * the fallback: "Two-Handed" is text.nanonaitors_arsenal.two_handed. With values in it, %s takes them and %% is a percent sign.
 */
public final class Text {
    private Text() {}

    public static MutableComponent of(String english, Object... values) {
        return Component.translatableWithFallback("text.nanonaitors_arsenal." + english.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"), english, values);
    }
}
