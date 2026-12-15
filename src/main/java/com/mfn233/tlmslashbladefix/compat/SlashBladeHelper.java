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
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

import java.util.Map;
import java.util.WeakHashMap;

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

    /** 一次女仆近战命中从 HEAD 到 TAIL 的临时状态（两次注入之间传递）。 */
    private static final class PendingAttack {
        ComboSequence next;
        boolean swapped;
    }

    private static final Map<EntityMaid, PendingAttack> PENDING = new WeakHashMap<EntityMaid, PendingAttack>();

    /**
     * 在 {@code EntityMaid.attackEntityAsMob} 的 <b>HEAD</b> 调用：决定这次命中的连段，
     * 并在双刀流需要副手出手时把主副手换过来（让副手那把刀真正打出去）。
     *
     * <h2>拔刀剑 r33 对副手的处理（字节码/源码核对）</h2>
     * <ul>
     *     <li>{@code ItemSlashBlade.hasOffhandSword(mainStack, owner)}：副手是
     *         {@code ItemSlashBlade}，且主手刀 NBT 的 {@code IsThrownOffhand} 为 false；</li>
     *     <li>{@code hasScabbardInOffhand(owner)}：副手是空刀鞘（{@code ItemSlashBladeWrapper} 且没包刀）
     *         时所有连段都变 {@code None}；</li>
     *     <li>右键连段（{@code getNextComboSeq(..., isRightClick=true, player)}）：
     *         有副手刀时走 {@code ForceEdgeCombo} 那条链
     *         {@code Force1 → Force2 → Force3 → Force4 → Force5 → Force6}（没有再回到 {@code Force1}），
     *         而不是 Saya1→Saya2→Battou；</li>
     *     <li>{@code attackTargetEntity}：当当前连段 {@code combo.mainHandCombo != null} 时
     *         （{@code Force1}/{@code Force2} 的 {@code mainHandCombo = None}，{@code Force6} 的
     *         {@code mainHandCombo = Force5}），把副手刀临时塞进主手、用
     *         {@code player.attackTargetEntityWithCurrentItem} 打出去；随后副手刀
     *         {@code damageItem(..., 1)}、主手刀 {@code stack.hitEntity(...)}，再换回来。</li>
     * </ul>
     *
     * <p>原版对玩家来说副手刀只在上述 Force 连段里出手（普通左键连段仍是
     * Kiriage ⇄ Kiriorosi，不看副手）。女仆这边：双刀流时左键攻击改走 Force 链
     * （因为女仆的左键是主要输出，原版玩家双刀流的 Force 链靠右键连点，
     * 女仆被 AI 固定左键会不停把连段重置成 Kiriage/Kiriorosi，Force 链永远到不了）；
     * Force1/Force2/Force6 这几次命中把女仆主副手对调，让副手刀作为本次攻击的
     * 「主手物品」去结算（伤害附魔、耐久扣在副手刀上），命中后换回。
     *
     * <p>不换手时（普通左键）保持原样：Kiriage/Kiriorosi（地面）或 Iai（空中）。
     */
    public static void beforeMaidAttack(EntityMaid maid, Entity target) {
        PENDING.remove(maid);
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
        boolean dualWield = ModConfig.enableMaidDualWield && ItemSlashBlade.hasOffhandSword(stack, maid);
        ComboSequence next = dualWield
                ? nextDualWieldCombo(ItemSlashBlade.getComboSequence(tag))
                : nextLeftClickCombo(maid, stack, blade, ItemSlashBlade.getComboSequence(tag));

        PendingAttack pending = new PendingAttack();
        pending.next = next;
        PENDING.put(maid, pending);

        ItemSlashBlade.setComboSequence(tag, next);
        ItemSlashBlade.LastActionTime.set(tag, Long.valueOf(maid.world.getTotalWorldTime()));

        if (dualWield && next != null && next.mainHandCombo != null) {
            ItemStack offHand = maid.getHeldItemOffhand();
            if (isSlashBlade(offHand)) {
                pending.swapped = true;
                // 和原版 attackTargetEntity 的换手一致：副手刀进主手去结算这次攻击
                maid.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, offHand);
                maid.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, stack);
            }
        }
    }

    /**
     * 在 {@code EntityMaid.attackEntityAsMob} 的 <b>TAIL</b> 调用：换回手、清无敌时间、
     * 处理连段附带的斩击波 / 音效。对应玩家左键流程里 {@code onLeftClickEntity} 之后的收尾。
     */
    public static void afterMaidAttack(EntityMaid maid, Entity target) {
        PendingAttack pending = PENDING.remove(maid);
        if (pending == null) {
            return;
        }
        if (pending.swapped) {
            // 当前主手 = 刚打完的副手刀，当前副手 = 原主手刀
            ItemStack usedOffHand = maid.getHeldItemMainhand();
            ItemStack originalMain = maid.getHeldItemOffhand();
            maid.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, originalMain);
            maid.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, usedOffHand);
        }
        ItemStack stack = maid.getHeldItemMainhand();
        if (!isSlashBlade(stack)) {
            return;
        }
        if (target instanceof EntityLivingBase) {
            // 玩家左键最后会清目标的无敌时间，连段依赖这个
            ((EntityLivingBase) target).hurtResistantTime = 0;
        }
        ItemSlashBlade blade = (ItemSlashBlade) stack.getItem();
        ComboSequence next = pending.next;
        if (next == null) {
            return;
        }
        switch (next) {
            case Force5:
            case Force6:
            case SSlashBlade:
                // 玩家流程里这几个连段会调 doSlashBladeAttack 打出斩击波
                blade.doSlashBladeAttack(stack, maid, next);
                break;
            default:
                // 其余分支默认播放挥砍音效
                maid.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 1.0F);
                break;
        }
    }

    /**
     * 双刀流的 Force 链：{@code Force1 → Force2 → Force3 → Force4 → Force5 → Force6 → Force1}。
     * 对应原版 {@code ForceEdgeCombo}（{@code getNextComboSeq} 的
     * {@code hasOffhandSword} 分支）：当前不在链上（Force6 / None / 残留的 Kiriage 等）
     * 时下一段从 {@code Force1} 开始。
     */
    private static ComboSequence nextDualWieldCombo(ComboSequence current) {
        switch (current) {
            case Force1:
                return ComboSequence.Force2;
            case Force2:
                return ComboSequence.Force3;
            case Force3:
                return ComboSequence.Force4;
            case Force4:
                return ComboSequence.Force5;
            case Force5:
                return ComboSequence.Force6;
            default:
                return ComboSequence.Force1;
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
