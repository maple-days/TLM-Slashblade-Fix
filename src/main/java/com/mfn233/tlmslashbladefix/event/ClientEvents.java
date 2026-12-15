package com.mfn233.tlmslashbladefix.event;

import com.github.tartaricacid.touhoulittlemaid.capability.PowerHandler;
import com.github.tartaricacid.touhoulittlemaid.capability.PowerSerializer;
import com.github.tartaricacid.touhoulittlemaid.init.MaidItems;
import com.mfn233.tlmslashbladefix.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 客户端事件：Xaero 地图的死亡坐标兼容 + 可开关/可移动的 P 点 HUD。
 */
@SideOnly(Side.CLIENT)
public class ClientEvents {

    private static final ResourceLocation POWER_TEXTURE = new ResourceLocation("touhou_little_maid", "textures/entity/power_point.png");
    private static final String TLM_DEATH_POS_KEY = "message.touhou_little_maid.maid.death_pos";
    private static final Pattern COORDINATE_PATTERN = Pattern.compile("\\[x:(-?\\d+), y:(-?\\d+), z:(-?\\d+), dim:(-?\\d+)\\]");

    /**
     * 车万女仆的女仆死亡位置消息：JourneyMap 下点坐标会 /jm wpedit。
     * 这里在 Xaero's Minimap 存在时补上 Xaero 的「新建路径点」点击命令。
     *
     * <p>Xaero 1.12.2 的 ClientEvents 监听客户端发出的聊天消息，消息以
     * {@code xaero_waypoint_add:} 开头时拦截并解析成路径点，然后打开预填好的
     * 新建路径点界面。格式（按 : 切分）：
     * {@code xaero_waypoint_add:名字:缩写:x:y:z:颜色序号:是否指南针:朝向:世界}
     * 世界用 {@code External} 表示当前世界。
     */
    @SubscribeEvent
    public void onClientChat(ClientChatReceivedEvent event) {
        if (!ModConfig.xaeroDeathWaypoint) {
            return;
        }
        if (!Loader.isModLoaded("xaerominimap")) {
            return;
        }
        ITextComponent message = event.getMessage();
        if (!(message instanceof TextComponentTranslation)) {
            return;
        }
        if (!TLM_DEATH_POS_KEY.equals(((TextComponentTranslation) message).getKey())) {
            return;
        }
        List<ITextComponent> siblings = message.getSiblings();
        for (ITextComponent sibling : siblings) {
            if (!(sibling instanceof TextComponentString)) {
                continue;
            }
            Matcher matcher = COORDINATE_PATTERN.matcher(sibling.getUnformattedComponentText());
            if (matcher.matches()) {
                applyXaeroClick(sibling, matcher);
            }
        }
    }

    private static void applyXaeroClick(ITextComponent coordinate, Matcher matcher) {
        String x = matcher.group(1);
        String y = matcher.group(2);
        String z = matcher.group(3);
        // xaero_waypoint_add:<name>:<initials>:<x>:<y>:<z>:<colorIndex>:<rotation>:<yaw>:<world>
        String command = "xaero_waypoint_add:Maid:MD:" + x + ":" + y + ":" + z + ":0:false:0:External";
        ClickEvent click = new ClickEvent(ClickEvent.Action.RUN_COMMAND, command);
        HoverEvent hover = new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new TextComponentTranslation("message.tlmslashbladefix.maid.xaero_waypoint"));
        Style style = coordinate.getStyle();
        if (style.getClickEvent() == null) {
            style.setClickEvent(click);
            style.setHoverEvent(hover);
            coordinate.setStyle(style);
        } else {
            // 已有 JourneyMap 的点击命令：额外追加一个 Xaero 链接
            TextComponentString extra = new TextComponentString(" [Xaero]");
            Style extraStyle = extra.getStyle();
            extraStyle.setColor(TextFormatting.AQUA);
            extraStyle.setClickEvent(click);
            extraStyle.setHoverEvent(hover);
            extra.setStyle(extraStyle);
            coordinate.appendSibling(extra);
        }
    }

    /**
     * 手持御币时左上角的 P 点 HUD。原版由车万女仆的
     * {@code DrawPowerOverlayEvent} 画（位置固定、开关在它自己的配置里），
     * 这里在 {@link com.mfn233.tlmslashbladefix.mixin.MixinDrawPowerOverlayEvent}
     * 取消其绘制后由本方法按本 mod 的配置绘制。
     */
    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (!ModConfig.enablePowerHudOverride || !ModConfig.enablePowerHud) {
            return;
        }
        if (event.getType() != RenderGameOverlayEvent.ElementType.HOTBAR) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        if (player == null) {
            return;
        }
        ItemStack held = player.getHeldItemMainhand();
        if (held.getItem() != MaidItems.HAKUREI_GOHEI) {
            return;
        }
        PowerHandler powerHandler = player.getCapability(PowerSerializer.POWER_CAP, null);
        if (powerHandler == null) {
            return;
        }
        int x = ModConfig.powerHudX;
        int y = ModConfig.powerHudY;
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(0.8, 0.8, 0.8f);
        mc.renderEngine.bindTexture(POWER_TEXTURE);
        Gui.drawModalRectWithCustomSizedTexture(0, 0, 32, 0, 16, 16, 64, 64);
        GlStateManager.popMatrix();
        mc.fontRenderer.drawString(String.format("%s×%.2f", TextFormatting.BOLD, powerHandler.get()),
                13 + x, 2 + y, 0xffffff, true);
    }
}
