package com.mfn233.tlmslashbladefix;

import com.mfn233.tlmslashbladefix.event.MaidEvents;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * TLM-Slashblade-Fix：让 1.12.2 的车万女仆正确使用拔刀剑。
 *
 * <p>三件事：
 * <ul>
 *     <li>女仆持刀时用固定偏移渲染（不写拔刀剑 NBT），见 {@code MixinItemRendererBaseWeapon}；</li>
 *     <li>禁用「潜行 + 木棍右击女仆」那个会把 adjustX/Y/Z 写进拔刀剑 NBT 的旧入口，并清掉被写过的残留；</li>
 *     <li>女仆攻击时复现玩家左键的拔刀剑连段（不处理右键 / SA），见 {@code SlashBladeHelper}。</li>
 * </ul>
 */
@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION,
        dependencies = "required-after:touhou_little_maid;required-after:flammpfeil.slashblade",
        acceptableRemoteVersions = "*",
        guiFactory = "com.mfn233.tlmslashbladefix.client.GuiFactory")
public class TLMSlashBladeFix {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ModConfig.load(event.getSuggestedConfigurationFile());
        MinecraftForge.EVENT_BUS.register(new MaidEvents());
        if (event.getSide() == Side.CLIENT) {
            // 客户端专用事件（Xaero 死亡坐标点击、P 点 HUD）只在客户端注册
            MinecraftForge.EVENT_BUS.register(new com.mfn233.tlmslashbladefix.event.ClientEvents());
            // 客户端命令 /tlmslashbladefix config 打开配置界面
            net.minecraftforge.client.ClientCommandHandler.instance.registerCommand(
                    new com.mfn233.tlmslashbladefix.client.CommandTlmFix());
        }
        LOGGER.info("{} loaded: maid SlashBlade compat is active", Tags.MOD_NAME);
    }
}
