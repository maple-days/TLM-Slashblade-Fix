package com.mfn233.tlmslashbladefix.client;

import com.mfn233.tlmslashbladefix.ModConfig;
import com.mfn233.tlmslashbladefix.Tags;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.IConfigElement;

import java.util.ArrayList;
import java.util.List;

/**
 * 游戏内配置界面：直接用 Forge 自带的 {@link GuiConfig}（支持分类展开、
 * 布尔开关、数字输入、默认/撤销按钮、滚轮滚动）。配置项直接从
 * {@link ModConfig} 持有的 {@link Configuration} 取，不手写控件。
 *
 * <p>属性名与注释用 {@link LocalizedConfigElement} 包了一层，走本 mod 的 lang；
 * 标题用 {@code tlmslashbladefix.config.title}（缺翻译时用 mod 名）。
 */
public class TlmFixConfigGui extends GuiConfig {

    public TlmFixConfigGui(GuiScreen parentScreen) {
        super(parentScreen, buildElements(), Tags.MOD_ID, false, false, title());
    }

    private static String title() {
        String key = "tlmslashbladefix.config.title";
        String translated = I18n.format(key);
        return key.equals(translated) ? Tags.MOD_NAME : translated;
    }

    private static List<IConfigElement> buildElements() {
        List<IConfigElement> elements = new ArrayList<IConfigElement>();
        Configuration config = ModConfig.getConfiguration();
        if (config != null) {
            for (Property prop : config.getCategory("general").getOrderedValues()) {
                LocalizedConfigElement element = new LocalizedConfigElement(prop);
                if (element.showInGui()) {
                    elements.add(element);
                }
            }
        }
        return elements;
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        ModConfig.saveAndSync();
    }
}
