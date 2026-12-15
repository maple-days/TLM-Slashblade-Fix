package com.mfn233.tlmslashbladefix.client;

import com.mfn233.tlmslashbladefix.ModConfig;
import com.mfn233.tlmslashbladefix.Tags;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.IConfigElement;

import java.util.ArrayList;
import java.util.List;

/**
 * 游戏内配置界面：直接用 Forge 自带的 {@link GuiConfig}（支持分类展开、
 * 布尔开关、数字输入、默认/撤销按钮、滚轮滚动）。配置项直接从
 * {@link ModConfig} 持有的 {@link Configuration} 取，不手写控件。
 */
public class TlmFixConfigGui extends GuiConfig {

    public TlmFixConfigGui(GuiScreen parentScreen) {
        super(parentScreen, buildElements(), Tags.MOD_ID, false, false, Tags.MOD_NAME);
    }

    private static List<IConfigElement> buildElements() {
        List<IConfigElement> elements = new ArrayList<IConfigElement>();
        Configuration config = ModConfig.getConfiguration();
        if (config != null) {
            elements.addAll(new ConfigElement(config.getCategory("general")).getChildElements());
        }
        return elements;
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        ModConfig.saveAndSync();
    }
}
