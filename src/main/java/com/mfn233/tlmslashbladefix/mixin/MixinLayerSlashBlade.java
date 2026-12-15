package com.mfn233.tlmslashbladefix.mixin;

import com.github.tartaricacid.touhoulittlemaid.api.AbstractEntityMaid;
import com.mfn233.tlmslashbladefix.ModConfig;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 女仆持刀位置的修正（第二条渲染路径），同样不写拔刀剑 NBT。
 *
 * <h2>为什么除了 {@link MixinItemRendererBaseWeapon} 还要这个</h2>
 * 1.12.2 的拔刀剑在客户端 {@code CoreProxyClient} 里给**所有** RenderLivingBase
 * 加了一个 {@code LayerSlashBlade}（不只是玩家）；女仆手里的刀实际是由
 * {@code LayerSlashBlade.render(EntityLivingBase, float)} 画出来的，它自己从
 * {@code adjustX/Y/Z}（除以 10、Y/Z 取负）取偏移。只改
 * {@code ItemRendererBaseWeapon.render} 对它不起作用 —— 这就是 0.1.1 位置仍不对的原因。
 *
 * <p>目标方法里恰好只有 3 处 {@code getFloat}（adjustX/Y/Z），同样按实体重定向：
 * 女仆返回配置值，其他实体保持原样。
 *
 * <h2>副手刀「背在背上」</h2>
 * 同一个 {@code render(EntityLivingBase, float)} 里，副手也是拔刀剑时（且
 * {@code enabledOffhandRendering} 默认为 true）会调
 * {@code renderBack(offhandStack, entity, true, mainHandCombo != null)} 把副手刀画到背后。
 * {@code renderBack} 自己也会读刀 NBT 的 {@code adjustX/Y/Z}（r33 字节码偏移 86~179，
 * 换算同样是 /10、Y/Z 取负），而它不在上面那个 redirect 的范围内 —— 所以副手刀背在背上时
 * 用的还是刀 NBT 里的值（通常 0），位置不对。这里再给 {@code renderBack} 加一份重定向，
 * 女仆用 {@code maidBackAdjustX/Y/Z}（默认和手持偏移相同）。
 *
 * <p>{@code renderBack} 的 2 参重载只是转发给 4 参版本，读 NBT 都在 4 参里，所以只需改 4 参。
 */
@Mixin(targets = "mods.flammpfeil.slashblade.client.renderer.entity.layers.LayerSlashBlade", remap = false)
public class MixinLayerSlashBlade {

    @Unique
    private static final ThreadLocal<Boolean> tlmslashbladefix$isMaid = new ThreadLocal<Boolean>();

    @Unique
    private static final ThreadLocal<Boolean> tlmslashbladefix$isMaidBack = new ThreadLocal<Boolean>();

    @Inject(method = "render(Lnet/minecraft/entity/EntityLivingBase;F)V", at = @At("HEAD"))
    private void tlmslashbladefix$enter(EntityLivingBase entity, float partialTicks, CallbackInfo ci) {
        tlmslashbladefix$isMaid.set(Boolean.valueOf(entity instanceof AbstractEntityMaid));
    }

    @Inject(method = "render(Lnet/minecraft/entity/EntityLivingBase;F)V", at = @At("RETURN"))
    private void tlmslashbladefix$exit(EntityLivingBase entity, float partialTicks, CallbackInfo ci) {
        tlmslashbladefix$isMaid.remove();
    }

    @Redirect(
            method = "render(Lnet/minecraft/entity/EntityLivingBase;F)V",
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

    @Inject(method = "renderBack(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;ZZ)V",
            at = @At("HEAD"))
    private void tlmslashbladefix$enterBack(ItemStack stack, EntityLivingBase entity, boolean force,
                                            boolean charged, CallbackInfo ci) {
        tlmslashbladefix$isMaidBack.set(Boolean.valueOf(entity instanceof AbstractEntityMaid));
    }

    @Inject(method = "renderBack(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;ZZ)V",
            at = @At("RETURN"))
    private void tlmslashbladefix$exitBack(ItemStack stack, EntityLivingBase entity, boolean force,
                                           boolean charged, CallbackInfo ci) {
        tlmslashbladefix$isMaidBack.remove();
    }

    @Redirect(
            method = "renderBack(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;ZZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/nbt/NBTTagCompound;func_74760_g(Ljava/lang/String;)F"
            )
    )
    private static float tlmslashbladefix$backAdjust(NBTTagCompound tag, String key) {
        if (Boolean.TRUE.equals(tlmslashbladefix$isMaidBack.get()) && ModConfig.fixMaidRender) {
            switch (key) {
                case "adjustX":
                    return ModConfig.maidBackAdjustX;
                case "adjustY":
                    return ModConfig.maidBackAdjustY;
                case "adjustZ":
                    return ModConfig.maidBackAdjustZ;
                default:
                    break;
            }
        }
        return tag.getFloat(key);
    }

    /**
     * renderBack 读出的 adjustX/Y/Z 只有在 {@code StandbyRenderType == 1} 时才会被使用：
     * 字节码偏移 182~192 里，当 type != 1 时会把 f10（X）和 f12（Z）直接清零，只留 Y。
     * 副手刀走的是 {@code renderBack(offhand, entity, true, ...)}，调用方强制 type = 3，
     * 所以原来 X/Z 的 adjust 根本用不上（这也是 0.1.9 的 maidBackAdjustX/Z 改了没效果的原因）。
     *
     * <p>这里把 renderBack 里**第一处** {@code GL11.glTranslatef(f10, f11, f12)} 重定向：
     * 女仆直接按配置的 {@code maidBackAdjustX/Y/Z} 做三轴平移（换算同原版：X/10、-Y/10、-Z/10），
     * 不再受 type != 1 清零影响；其余 glTranslatef（各 type 的固定姿态微调）保持原样。
     */
    @Redirect(
            method = "renderBack(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;ZZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/lwjgl/opengl/GL11;glTranslatef(FFF)V",
                    ordinal = 0
            )
    )
    private static void tlmslashbladefix$backTranslate(float x, float y, float z) {
        if (Boolean.TRUE.equals(tlmslashbladefix$isMaidBack.get()) && ModConfig.fixMaidRender) {
            GL11.glTranslatef(ModConfig.maidBackAdjustX / 10.0F,
                    -ModConfig.maidBackAdjustY / 10.0F,
                    -ModConfig.maidBackAdjustZ / 10.0F);
        } else {
            GL11.glTranslatef(x, y, z);
        }
    }
}
