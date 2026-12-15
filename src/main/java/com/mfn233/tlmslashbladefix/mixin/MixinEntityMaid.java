package com.mfn233.tlmslashbladefix.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mfn233.tlmslashbladefix.compat.SlashBladeHelper;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 女仆近战命中时，若主手是拔刀剑则让其走拔刀剑的左键连段 / 双刀流逻辑。
 *
 * <p>车万女仆 1.2.5 的 {@code TaskAttack} 用原版 {@code EntityAIAttackMelee}，
 * 命中时调 {@code EntityMaid.attackEntityAsMob}（运行时名 {@code func_70652_k}），
 * 这条路径完全不碰拔刀剑。这里在 HEAD 先决定连段（双刀流时把 Force1/2/6 的
 * 主副手对调，让副手刀真正打出去），TAIL 再换回来并补上收尾
 * （细节见 {@link SlashBladeHelper#beforeMaidAttack} / {@link SlashBladeHelper#afterMaidAttack}）。
 *
 * <p>{@code remap = false}：目标类是第三方 mod 的类，方法名在发布 jar 里是 SRG 名。
 */
@Mixin(targets = "com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid", remap = false)
public class MixinEntityMaid {

    @Inject(method = "func_70652_k(Lnet/minecraft/entity/Entity;)Z", at = @At("HEAD"))
    private void tlmslashbladefix$beforeAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        SlashBladeHelper.beforeMaidAttack((EntityMaid) (Object) this, target);
    }

    @Inject(method = "func_70652_k(Lnet/minecraft/entity/Entity;)Z", at = @At("TAIL"))
    private void tlmslashbladefix$afterAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        SlashBladeHelper.afterMaidAttack((EntityMaid) (Object) this, target);
    }
}
