package com.mfn233.tlmslashbladefix.mixin;

import com.mfn233.tlmslashbladefix.ModConfig;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 取消车万女仆原本固定位置的 P 点 HUD，交给本 mod 的
 * {@code ClientEvents#onRenderOverlay} 按配置（开关 + 坐标）绘制。
 *
 * <p>配置 {@code enablePowerHudOverride=false} 时可恢复车万女仆原版绘制。
 */
@Mixin(targets = "com.github.tartaricacid.touhoulittlemaid.client.event.DrawPowerOverlayEvent", remap = false)
public class MixinDrawPowerOverlayEvent {

    @Inject(method = "onRenderOverlay(Lnet/minecraftforge/client/event/RenderGameOverlayEvent;)V",
            at = @At("HEAD"), cancellable = true)
    private static void tlmslashbladefix$disableVanilla(RenderGameOverlayEvent event, CallbackInfo ci) {
        if (ModConfig.enablePowerHudOverride) {
            ci.cancel();
        }
    }
}
