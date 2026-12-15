# TLM-Slashblade-Fix

> 本文件是该仓库的说明文档：正文在这里，README.md 只保留统一开头与指向这里的链接。

让 Minecraft 1.12.2 的 **车万女仆（Touhou Little Maid 1.2.5）** 正确使用 **拔刀剑（SlashBlade 1.12.2 r33）** 的附属 mod。

## 解决什么

1. **女仆拿拔刀剑位置不对** —— 1.12.2 的拔刀剑走 `RenderLivingEvent.Pre` 渲染非玩家实体的手持刀（`ItemRendererBaseWeapon.RenderLivingEventPre` → `render(EntityLivingBase, float)`），从刀 NBT 读 `adjustX/Y/Z`（除以 10，Y/Z 取负）。车万女仆自带的入口是「潜行 + 木棍右击女仆」，把 `adjustX=-1.5, adjustY=-5.5, adjustZ=2.5` 写进刀里 —— 位置是对了，但这 NBT 是**刀本身**的，回到玩家手上也会偏低，而且改不回来。
   - 本 mod 把 `render(EntityLivingBase, float, boolean)` 里那三处 `getFloat("adjustX/Y/Z")` 重定向：实体是车万女仆时直接返回配置里的固定偏移（默认就是实测可用的 -1.5 / -5.5 / 2.5），**不写刀 NBT**。
   - 同时**禁用旧入口**：用 `InteractMaidEvent`（HIGHEST 优先级，抢在车万女仆的 `SlashBladeEvent` 前）取消「潜行 + 木棍右击（且女仆手里有拔刀剑）」。
   - 自动清理旧入口留下的 NBT：`PlayerTickEvent` 每秒扫一遍玩家背包，只有 `adjustX/Y/Z` **恰好**等于旧入口写的三个数时才删除。
2. **女仆不会用拔刀剑** —— 1.12.2 的 `TaskAttack` 用原版 `EntityAIAttackMelee`，命中走 `EntityMaid.attackEntityAsMob`，完全不碰拔刀剑。
   - 本 mod 在 `EntityMaid.func_70652_k(Entity)` 的 TAIL 注入：主手是拔刀剑且任务为攻击时，复现玩家左键（`ItemSlashBlade.onLeftClickEntity`）的连段：推进 `ComboSequence`、写 `LastActionTime`、把目标的 `hurtResistantTime` 清 0（连段依赖它）、播放挥砍音效；Force5 / Force6 / SSlashBlade 走 `doSlashBladeAttack`。
   - **不处理**右键与 SA（女仆本来就没有右键）。
   - 高版本的 `AttackManager.doSlash` / `CapabilitySlashBlade` 在 1.12.2 r33 里不存在，因此没有照搬高版本代码：r33 里能吃 `EntityLivingBase` 的斩击入口是 `ItemSlashBlade#doSlashBladeAttack(ItemStack, EntityLivingBase, ComboSequence)`。

## 安装 / 构建

- 环境：Forge 1.12.2 + Cleanroom（RetroFuturaGradle），**JDK 8**（`C:\Program Files\Java\azul-1.8.0_482`，`JAVA_HOME` 默认是 25，构建前先切）。
- 编译期依赖放 `libs/`（已 gitignore）：`slashblade.jar`（SlashBlade-mc1.12-r33）、`touhoulittlemaid.jar`（touhoulittlemaid-1.12.2-1.2.5-release）。
- 产物：`build/libs/TLM-Slashblade-Fix-<mod_version>.jar`（`archive_name` = 仓库名，版本唯一真源是 `gradle.properties`）。
- mixin 在 Cleanroom 上由 `ILateMixinLoader`（`TLMSlashBladeFixMixinLoader`）注册，不走清单属性。

## 配置

`config/TLM-Slashblade-Fix.cfg`（`ModConfig`）：

| 键 | 默认 | 说明 |
|---|---|---|
| `fixMaidRender` | true | 女仆持刀用本 mod 固定偏移渲染 |
| `maidAdjustX/Y/Z` | -1.5 / -5.5 / 2.5 | 女仆持刀偏移（拔刀剑 NBT 原始单位） |
| `disableStickAdjust` | true | 禁用潜行+木棍右击女仆调整旧入口 |
| `cleanupLegacyTags` | true | 自动清理旧入口写入的 adjustX/Y/Z（精确匹配才删） |
| `enableMaidAttack` | true | 女仆攻击复现玩家左键连段 |

## 已知限制 / 未验证

- 高版本 TLM 的 `swing()` 钩子和 `AttackManager.doSlash` 体系与 1.12.2 不同，**没有移植**；当前只做了左键连段模拟。
- 玩家左键里依赖 `EntityPlayer` 的位移/粒子/网络效果无法在女仆身上完全复现；空中连段（SB.MCS 跳跃攻击）未模拟，地面连段按 1.12.2 r33 字节码逐项对应。
- 未在游戏里实测（本环境不能启动游戏）；所有结论来自 1.12.2 源码与字节码。
