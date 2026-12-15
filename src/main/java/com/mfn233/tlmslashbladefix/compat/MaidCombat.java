package com.mfn233.tlmslashbladefix.compat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mfn233.tlmslashbladefix.ModConfig;
import com.mfn233.tlmslashbladefix.TLMSlashBladeFix;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.item.ItemSlashBlade.SwordType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;

import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 女仆的「右键 + SA」状态机（服务端）。
 *
 * <h2>玩家在 1.12.2 是怎么做的</h2>
 * <ul>
 *     <li>右键 → {@code ItemSlashBlade.onItemRightClick}：先 {@code nextAttackSequence} 出一招右键连段
 *         （{@code getNextComboSeq(..., true, player)} 那条 Saya1 → Saya2 → Battou → ... 的链），
 *         然后开始「使用物品」（蓄力）。</li>
 *     <li>按住右键 ≥ {@code ItemSlashBlade.RequiredChargeTick}（r33 默认 15 tick），
 *         松开 → {@code onPlayerStoppedUsing} → {@code doChargeAttack} → SA。
 *         只有 {@code SwordType.Enchanted} 且未断的刀才会触发。</li>
 * </ul>
 *
 * <h2>女仆怎么模拟</h2>
 * 女仆没有输入，所以由状态机决定：处于攻击任务、手持拔刀剑、有存活目标且距离 ≤ 6 格时，
 * 每隔 {@code maidRightClickCooldownTicks}（默认 40）tick 做一次右键：用 {@link MaidProxyPlayer}
 * 调一次 {@code onItemRightClick}（右键连段），等 RequiredChargeTick 后再调
 * {@code doChargeAttack}（SA）。中间如果换手/换刀/丢失目标就取消，不会误放。
 */
public final class MaidCombat {

    private static final double MAX_CHARGE_RANGE_SQ = 36.0D;

    private static final Map<EntityMaid, State> STATES = new WeakHashMap<EntityMaid, State>();

    private static final class State {
        /** 正在蓄力时 = 可以放 SA 的世界时间；-1 表示没在蓄力。 */
        long chargeEndTick = -1L;
        /** 下一次可以右键的世界时间。 */
        long nextRightClickTick = 0L;
    }

    private MaidCombat() {
    }

    /**
     * 代理造成的伤害会让被打的实体把 {@code revengeTarget} / {@code attackTarget} 指向代理
     * （一个**不在世界里**的 EntityPlayer）。怪会去攻击这个幽灵玩家，进而触发
     * Universal Tweaks 的 DamageTilt 之类把 EntityPlayer 强转 EntityPlayerMP 的崩溃
     * （2026-12-15 19:13 的 server crash）。
     *
     * <p>在实体自己的 {@code LivingUpdateEvent}（AI 运行之前）把指向代理的仇恨改回对应女仆；
     * 女仆已死/已卸载就清空。配合 {@link MaidProxyPlayer#attackEntityFrom} 永远返回 false 兜底。
     */
    public static void fixProxyAggro(EntityLivingBase entity) {
        if (entity == null || entity.world == null || entity.world.isRemote) {
            return;
        }
        EntityLivingBase revenge = entity.getRevengeTarget();
        if (revenge instanceof MaidProxyPlayer) {
            entity.setRevengeTarget(resolveMaid((MaidProxyPlayer) revenge, entity));
        }
        if (entity instanceof EntityLiving) {
            EntityLiving living = (EntityLiving) entity;
            EntityLivingBase target = living.getAttackTarget();
            if (target instanceof MaidProxyPlayer) {
                living.setAttackTarget(resolveMaid((MaidProxyPlayer) target, entity));
            }
        }
        fixAttackingPlayer(entity);
    }

    /** EntityLivingBase.attackingPlayer（protected，运行时 SRG 名 field_70717_bb）。用反射缓存一次。 */
    private static Field attackingPlayerField;
    private static boolean attackingPlayerFieldResolved;

    private static Field getAttackingPlayerField() {
        if (!attackingPlayerFieldResolved) {
            attackingPlayerFieldResolved = true;
            try {
                Field field;
                try {
                    field = EntityLivingBase.class.getDeclaredField("attackingPlayer");
                } catch (NoSuchFieldException e) {
                    // 生产环境（SRG）字段名
                    field = EntityLivingBase.class.getDeclaredField("field_70717_bb");
                }
                field.setAccessible(true);
                attackingPlayerField = field;
            } catch (Throwable t) {
                TLMSlashBladeFix.LOGGER.warn("TLM-Slashblade-Fix: cannot resolve attackingPlayer field: {}", t.toString());
            }
        }
        return attackingPlayerField;
    }

