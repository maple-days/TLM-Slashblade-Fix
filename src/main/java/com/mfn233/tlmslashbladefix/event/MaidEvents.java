package com.mfn233.tlmslashbladefix.event;

import com.github.tartaricacid.touhoulittlemaid.api.AbstractEntityMaid;
import com.github.tartaricacid.touhoulittlemaid.api.event.InteractMaidEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mfn233.tlmslashbladefix.ModConfig;
import com.mfn233.tlmslashbladefix.compat.MaidCombat;
import com.mfn233.tlmslashbladefix.compat.SlashBladeHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * 事件入口：禁用木棍调整 + 清理旧 NBT。
 */
public class MaidEvents {

    /**
     * 车万女仆自带的 {@code SlashBladeEvent} 监听的是同一个 {@link InteractMaidEvent}（默认优先级）。
     * 这里用 HIGHEST 抢在它前面，取消后它收不到（它没有声明 receiveCanceled）。
     * 只在「女仆手里真的有拔刀剑」时取消，避免影响木棍的其他交互。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onInteractMaid(InteractMaidEvent event) {
        if (!ModConfig.disableStickAdjust) {
            return;
        }
        EntityPlayer player = event.getPlayer();
        if (player == null || !player.isSneaking()) {
            return;
        }
        if (event.getStack().getItem() != Items.STICK) {
            return;
        }
        AbstractEntityMaid maid = event.getMaid();
        if (maid == null) {
            return;
        }
        if (SlashBladeHelper.isSlashBlade(maid.getHeldItemMainhand())
                || SlashBladeHelper.isSlashBlade(maid.getHeldItemOffhand())) {
            event.setCanceled(true);
        }
    }

    /**
     * 每秒扫一遍玩家背包，把旧入口（调整值恰好是 -1.5 / -5.5 / 2.5 的）留下的 adjustX/Y/Z 删掉。
     * 客户端和服务器各跑一次，所以两端显示都会恢复正常，且服务端持久化也被清掉。
     */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (!ModConfig.cleanupLegacyTags || event.phase != TickEvent.Phase.END) {
            return;
        }
        EntityPlayer player = event.player;
        if (player == null || player.world == null) {
            return;
        }
        if (player.ticksExisted % 20 != 0) {
            return;
        }
        cleanup(player.inventory.mainInventory);
        cleanup(player.inventory.offHandInventory);
    }

    private static void cleanup(NonNullList<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) {
            SlashBladeHelper.stripLegacyAdjustTags(stacks.get(i));
        }
    }

    /**
     * 女仆的右键 + SA 状态机（服务端逻辑，见 {@link MaidCombat}）。
     * LivingUpdateEvent 在 EntityLivingBase.onUpdate 中触发，客户端和服务端各一次。
     */
    @SubscribeEvent
    public void onMaidLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (entity == null || entity.world == null || entity.world.isRemote) {
            return;
        }
        // 把被代理吸引的仇恨还原到女仆（在实体自己的 AI 运行之前，每只生物都检查）
        MaidCombat.fixProxyAggro(entity);
        if (entity instanceof EntityMaid) {
            MaidCombat.tick((EntityMaid) entity);
        }
    }
}
