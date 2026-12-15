package com.mfn233.tlmslashbladefix;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import zone.rong.mixinbooter.ILateMixinLoader;

import java.util.Collections;
import java.util.List;

/**
 * 向 Cleanroom 自带的 mixinbooter 注册本 mod 的 mixin 配置。
 *
 * <p>与 Slashblade-RenderPatcher 一致：Cleanroom 上不读清单里的 MixinConfigs，
 * 需要实现 {@link ILateMixinLoader} 由 mixinbooter 在 mod 加载阶段发现并注册。
 */
public class TLMSlashBladeFixMixinLoader implements ILateMixinLoader {

    private static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);
    private static final String MIXIN_CONFIG = "mixins.tlmslashbladefix.json";

    @Override
    public List<String> getMixinConfigs() {
        LOGGER.info("{} registering mixin config {}", Tags.MOD_NAME, MIXIN_CONFIG);
        return Collections.singletonList(MIXIN_CONFIG);
    }
}
