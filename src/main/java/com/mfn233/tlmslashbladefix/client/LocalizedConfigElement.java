package com.mfn233.tlmslashbladefix.client;

import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Property;

/**
 * Forge 的 {@link ConfigElement} 不翻译 {@code Configuration} 里的属性名/注释，
 * 这里包一层：显示名/提示从本 mod 的 lang 取
 * （{@code tlmslashbladefix.config.<属性名>.name/.comment}），没有翻译时回退到配置里的原文。
 *
 * <p>属性值读写仍走父类同一个 {@link Property}，保存逻辑不受影响。
 */
public class LocalizedConfigElement extends ConfigElement {

    private final String propertyName;

    public LocalizedConfigElement(Property prop) {
        super(prop);
        this.propertyName = prop.getName();
    }

    @Override
    public String getName() {
        String key = "tlmslashbladefix.config." + propertyName + ".name";
        return i18nOr(key, super.getName());
    }

    @Override
    public String getComment() {
        String key = "tlmslashbladefix.config." + propertyName + ".comment";
        return i18nOr(key, super.getComment());
    }

    /** I18n.format 在找不到 key 时会原样返回 key。 */
    private static String i18nOr(String key, String fallback) {
        String translated = I18n.format(key);
        return key.equals(translated) ? fallback : translated;
    }
}
