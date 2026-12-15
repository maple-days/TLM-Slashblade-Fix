package com.mfn233.tlmslashbladefix.compat;

import com.github.tartaricacid.touhoulittlemaid.api.IMaidTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mfn233.tlmslashbladefix.ModConfig;
import mods.flammpfeil.slashblade.ability.StylishRankManager;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.item.ItemSlashBlade.ComboSequence;
import mods.flammpfeil.slashblade.item.ItemSlashBlade.SwordType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

/**
 * 与拔刀剑（1.12.2 r33）的对接。
 *
 * <p>注意：这里的实现针对 1.12.2 的拔刀剑（NBT + TagPropertyAccessor 体系），
 * 不是高版本重构后的 Capability / AttackManager 体系。
 */
public final class SlashBladeHelper {

    /** 车万女仆 1.2.5 的 SlashBladeEvent 写进拔刀剑 NBT 的三个数（原样引用，用作识别残留）。 */
    public static final float LEGACY_ADJUST_X = -1.5F;
    public static final float LEGACY_ADJUST_Y = -5.5F;
    public static final float LEGACY_ADJUST_Z = 2.5F;

    private static final ResourceLocation ATTACK_TASK_UID = new ResourceLocation("touhou_little_maid", "attack");

    private SlashBladeHelper() {
    }

    public static boolean isSlashBlade(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof ItemSlashBlade;
    }

    /**
     * 清除旧入口写进拔刀剑的 adjustX/Y/Z —— 只有三个值都恰好等于旧入口写入值时才会删，
     * 避免误伤玩家用拔刀剑本身机制调过的位置。
     */
    public static void stripLegacyAdjustTags(ItemStack stack) {
        if (!isSlashBlade(stack) || !stack.hasTagCompound()) {
            return;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey("adjustX") || !tag.hasKey("adjustY") || !tag.hasKey("adjustZ")) {
            return;
        }
        if (Math.abs(tag.getFloat("adjustX") - LEGACY_ADJUST_X) < 1.0E-4F
                && Math.abs(tag.getFloat("adjustY") - LEGACY_ADJUST_Y) < 1.0E-4F
                && Math.abs(tag.getFloat("adjustZ") - LEGACY_ADJUST_Z) < 1.0E-4F) {
            tag.removeTag("adjustX");
            tag.removeTag("adjustY");
            tag.removeTag("adjustZ");
        }
    }

    /**
     * 女仆攻击（{@code EntityMaid.attackEntityAsMob}）之后调用。
     *
     * <p>复现的是玩家左键的连段流程（{@code ItemSlashBlade.onLeftClickEntity}）：
     * 推进 ComboSequence、写 LastActionTime、清目标的无敌时间（让连段能连续命中），
     * 并对右键/SA 不做事。
     *
     * <p>高版本的 {@code AttackManager.doSlash} 在这里不存在，1.12.2 里
     * {@code ItemSlashBlade#doSlashBladeAttack(ItemStack, EntityLivingBase, ComboSequence)}
     * 才是能吃 EntityLivingBase 的斩击入口（玩家左键的默认分支也是它）。
     */
    public static void onMaidAttack(EntityMaid maid, Entity target) {
        if (!ModConfig.enableMaidAttack) {
            return;
        }
        ItemStack stack = maid.getHeldItemMainhand();
        if (!isSlashBlade(stack)) {
            return;
        }
        IMaidTask task = maid.getTask();
        if (task == null || !ATTACK_TASK_UID.equals(task.getUid())) {
            return;
        }

        ItemSlashBlade blade = (ItemSlashBlade) stack.getItem();
        NBTTagCompound tag = ItemSlashBlade.getItemTagCompound(stack);
        ComboSequence current = ItemSlashBlade.getComboSequence(tag);
        ComboSequence next = nextCombo(maid, stack, blade, tag, current);

        ItemSlashBlade.setComboSequence(tag, next);
        ItemSlashBlade.LastActionTime.set(tag, Long.valueOf(maid.world.getTotalWorldTime()));

        if (target instanceof EntityLivingBase) {
            // 玩家左键最后会清目标的无敌时间，连段依赖这个
            ((EntityLivingBase) target).hurtResistantTime = 0;
        }

        switch (next) {
            case Force5:
            case Force6:
            case SSlashBlade:
                // 玩家流程里这几个连段会调 doSlashBladeAttack 打出斩击波
                blade.doSlashBladeAttack(stack, maid, next);
                break;
            default:
                // 其余左键分支默认播放挥砍音效
                maid.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 1.0F);
                break;
        }
    }

    /**
     * 玩家左键的「下一连段」逻辑（{@code getNextComboSeq}），去掉了依赖 EntityPlayer 的分支。
     * 地面连段按 1.12.2 的字节码逐项对应；空中/跳跃的特殊连段需要玩家自身的 SB.MCS 数据，这里不处理。
     */
    private static ComboSequence nextCombo(EntityLivingBase maid, ItemStack stack, ItemSlashBlade blade,
                                           NBTTagCompound tag, ComboSequence current) {
        if (ItemSlashBlade.hasScabbardInOffhand(maid)) {
            return ComboSequence.None;
        }
        if (blade.getSwordType(stack).contains(SwordType.NoScabbard)) {
            return ComboSequence.None;
        }
        switch (current) {
            case Saya1:
                return ComboSequence.Saya2;
            case Saya2: {
                long now = maid.world.getTotalWorldTime();
                long last = ItemSlashBlade.LastActionTime.get(tag);
                int rank = StylishRankManager.getStylishRank(maid);
                double reset = ComboSequence.Saya2.comboResetTicks * 0.4D;
                if (rank >= 5 && (double) (now - last) >= reset) {
                    return ComboSequence.SIai;
                }
                return ComboSequence.Battou;
            }
            case Kiriage:
                // 玩家在这里会按 SB.MCS 的第 5 位决定 Kiriorosi / Saya1；女仆没有玩家数据，取 Saya1
                return ComboSequence.Saya1;
            case RapidSlash:
                return ComboSequence.RapidSlashEnd;
            case SIai:
                return ComboSequence.SSlashEdge;
            case SSlashEdge:
                return ComboSequence.SReturnEdge;
            case SReturnEdge:
                return ComboSequence.SSlashBlade;
            default:
                if (ItemSlashBlade.hasOffhandSword(stack, maid)) {
                    return ComboSequence.Force1;
                }
                return ComboSequence.Saya1;
        }
    }
}
