package com.mfn233.tlmslashbladefix.mixin;

import com.github.tartaricacid.touhoulittlemaid.api.AbstractEntityMaid;
import com.mfn233.tlmslashbladefix.ModConfig;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 女仆持刀位置的修正，且**不改拔刀剑 NBT**。
 *
 * <h2>为什么是这里</h2>
 * 1.12.2 的拔刀剑用 {@code RenderLivingEvent.Pre} 渲染非玩家实体的手持刀
 * （{@code ItemRendererBaseWeapon.RenderLivingEventPre} → {@code render(EntityLivingBase, float)}），
 * 里面从刀 NBT 读 {@code adjustX/Y/Z} 做偏移：
 * <pre>
 *   adjustX = tag.getFloat("adjustX") / 10.0F;
 *   adjustY = -tag.getFloat("adjustY") / 10.0F;
 *   adjustZ = -tag.getFloat("adjustZ") / 10.0F;
 * </pre>
 * 车万女仆 1.2.5 自带的 {@code SlashBladeEvent} 正是把这三个 NBT 写进刀里来调位置的
 * （潜行 + 木棍右击女仆）。副作用：这把刀回到玩家手上时位置也被带偏了，而且没法撤销。
 *
 * <h2>补法</h2>
 * 目标方法 {@code render(EntityLivingBase, float, boolean)} 里只有这三处 {@code getFloat}。
 * 这里把三处读取重定向：当实体是车万女仆时直接返回 {@link ModConfig} 的固定偏移，
 * 其他实体保持原样。于是女仆的位置由 mod 决定，刀身上的 NBT 不再被读写。
 *
 * <p>{@code remap = false} + 目标名用 SRG 名，因为这是第三方 mod 的类。
 * 目标方法参数 {@code applyAdjust} 为 false 时本来就不会走到这三处读取，无需额外判断。
 */
@Mixin(targets = "mods.flammpfeil.slashblade.ItemRendererBaseWeapon", remap = false)
public class MixinItemRendererBaseWeapon {

    @Unique
    private static final ThreadLocal<Boolean> tlmslashbladefix$isMaid = new ThreadLocal<Boolean>();

    @Inject(method = "render(Lnet/minecraft/entity/EntityLivingBase;FZ)V", at = @At("HEAD"))
    private static void tlmslashbladefix$enter(EntityLivingBase entity, float partialTicks, boolean applyAdjust,
                                               CallbackInfo ci) {
        tlmslashbladefix$isMaid.set(Boolean.valueOf(entity instanceof AbstractEntityMaid));
    }

    @Inject(method = "render(Lnet/minecraft/entity/EntityLivingBase;FZ)V", at = @At("RETURN"))
    private static void tlmslashbladefix$exit(EntityLivingBase entity, float partialTicks, boolean applyAdjust,
                                              CallbackInfo ci) {
        tlmslashbladefix$isMaid.remove();
    }

    @Redirect(
            method = "render(Lnet/minecraft/entity/EntityLivingBase;FZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/nbt/NBTTagCompound;func_74760_g(Ljava/lang/String;)F"
            )
    )
    private static float tlmslashbladefix$adjust(NBTTagCompound tag, String key) {
        if (Boolean.TRUE.equals(tlmslashbladefix$isMaid.get()) && ModConfig.fixMaidRender) {
            switch (key) {
                case "adjustX":
                    return ModConfig.maidAdjustX;
                case "adjustY":
                    return ModConfig.maidAdjustY;
                case "adjustZ":
                    return ModConfig.maidAdjustZ;
                default:
                    break;
            }
        }
        return tag.getFloat(key);
    }
}
