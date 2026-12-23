package com.nanonaitor.arsenal;

import java.util.Locale;
import net.minecraft.util.text.translation.I18n;

/**
 * Text in the player's language. The English stands in the code, names its line in the language files and is
 * the fallback: "Two-Handed" is text.nanonaitors_arsenal.two_handed. With values in it, %s takes them and %% is a percent sign.
 */
@SuppressWarnings("deprecation")
public final class Text {
    private Text() {}

    public static String key(String english) {
        return "text.nanonaitors_arsenal." + english.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
    }

    public static String of(String english, Object... values) {
        String key = key(english), line = I18n.canTranslate(key) ? I18n.translateToLocal(key) : english;
        return values.length == 0 ? line : String.format(line, values);
    }
}
