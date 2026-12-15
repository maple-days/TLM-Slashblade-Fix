package com.mfn233.tlmslashbladefix;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

/**
 * 配置文件。默认值就是实测可用的一组（来自车万女仆自带的木棍调整值）：
 * adjustX = -1.5, adjustY = -5.5, adjustZ = 2.5。
 */
public final class ModConfig {

    /** 女仆手持拔刀剑时的位置偏移，单位与拔刀剑 NBT 的 adjustX/Y/Z 相同。 */
    public static float maidAdjustX = -1.5F;
    public static float maidAdjustY = -5.5F;
    public static float maidAdjustZ = 2.5F;

    /** 是否修正女仆手持拔刀剑的位置。 */
    public static boolean fixMaidRender = true;
    /** 是否禁用「潜行 + 木棍右击女仆」这一旧入口。 */
    public static boolean disableStickAdjust = true;
    /** 是否自动清除被旧入口写进拔刀剑的 adjustX/Y/Z（仅当值正好是旧入口写入的三个数）。 */
    public static boolean cleanupLegacyTags = true;
    /** 女仆攻击时是否复现玩家左键的拔刀剑连段效果。 */
    public static boolean enableMaidAttack = true;
    /** 女仆在战斗中是否模拟右键（右键连段 + 蓄力放 SA）。 */
    public static boolean enableMaidRightClick = true;
    /** 女仆放完 SA 后，下一次右键的间隔（tick）。 */
    public static int maidRightClickCooldownTicks = 40;

    /** 女仆死亡位置消息在 Xaero's Minimap 下额外提供「新建路径点」点击（JourneyMap 兼容的补充）。 */
    public static boolean xaeroDeathWaypoint = true;

    /** 是否由本 mod 接管手持御币时的 P 点 HUD（关闭则恢复车万女仆原本固定位置的绘制）。 */
    public static boolean enablePowerHudOverride = true;
    /** 接管后是否显示 P 点 HUD。 */
    public static boolean enablePowerHud = true;
    /** P 点 HUD 的位置：GUI 缩放后的坐标（像素），0,0 为左上角，和原版一致。 */
    public static int powerHudX = 0;
    public static int powerHudY = 0;

    /** 祭坛上的物品改为直接 Items 渲染（绕开 1.12.2 的 EntityItem + RenderManager.renderEntity 路径）。 */
    public static boolean directAltarItemRender = true;

    private ModConfig() {
    }

    public static void load(File file) {
        Configuration config = new Configuration(file);
        config.load();
        final String general = "general";

        fixMaidRender = config.getBoolean("fixMaidRender", general, true,
                "Render the SlashBlade on a TLM maid using a dedicated offset (does not modify the blade NBT).");
        disableStickAdjust = config.getBoolean("disableStickAdjust", general, true,
                "Disable the old TLM entry: sneak + stick right-click on a maid wrote adjustX/Y/Z into the SlashBlade NBT.");
        cleanupLegacyTags = config.getBoolean("cleanupLegacyTags", general, true,
                "Remove adjustX/Y/Z from SlashBlades when the values are exactly the ones the old TLM entry wrote.");
        enableMaidAttack = config.getBoolean("enableMaidAttack", general, true,
                "Maid attacks with a SlashBlade follow the player's left-click flow.");
        enableMaidRightClick = config.getBoolean("enableMaidRightClick", general, true,
                "Maid in combat emulates a player right-click with a SlashBlade: right-click combo, then charge and release SA.");
        maidRightClickCooldownTicks = config.getInt("maidRightClickCooldownTicks", general, 40, 1, 72000,
                "Ticks between a released SA and the next emulated right-click.");

        xaeroDeathWaypoint = config.getBoolean("xaeroDeathWaypoint", general, true,
                "Add a Xaero's Minimap waypoint click command to the maid death-position message (when Xaero's Minimap is installed).");
        enablePowerHudOverride = config.getBoolean("enablePowerHudOverride", general, true,
                "Take over the P-point HUD shown while holding the Gohei (suppress TLM's fixed-position one; set false to restore TLM's own drawing).");
        enablePowerHud = config.getBoolean("enablePowerHud", general, true,
                "Show the P-point HUD (only used when enablePowerHudOverride is true).");
        powerHudX = config.getInt("powerHudX", general, 0, -10000, 10000,
                "P-point HUD X position in scaled GUI pixels (0 = left edge).");
        powerHudY = config.getInt("powerHudY", general, 0, -10000, 10000,
                "P-point HUD Y position in scaled GUI pixels (0 = top edge).");
        directAltarItemRender = config.getBoolean("directAltarItemRender", general, true,
                "Render the item on the maid's altar directly with RenderItem instead of the cached EntityItem path.");

        maidAdjustX = config.getFloat("maidAdjustX", general, -1.5F, -100.0F, 100.0F,
                "Maid hand offset X (raw SlashBlade NBT unit).");
        maidAdjustY = config.getFloat("maidAdjustY", general, -5.5F, -100.0F, 100.0F,
                "Maid hand offset Y (raw SlashBlade NBT unit).");
        maidAdjustZ = config.getFloat("maidAdjustZ", general, 2.5F, -100.0F, 100.0F,
                "Maid hand offset Z (raw SlashBlade NBT unit).");

        if (config.hasChanged()) {
            config.save();
        }
    }
}
