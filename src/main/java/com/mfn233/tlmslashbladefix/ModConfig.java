package com.mfn233.tlmslashbladefix;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

/**
 * 配置文件。默认值就是实测可用的一组（来自车万女仆自带的木棍调整值）：
 * adjustX = -1.5, adjustY = -5.5, adjustZ = 2.5。
 *
 * <p>配置界面（Forge 自带的 {@code GuiConfig}）直接读写这里的
 * {@link Configuration}，关界面时调用 {@link #saveAndSync()} 写盘并刷新静态字段。
 */
public final class ModConfig {

    /** 女仆手持拔刀剑时的位置偏移，单位与拔刀剑 NBT 的 adjustX/Y/Z 相同。 */
    public static float maidAdjustX = -1.5F;
    public static float maidAdjustY = -5.5F;
    public static float maidAdjustZ = 2.5F;

    /**
     * 女仆副手拔刀剑「背在背上」（LayerSlashBlade.renderBack 的 standby 渲染）的偏移。
     * 默认和手持偏移相同（用户实测推测一致）。
     */
    public static float maidBackAdjustX = -1.5F;
    public static float maidBackAdjustY = -5.5F;
    public static float maidBackAdjustZ = 2.5F;

    /** 是否修正女仆手持拔刀剑的位置。 */
    public static boolean fixMaidRender = true;
    /** 是否禁用「潜行 + 木棍右击女仆」这一旧入口。 */
    public static boolean disableStickAdjust = true;
    /** 是否自动清除被旧入口写进拔刀剑的 adjustX/Y/Z（仅当值正好是旧入口写入的三个数）。 */
    public static boolean cleanupLegacyTags = true;
    /** 女仆攻击时是否复现玩家左键的拔刀剑连段效果。 */
    public static boolean enableMaidAttack = true;
    /** 女仆双刀流：主副手各一把拔刀剑时，按键位复现拔刀剑的 Force 连段与副手换手攻击。 */
    public static boolean enableMaidDualWield = true;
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

    /** 女仆手里的妖刀（拔刀剑的 SwordType.Bewitched）用女仆自己的经验（TLM 的 EXP 数值）自我修补。 */
    public static boolean maidBladeExpRepair = true;
    /** 自我修补的触发间隔（tick）；拔刀剑原版妖刀修复是每 20 tick 一次。 */
    public static int maidBladeExpRepairIntervalTicks = 20;
    /** 每次修补消耗的女仆经验点数（拔刀剑原版普通妖刀一次消耗 10 点经验）。 */
    public static int maidBladeExpRepairExpCost = 10;

    private static Configuration configuration;

    private ModConfig() {
    }

    public static void load(File file) {
        configuration = new Configuration(file);
        configuration.load();
        readValues(configuration);
        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    /** 配置界面（GuiConfig）改完值后由界面调用：写盘并刷新静态字段。 */
    public static void saveAndSync() {
        if (configuration != null) {
            readValues(configuration);
            configuration.save();
        }
    }

    /** 当前持有的 Forge 配置对象（配置界面用）。 */
    public static Configuration getConfiguration() {
        return configuration;
    }

    private static void readValues(Configuration config) {
        final String general = "general";

        fixMaidRender = config.getBoolean("fixMaidRender", general, true,
                "Render the SlashBlade on a TLM maid using a dedicated offset (does not modify the blade NBT).");
        disableStickAdjust = config.getBoolean("disableStickAdjust", general, true,
                "Disable the old TLM entry: sneak + stick right-click on a maid wrote adjustX/Y/Z into the SlashBlade NBT.");
        cleanupLegacyTags = config.getBoolean("cleanupLegacyTags", general, true,
                "Remove adjustX/Y/Z from SlashBlades when the values are exactly the ones the old TLM entry wrote.");
        enableMaidAttack = config.getBoolean("enableMaidAttack", general, true,
                "Maid attacks with a SlashBlade follow the player's left-click flow.");
        enableMaidDualWield = config.getBoolean("enableMaidDualWield", general, true,
                "Dual-wield: when the maid holds a SlashBlade in each hand, use SlashBlade's offhand mechanics (Force combo chain, offhand blade strikes on Force1/Force2/Force6).");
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

        maidBladeExpRepair = config.getBoolean("maidBladeExpRepair", general, true,
                "Let a maid's Bewitched (youkai) SlashBlade repair itself with the maid's own EXP, mirroring SlashBlade's self-repair.");
        maidBladeExpRepairIntervalTicks = config.getInt("maidBladeExpRepairIntervalTicks", general, 20, 1, 72000,
                "Ticks between repair steps (SlashBlade's own self-repair runs every 20 ticks).");
        maidBladeExpRepairExpCost = config.getInt("maidBladeExpRepairExpCost", general, 10, 2, 72000,
                "Maid EXP points consumed per repair step (SlashBlade uses 10 XP points for 1 durability; broken blade uses 1 XP level, approximated by this value).");

        maidAdjustX = config.getFloat("maidAdjustX", general, -1.5F, -100.0F, 100.0F,
                "Maid hand offset X (raw SlashBlade NBT unit).");
        maidAdjustY = config.getFloat("maidAdjustY", general, -5.5F, -100.0F, 100.0F,
                "Maid hand offset Y (raw SlashBlade NBT unit).");
        maidAdjustZ = config.getFloat("maidAdjustZ", general, 2.5F, -100.0F, 100.0F,
                "Maid hand offset Z (raw SlashBlade NBT unit).");

        maidBackAdjustX = config.getFloat("maidBackAdjustX", general, -1.5F, -100.0F, 100.0F,
                "Offhand blade-on-back offset X (LayerSlashBlade.renderBack, raw SlashBlade NBT unit).");
        maidBackAdjustY = config.getFloat("maidBackAdjustY", general, -5.5F, -100.0F, 100.0F,
                "Offhand blade-on-back offset Y (raw SlashBlade NBT unit).");
        maidBackAdjustZ = config.getFloat("maidBackAdjustZ", general, 2.5F, -100.0F, 100.0F,
                "Offhand blade-on-back offset Z (raw SlashBlade NBT unit).");
    }
}