    /**
     * 受击时 {@code attackEntityFrom} 会把 {@code attackingPlayer} 设成伤害源的 true source ——
     * 也就是我们的代理（EntityPlayer）。怪死时 {@code onDeathUpdate} 会把它传给
     * {@code ForgeEventFactory.getExperienceDrop(entity, attackingPlayer, xp)}，
     * Nebula 的 PlayerHurtMobEvent 会把它强转 EntityPlayerMP 而崩
     * （2026-12-15 19:33 的 server crash）。
     *
     * <p>这里换回女仆的**主人**（若在线），没有就清空。这样既避免强转崩溃，
     * 又让"女仆击杀"在经验/统计上仍算主人的。
     */
    private static void fixAttackingPlayer(EntityLivingBase entity) {
        Field field = getAttackingPlayerField();
        if (field == null) {
            return;
        }
        try {
            Object current = field.get(entity);
            if (!(current instanceof MaidProxyPlayer)) {
                return;
            }
            EntityMaid maid = ((MaidProxyPlayer) current).getLinkedMaid();
            EntityPlayer replacement = null;
            if (maid != null && maid.isEntityAlive()) {
                EntityLivingBase owner = maid.getOwner();
                if (owner instanceof EntityPlayer) {
                    replacement = (EntityPlayer) owner;
                }
            }
            field.set(entity, replacement);
        } catch (Throwable ignored) {
            // 反射失败不影响正常游戏
        }
    }

    private static EntityMaid resolveMaid(MaidProxyPlayer proxy, EntityLivingBase victim) {
        EntityMaid maid = proxy.getLinkedMaid();
        if (maid == null || !maid.isEntityAlive() || maid.world != victim.world) {
            return null;
        }
        return maid;
    }

    public static void tick(EntityMaid maid) {
        if (maid == null || maid.world == null || maid.world.isRemote) {
            return;
        }
        repairWithExperience(maid);
        if (!ModConfig.enableMaidRightClick) {
            return;
        }

        State state = STATES.get(maid);
        if (state == null) {
            state = new State();
            STATES.put(maid, state);
        }

        ItemStack stack = maid.getHeldItemMainhand();
        if (!SlashBladeHelper.isSlashBlade(stack) || !SlashBladeHelper.isAttackTask(maid.getTask())) {
            state.chargeEndTick = -1L;
            return;
        }

        ItemSlashBlade blade = (ItemSlashBlade) stack.getItem();
        EnumSet<SwordType> types = blade.getSwordType(stack);
        // 右键连段本身对任何刀都生效；只有蓄力放 SA 才要求 Enchanted && !Broken
        // （原版 onItemRightClick → nextAttackSequence 不做这个判断，onPlayerStoppedUsing 才做）
        boolean canChargeSA = types.contains(SwordType.Enchanted) && !types.contains(SwordType.Broken);
        long now = maid.world.getTotalWorldTime();

        if (state.chargeEndTick >= 0L) {
            if (now < state.chargeEndTick) {
                return;
            }
            state.chargeEndTick = -1L;
            state.nextRightClickTick = now + ModConfig.maidRightClickCooldownTicks;
            if (canChargeSA) {
                releaseSpecialAttack(maid, stack, blade);
            }
            return;
        }

        if (now < state.nextRightClickTick) {
            return;
        }
        Entity target = maid.getAttackTarget();
        if (target == null || !target.isEntityAlive() || maid.getDistanceSq(target) > MAX_CHARGE_RANGE_SQ) {
            return;
        }
        if (maid.isHandActive()) {
            // 例如远程任务正在拉弓，别打断
            return;
        }

        MaidProxyPlayer proxy = new MaidProxyPlayer(maid.world);
        proxy.syncFrom(maid, stack, maid.getHeldItemOffhand());
        ActionResult<ItemStack> result = blade.onItemRightClick(maid.world, proxy, EnumHand.MAIN_HAND);
        if (result != null && result.getType() == EnumActionResult.SUCCESS) {
            if (canChargeSA) {
                state.chargeEndTick = now + Math.max(1, ItemSlashBlade.RequiredChargeTick);
            } else {
                // 不能蓄力放 SA：只把这次右键连段打出去，然后等冷却
                state.nextRightClickTick = now + ModConfig.maidRightClickCooldownTicks;
            }
        }
    }

