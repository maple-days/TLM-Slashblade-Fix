package com.mfn233.tlmslashbladefix.compat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

import java.util.UUID;

/**
 * 一个只用来跑 1.12.2 拔刀剑「仅玩家」代码路径的临时 EntityPlayer。
 *
 * <h2>为什么要它</h2>
 * 1.12.2 的拔刀剑把右键连段、蓄力与 SA 全部绑在 {@link EntityPlayer} 上：
 * <ul>
 *     <li>{@code ItemSlashBlade.onItemRightClick(World, EntityPlayer, EnumHand)}；</li>
 *     <li>{@code ItemSlashBlade.doChargeAttack(ItemStack, EntityPlayer, boolean)} → SA；</li>
 *     <li>{@code SpecialAttackBase.doSpacialAttack(ItemStack, EntityPlayer)}。</li>
 * </ul>
 * 只拿得到这些方法的 {@code EntityPlayer} 引用，没有 EntityLivingBase 版本可用
 * （高版本的 {@code AttackManager.doSlash} / {@code CapabilitySlashBlade} 在 r33 里不存在）。
 *
 * <h2>安全约束</h2>
 * <ul>
 *     <li>从不加入世界、不参与任何 tick 或同步；每次用前由 {@link #syncFrom} 从女仆同步
 *         位置/朝向/装备/攻击力，用完即丢。</li>
 *     <li>只在服务端创建（客户端不跑消耗品的状态机）。</li>
 *     <li>背包里放的是女仆手里那把 ItemStack 的<b>同一个对象</b>（不是 copy），
 *         所以拔刀剑的 NBT 变化（连段、耐久）会真实落到女仆的刀上。</li>
 *     <li>原版代码里只在客户端执行的网络发送（{@code world.isRemote}）在服务端不会触发。</li>
 * </ul>
 */
public class MaidProxyPlayer extends EntityPlayer {

    private static final GameProfile PROFILE = new GameProfile(
            UUID.fromString("6f9d3b0e-2f6c-4e8f-a0b7-1f4f0d0a7c11"), "TLM-Slashblade-Fix");

    public MaidProxyPlayer(World world) {
        super(world, PROFILE);
    }

    @Override
    public boolean isSpectator() {
        return false;
    }

    @Override
    public boolean isCreative() {
        return false;
    }

    /**
     * 把女仆当前状态镜像到代理上。代理不 tick，所以每用一次前都同步。
     */
    public void syncFrom(EntityMaid maid, ItemStack mainHand, ItemStack offHand) {
        this.world = maid.world;
        this.width = maid.width;
        this.height = maid.height;
        this.setLocationAndAngles(maid.posX, maid.posY, maid.posZ, maid.rotationYaw, maid.rotationPitch);
        this.motionX = maid.motionX;
        this.motionY = maid.motionY;
        this.motionZ = maid.motionZ;
        this.onGround = maid.onGround;
        this.setSneaking(maid.isSneaking());
        this.setHeldItem(EnumHand.MAIN_HAND, mainHand);
        this.setHeldItem(EnumHand.OFF_HAND, offHand);
        // 右键连段/SA 的伤害走 player.attackTargetEntityWithCurrentItem，用女仆当前攻击力
        double attackDamage = maid.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(attackDamage);
    }
}
