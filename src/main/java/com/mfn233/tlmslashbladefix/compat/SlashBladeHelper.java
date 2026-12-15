package com.mfn233.tlmslashbladefix.compat;

import com.github.tartaricacid.touhoulittlemaid.api.IMaidTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mfn233.tlmslashbladefix.ModConfig;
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

    /** 车万女仆的攻击任务 UID。 */
    public static final ResourceLocation ATTACK_TASK_UID = new ResourceLocation("touhou_little_maid", "attack");

    private SlashBladeHelper() {
    }

    public static boolean isSlashBlade(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof ItemSlashBlade;
    }

    public static boolean isAttackTask(IMaidTask task) {
        return task != null && ATTACK_TASK_UID.equals(task.getUid());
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
     * <p>复现的是玩家<b>左键</b>的流程（{@code ItemSlashBlade.onLeftClickEntity}）：
     * 推进 ComboSequence、写 LastActionTime、清目标的无敌时间（让连段能连续命中）。
     *
     * <p>1.12.2 r33 里左键调的是
     * {@code getNextComboSeq(stack, current, false, player)}：地面时是
     * {@code Kiriage ⇄ Kiriorosi}，空中是 {@code Iai}（true 分支那条
     * {@code Saya1 → Saya2 → Battou → ...} 的链是右键 {@code nextAttackSequence} 用的，
     * 不要混用）。右键与 SA 走 {@link MaidCombat}。
     */
    public static void onMaidAttack(EntityMaid maid, Entity target) {
        if (!ModConfig.enableMaidAttack) {
            return;
        }
        ItemStack stack = maid.getHeldItemMainhand();
        if (!isSlashBlade(stack)) {
            return;
        }
        if (!isAttackTask(maid.getTask())) {
            return;
        }

        ItemSlashBlade blade = (ItemSlashBlade) stack.getItem();
        NBTTagCompound tag = ItemSlashBlade.getItemTagCompound(stack);
        ComboSequence next = nextLeftClickCombo(maid, stack, blade, ItemSlashBlade.getComboSequence(tag));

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
     * 玩家左键的「下一连段」逻辑（1.12.2 r33 {@code getNextComboSeq} 的布尔参数 = false 分支），
     * 去掉了依赖 EntityPlayer 的分支。
     */
    static ComboSequence nextLeftClickCombo(EntityLivingBase maid, ItemStack stack, ItemSlashBlade blade,
                                            ComboSequence current) {
        if (ItemSlashBlade.hasScabbardInOffhand(maid)) {
            return ComboSequence.None;
        }
        if (blade.getSwordType(stack).contains(SwordType.NoScabbard)) {
            return ComboSequence.None;
        }
        if (!maid.onGround) {
            // 左键的空中分支（SB.MCS 跳跃连段）依赖玩家数据；女仆按最普通的一档处理
            return ComboSequence.Iai;
        }
        return current == ComboSequence.Kiriage ? ComboSequence.Kiriorosi : ComboSequence.Kiriage;
    }
}