    /**
     * 女仆手里的**妖刀**（{@code SwordType.Bewitched}）用女仆自己的经验（TLM 的 EXP 数值，
     * 女仆 GUI 里显示的那个数）自我修补。
     *
     * <h2>拔刀剑自己的机制（不是原版 Mending）</h2>
     * 由 r33 字节码 {@code ItemSlashBlade.func_77663_a}（onUpdate，偏移 237~768）与
     * {@code getSwordType}（偏移 28~214）确认：
     * <ul>
     *     <li>妖刀 = {@code SwordType.Bewitched}：刀要有附魔（{@code Enchanted}）**并且**
     *         有自定义显示名（{@code itemStack.hasDisplayName()}）或
     *         {@code ItemSlashBladeNamed.IsDefaultBewitched}；与 Mending 附魔无关。</li>
     *     <li>触发条件：{@code !isSelected}（刀在快捷栏 0~8 且**不是**当前选中的那把）、
     *         不是 {@code NoScabbard}、耐久有损、每 20 tick、持有者是玩家、且有经验等级。</li>
     *     <li>消耗与效果：
     *         普通妖刀 — 修 1 点耐久、{@code ProudSoul += 10}、消耗 10 点经验（{@code giveExperiencePoints(-1)} 循环 10 次）；
     *         断刀（{@code Broken}）— 修 {@code max(1, maxDamage/10)}、{@code ProudSoul += 20}、消耗 1 个经验等级
     *         （{@code addExperienceLevel(-1)}）；断刀在背包里有小刀魂（tiny_bladesoul）时可素材修复。</li>
     * </ul>
     * 车万女仆的 {@code pickupXPOrb} 里有原版 Mending 分支，但那只处理刚捡到的经验球，
     * 而且 SlashBlade 的妖刀自我修复本来就不依赖 Mending。
     *
     * <h2>女仆这边</h2>
     * 女仆没有「选中的快捷栏格子」，也没有经验等级，所以映射为：
     * 主手（其次副手）的妖刀、耐久有损、每 {@code maidBladeExpRepairIntervalTicks}
     * （默认 20，同原版）tick 触发一次；普通刀修 1 点、+10 ProudSoul，断刀修最大耐久的
     * 1/10、+20 ProudSoul；每次消耗 {@code maidBladeExpRepairExpCost}（默认 10）点
     * 女仆 EXP（断刀原版消耗 1 个经验等级，这里统一按点数近似）。
     */
    private static void repairWithExperience(EntityMaid maid) {
        if (!ModConfig.maidBladeExpRepair) {
            return;
        }
        int interval = Math.max(1, ModConfig.maidBladeExpRepairIntervalTicks);
        if (maid.ticksExisted % interval != 0) {
            return;
        }
        // 主手、副手各自独立结算：原版是快捷栏里每把妖刀自己在 onUpdate 里各自吃经验修补，
        // 不是"只有一把刀在修"。之前主手是妖刀就直接 return，副手那把永远不会修。
        repairOneBlade(maid, maid.getHeldItemMainhand());
        repairOneBlade(maid, maid.getHeldItemOffhand());
    }

    private static void repairOneBlade(EntityMaid maid, ItemStack stack) {
        if (!isBewitchedBlade(stack)) {
            return;
        }
        int damage = stack.getItemDamage();
        if (damage <= 0) {
            return;
        }
        int cost = ModConfig.maidBladeExpRepairExpCost;
        if (cost > 0 && maid.getExp() < cost) {
            return;
        }
        ItemSlashBlade blade = (ItemSlashBlade) stack.getItem();
        EnumSet<SwordType> types = blade.getSwordType(stack);
        int repair;
        int proudSoul;
        if (types.contains(SwordType.Broken)) {
            repair = Math.max(1, stack.getMaxDamage() / 10);
            proudSoul = 20;
        } else {
            repair = 1;
            proudSoul = 10;
        }
        if (cost > 0) {
            maid.setExp(maid.getExp() - cost);
        }
        stack.setItemDamage(Math.max(0, damage - repair));
        ItemSlashBlade.ProudSoul.add(ItemSlashBlade.getItemTagCompound(stack), Integer.valueOf(proudSoul));
    }

    private static boolean isBewitchedBlade(ItemStack stack) {
        if (!SlashBladeHelper.isSlashBlade(stack)) {
            return false;
        }
        EnumSet<SwordType> types = ((ItemSlashBlade) stack.getItem()).getSwordType(stack);
        return types.contains(SwordType.Bewitched) && !types.contains(SwordType.NoScabbard);
    }

    private static void releaseSpecialAttack(EntityMaid maid, ItemStack stack, ItemSlashBlade blade) {
        MaidProxyPlayer proxy = new MaidProxyPlayer(maid.world);
        proxy.syncFrom(maid, stack, maid.getHeldItemOffhand());
        // 对应玩家松开右键时 onPlayerStoppedUsing 里对非玩家也执行的那几步
        blade.doSwingItem(stack, maid);
        blade.doChargeAttack(stack, proxy, false);
        NBTTagCompound tag = ItemSlashBlade.getItemTagCompound(stack);
        ItemSlashBlade.LastActionTime.set(tag, Long.valueOf(maid.world.getTotalWorldTime()));
    }
}
