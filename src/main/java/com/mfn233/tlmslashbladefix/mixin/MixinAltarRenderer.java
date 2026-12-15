package com.mfn233.tlmslashbladefix.mixin;

import com.mfn233.tlmslashbladefix.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 祭坛上显示的物品改为直接渲染（不再经过缓存的 EntityItem + RenderManager.renderEntity）。
 *
 * <h2>背景</h2>
 * 1.12.2 的车万女仆在 {@code TileEntityAltarRenderer.render} 里：
 * <pre>
 *   entity = EntityCacheUtil.ENTITY_CACHE.get("minecraft:item", ...)
 *   ((EntityItem) entity).setItem(stack)
 *   ...
 *   Minecraft.getMinecraft().getRenderManager().renderEntity(entity, 0, 0, 0, 0, partialTicks, true);
 * </pre>
 * 这条 EntityItem 渲染路径与渲染优化 mod（Nothirium 等）组合时会出现祭坛物品不显示。
 * 高版本（1.20）的车万女仆已经改成直接用 ItemRenderer 渲染物品
 * （{@code renderStatic(stack, ItemDisplayContext.GROUND, ...)}）。
 *
 * <h2>补法</h2>
 * 把 {@code renderEntity} 调用重定向为直接调 {@code RenderItem.renderItem(stack, GROUND)}，
 * 并按高版本的样式加上上下浮动 + 绕 Y 轴旋转（相位用系统时间）。
 * 配置 {@code directAltarItemRender=false} 可恢复原路径。
 */
@Mixin(targets = "com.github.tartaricacid.touhoulittlemaid.client.renderer.tileentity.TileEntityAltarRenderer", remap = false)
public class MixinAltarRenderer {

    @Redirect(
            method = "render(Lcom/github/tartaricacid/touhoulittlemaid/tileentity/TileEntityAltar;DDDFIF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/RenderManager;func_188391_a(Lnet/minecraft/entity/Entity;DDDFFZ)V"
            )
    )
    private void tlmslashbladefix$renderItemDirectly(RenderManager renderManager, Entity entity, double x, double y,
                                                      double z, float yaw, float partialTicks, boolean debug) {
        if (!ModConfig.directAltarItemRender || !(entity instanceof EntityItem)) {
            renderManager.renderEntity(entity, x, y, z, yaw, partialTicks, debug);
            return;
        }
        ItemStack stack = ((EntityItem) entity).getItem();
        if (stack.isEmpty()) {
            return;
        }
        long time = Minecraft.getSystemTime();
        double phase = (time % 3600L) / 3600.0D;
        float bob = MathHelper.sin((float) (phase * Math.PI * 2.0D)) * 0.1F;
        float rotation = (float) (time % 3600L) / 10.0F;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, bob, 0.0F);
        GlStateManager.rotate(rotation, 0.0F, 1.0F, 0.0F);
        Minecraft.getMinecraft().getRenderItem().renderItem(stack, ItemCameraTransforms.TransformType.GROUND);
        GlStateManager.popMatrix();
    }
}
