# TLM-Slashblade-Fix

> 本文件是该仓库的说明文档：正文在这里，README.md 只保留统一开头与指向这里的链接。

让 Minecraft 1.12.2 的 **车万女仆（Touhou Little Maid 1.2.5）** 正确使用 **拔刀剑（SlashBlade 1.12.2 r33）** 的附属 mod。

## 解决什么

1. **女仆拿拔刀剑位置不对** —— 1.12.2 的拔刀剑有**两条**渲染路径都会读刀 NBT 的 `adjustX/Y/Z`（除以 10，Y/Z 取负）：
   - `ItemRendererBaseWeapon.RenderLivingEventPre` → `render(EntityLivingBase, float, boolean)`（非玩家实体）；
   - `LayerSlashBlade.render(EntityLivingBase, float)`（`CoreProxyClient` 给**所有** RenderLivingBase 都 addLayer，女仆实际看到的那把刀就是这条画的）。
   车万女仆自带的入口是「潜行 + 木棍右击女仆」，把 `adjustX=-1.5, adjustY=-5.5, adjustZ=2.5` 写进刀里 —— 位置是对了，但这 NBT 是**刀本身**的，回到玩家手上也会偏低，而且改不回来。
   - 本 mod 给两条路径各写了一个 mixin（`MixinItemRendererBaseWeapon`、`MixinLayerSlashBlade`），把其中那三处 `getFloat("adjustX/Y/Z")` 重定向：实体是车万女仆时直接返回配置里的固定偏移（默认就是实测可用的 -1.5 / -5.5 / 2.5），**不写刀 NBT**。
   - 0.1.1 只改了 `ItemRendererBaseWeapon` 一条，所以位置仍不对；0.1.2 补上 `LayerSlashBlade` 那条。
   - **副手刀背在背上**：`LayerSlashBlade.render(EntityLivingBase, float)` 里，副手也是拔刀剑且 `enabledOffhandRendering`（默认 true）时会调 `renderBack(offhandStack, entity, true, combo.mainHandCombo != null)` 把副手刀画到背后；`renderBack` 也读 `adjustX/Y/Z`（r33 字节码偏移 86~179，同样的 /10、Y/Z 取负），不在 `render` 那个 redirect 范围内，所以 0.1.8 之前背上的副手刀用的还是刀 NBT 的值（一般 0）。0.1.9 在 `MixinLayerSlashBlade` 里给 `renderBack(ItemStack, EntityLivingBase, boolean, boolean)` 加了同样的 redirect，女仆用 `maidBackAdjustX/Y/Z`（默认与手持偏移相同）。2 参重载只转发给 4 参，读 NBT 都在 4 参里。
     - **为什么 0.1.9 改了 X/Z 没效果**：`renderBack` 在类型判定之后（字节码偏移 182~192）有 `if (StandbyRenderType != 1) { f10 = 0; f12 = 0; }` —— type != 1 时 X、Z 的 adjust 被清零，只有 Y 生效；而副手调用强制 type = 3。0.1.10 再把 `renderBack` 里**第一处** `GL11.glTranslatef(f10, f11, f12)`（第 284 条指令）重定向为：女仆按配置的 `maidBackAdjustX/Y/Z` 三轴平移（换算同原版 /10、Y/Z 取负），绕开清零；其余 glTranslatef（各 type 的固定姿态微调）不动。
   - 同时**禁用旧入口**：用 `InteractMaidEvent`（HIGHEST 优先级，抢在车万女仆的 `SlashBladeEvent` 前）取消「潜行 + 木棍右击（且女仆手里有拔刀剑）」。
   - 自动清理旧入口留下的 NBT：`PlayerTickEvent` 每秒扫一遍玩家背包，只有 `adjustX/Y/Z` **恰好**等于旧入口写的三个数时才删除。
2. **女仆不会用拔刀剑** —— 1.12.2 的 `TaskAttack` 用原版 `EntityAIAttackMelee`，命中走 `EntityMaid.attackEntityAsMob`，完全不碰拔刀剑。
   - **左键**：在 `EntityMaid.func_70652_k(Entity)` 的 TAIL 注入：主手是拔刀剑且任务为攻击时，复现玩家左键（`ItemSlashBlade.onLeftClickEntity`）：推进 `ComboSequence`、写 `LastActionTime`、把目标的 `hurtResistantTime` 清 0（连段依赖它）、播放挥砍音效。
     - **注意连段树**：r33 的 `getNextComboSeq(stack, current, boolean, player)` 里这个布尔值不是"是否潜行"，而是右键标志：左键 `onLeftClickEntity` 传 `false`（地面 = `Kiriage ⇄ Kiriorosi`，空中 = `Iai`），右键 `nextAttackSequence` 传 `true`（`Saya1 → Saya2 → Battou → ...` 那条长链）。两条链不能混用。
   - **右键 + SA**：女仆没有输入，由 `MaidCombat` 状态机（服务端 `LivingUpdateEvent`）决定：处于攻击任务、手持拔刀剑、有存活目标且距离 ≤ 6 格、且刀的 `SwordType` 含 `Enchanted` 且未 `Broken` 时，每隔 `maidRightClickCooldownTicks`（默认 40）tick 用 `ItemSlashBlade.onItemRightClick` 模拟一次右键（右键连段 + 开始蓄力），等 `RequiredChargeTick`（r33 默认 15）后调 `doChargeAttack` 放 SA。中途换刀/换手/丢目标就取消。
   - 右键连段、蓄力、SA 的公开 API 在 r33 只接受 `EntityPlayer`（`onItemRightClick`、`doChargeAttack`、`SpecialAttackBase.doSpacialAttack`），所以用 `MaidProxyPlayer extends EntityPlayer`：不加入世界、不 tick、不参与同步，每次用前把女仆的位置/朝向/装备/攻击力同步过去；背包里放的是女仆手里那把 ItemStack 的**同一对象**（不是 copy）。高版本的 `AttackManager.doSlash` / `CapabilitySlashBlade` 在 r33 里不存在。
   - **代理的仇恨清理**：SA/右键伤害的伤害源实体是代理，被打的怪会把 `revengeTarget` / `attackTarget` 指向代理（一个不在世界里的 EntityPlayer），进而去攻击它 —— 0.1.1 因此触发了 Universal Tweaks DamageTilt 的 `EntityPlayer → EntityPlayerMP` 强转崩溃。0.1.2 在每只生物的 `LivingUpdateEvent`（AI 之前）把指向代理的仇恨还原成对应女仆（女仆不在/已死则清空），并让 `MaidProxyPlayer.attackEntityFrom` 永远返回 false 兜底。
   - **attackingPlayer 清理**：受击时 `EntityLivingBase.attackEntityFrom` 还会把 `attackingPlayer`（protected）设成伤害源 true source —— 也就是代理。怪死亡时 `onDeathUpdate` 会把它交给 `ForgeEventFactory.getExperienceDrop`，Nebula 的 PlayerHurtMobEvent 又把它强转 `EntityPlayerMP`（2026-12-15 19:33 的 server crash）。0.1.3 同样在 `LivingUpdateEvent` 里用反射（字段 `field_70717_bb` / `attackingPlayer`）把指向代理的 `attackingPlayer` 换回女仆的**主人**（在线时），没有则清空。
   - **双刀流**：见下面「拔刀剑原版对副手的处理」。`ItemSlashBlade.hasOffhandSword(mainStack, owner)` 为真（副手是拔刀剑、主手刀 NBT 的 `IsThrownOffhand` 为 false）时开启（`enableMaidDualWield`）。女仆左键攻击改为推进 `Force1→…→Force6→Force1`（原版玩家是右键连点 Force 链，但女仆由 AI 固定左键，若不改就会不停把连段重置为 Kiriage/Kiriorosi，Force 链永远到不了）；其中 `Force1`/`Force2`/`Force6` 的 `ComboSequence.mainHandCombo != null`，与原版 `attackTargetEntity` 一致：把主副手刀对调（`setItemStackToSlot`）再跑完 `EntityMaid.attackEntityAsMob`，让副手刀真正作为本次攻击的主手物品结算（伤害附魔、耐久扣在副手刀上），TAIL 再换回。右键连段仍走原版 `getNextComboSeq(..., true, proxy)`：有副手刀+当前连段是 ForceN 时自动接 ForceN+1；`doAttack` 里原版 `attackTargetEntity` 的副手换手攻击在代理上自动生效（代理的副手已在 `syncFrom` 里同步为女仆副手）。原版：副手是空刀鞘（`hasScabbardInOffhand`）时连段变 `None`；主手刀带 `IsThrownOffhand` 标签时不算双刀。

3. **Xaero 地图的死亡坐标兼容** —— 1.12.2 女仆只有一个 JourneyMap 的兼容：死亡位置消息里坐标的点击命令是 `/jm wpedit [x:y:z:dim]`。Xaero 没有命令，它是在客户端拦截以 `xaero_waypoint_add:` 开头的聊天消息（`xaerominimap` 的 `ClientEvents.handleClientSendChatEvent` → `WaypointSharingHandler.onWaypointAdd` → 打开预填的 `GuiAddWaypoint`）。格式（按 `:` 切分）：
   `xaero_waypoint_add:名字:缩写:x:y:z:颜色序号:是否指南针:朝向:世界`，世界写 `External` = 当前世界。
   本 mod 在客户端 `ClientChatReceivedEvent` 里识别车万女仆的 `message.touhou_little_maid.maid.death_pos` 消息，给坐标组件加上这个点击命令 + 悬停提示；如果已有 JourneyMap 的点击则额外追加一个 `[Xaero]` 链接。
4. **手持御币时的 P 点 HUD 可开关/可移动** —— 原版由车万女仆的 `DrawPowerOverlayEvent.onRenderOverlay` 固定绘制（它自己的配置 `PowerPointHudX/Y` 用的是 `displayWidth` 物理像素却拿去 translate 缩放后的 GUI 坐标，实际不好用）。本 mod 用 `MixinDrawPowerOverlayEvent` 取消它，再由客户端 `ClientEvents.onRenderOverlay` 按本 mod 配置画（`enablePowerHud` 开关、`powerHudX/Y` 用缩放后的 GUI 像素）。
5. **祭坛上的物品显示** —— 1.12.2 女仆的 `TileEntityAltarRenderer.render` 用缓存的 `EntityItem` + `RenderManager.renderEntity`（`func_188391_a`）画祭坛物品；高版本（1.20）已改为直接 `ItemRenderer` 渲染。本 mod 用 `MixinAltarRenderer` 把这里的 `renderEntity` 重定向为直接 `RenderItem.renderItem(stack, GROUND)`（加浮动 + 旋转），`directAltarItemRender=false` 可恢复旧路径。用户反馈在 Nothirium 下祭坛物品不显示，这里是绕开那条渲染路径的修法，尚未实测确认。
6. **女仆的妖刀拔刀剑消耗女仆经验自我修补** —— 拔刀剑自带的「妖刀自我修复」**不是原版 Mending**，也不要求 Mending 附魔。由 r33 字节码 `ItemSlashBlade.func_77663_a`（onUpdate，偏移 237~768）和 `getSwordType`（偏移 28~214）确认：
   - 妖刀 = `SwordType.Bewitched`：刀有附魔（`Enchanted`）**并且**有自定义显示名（`itemStack.hasDisplayName()`）或 `ItemSlashBladeNamed.IsDefaultBewitched`；
   - 触发：`!isSelected`（刀在快捷栏 0~8 且不是当前选中的那把）、不是 `NoScabbard`、耐久有损、每 20 tick、持有者是玩家、且经验等级 > 0；
   - 消耗与效果：普通妖刀 — 修 1 点耐久、`ProudSoul += 10`、按 `giveExperiencePoints(-1)` 循环消耗 10 点经验；断刀（`Broken`）— 修 `max(1, maxDamage/10)`、`ProudSoul += 20`、消耗 1 个经验等级（`addExperienceLevel(-1)`）；断刀在背包里有 `tiny_bladesoul` 时可用素材修复（不耗经验）。
   - 0.1.5 曾按「必须 Mending、1 经验修 2 耐久」实现，是误读；0.1.6 改正为上述妖刀机制。车万女仆 `EntityMaid.pickupXPOrb` 里那个 Mending 分支是原版 Mending（只处理刚捡到的经验球），与妖刀修复无关。
   - 女仆没有「选中的快捷栏格子」也没有经验等级，`MaidCombat.repairWithExperience` 映射为：主手与副手**各自独立**检查妖刀（耐久有损、每 `maidBladeExpRepairIntervalTicks`（默认 20）tick 触发；普通刀修 1 / +10 ProudSoul，断刀修最大耐久 1/10 / +20 ProudSoul；每次消耗 `maidBladeExpRepairExpCost`（默认 10）点女仆 EXP（`maid.getExp()`/`setExp()`，即女仆 GUI 里的经验；断刀的 1 个等级按点数近似）。0.1.9 之前是「主手是妖刀就不看副手」，导致双刀流时副手妖刀永远不修（0.1.10 改为 `repairOneBlade` 两只手各调一次，对应原版每把刀在各自 onUpdate 里独立吃经验）。`tiny_bladesoul` 素材修复暂未搬给女仆。
7. **游戏内配置页面** —— Forge 1.12.2 自带 `GuiConfig`（`@Mod(guiFactory = ...)` + `IModGuiFactory`），模组列表里本 mod 的「配置」按钮打开。`ModConfig` 持有 `Configuration` 实例，`TlmFixConfigGui` 用 `LocalizedConfigElement` 把 `general` 分类里的属性摊平（不手写控件），关闭时 `ModConfig.saveAndSync()` 写盘并把值刷新回静态字段。另外注册了客户端命令 `/tlmslashbladefix config`（别名 `/tlmfix`）。
   - **i18n**：Forge 的 `ConfigElement` 不翻译 `Configuration` 的属性名/注释，所以 `LocalizedConfigElement extends ConfigElement` 覆写 `getName()`/`getComment()`，读 `tlmslashbladefix.config.<属性名>.name/.comment`（找不到翻译时回退到配置原文）；界面标题读 `tlmslashbladefix.config.title`（回退 mod 名）。翻译放在 `assets/tlmslashbladefix/lang/zh_cn.lang` 与 `en_us.lang`（`en_us` 先查，中文客户端查 `zh_cn`）。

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
| `maidBackAdjustX/Y/Z` | -1.5 / -5.5 / 2.5 | 副手刀背在背上的偏移（默认同手持） |
| `disableStickAdjust` | true | 禁用潜行+木棍右击女仆调整旧入口 |
| `cleanupLegacyTags` | true | 自动清理旧入口写入的 adjustX/Y/Z（精确匹配才删） |
| `enableMaidAttack` | true | 女仆攻击复现玩家左键连段 |
| `enableMaidDualWield` | true | 双刀流（Force 连段 + Force1/2/6 副手刀出手） |
| `enableMaidRightClick` | true | 女仆战斗中模拟右键（右键连段 + 蓄力放 SA） |
| `maidRightClickCooldownTicks` | 40 | 放完 SA 到下一次右键的间隔（tick） |
| `xaeroDeathWaypoint` | true | 女仆死亡坐标消息加 Xaero 路径点点击 |
| `enablePowerHudOverride` | true | 接管 P 点 HUD（false = 恢复车万女仆原版绘制） |
| `enablePowerHud` | true | 接管后是否显示 P 点 HUD |
| `powerHudX/Y` | 0 / 0 | P 点 HUD 位置（缩放后的 GUI 像素） |
| `directAltarItemRender` | true | 祭坛物品改为直接渲染（绕开 EntityItem 路径） |
| `maidBladeExpRepair` | true | 女仆手里的妖刀拔刀剑消耗女仆经验自我修补 |
| `maidBladeExpRepairIntervalTicks` | 20 | 修补间隔（tick），同拔刀剑原版 |
| `maidBladeExpRepairExpCost` | 10 | 每步消耗的女仆经验点数 |

## 已知限制 / 未验证

- 高版本 TLM 的 `swing()` 钩子和 `AttackManager.doSlash` 体系与 1.12.2 不同，**没有移植**。
- 玩家左键里依赖 `EntityPlayer` 的位移/粒子/网络效果无法在女仆身上完全复现；空中连段（SB.MCS 跳跃攻击）未模拟，地面左键链（`Kiriage ⇄ Kiriorosi`）按 1.12.2 r33 字节码逐项对应；右键链交给 r33 自己的 `onItemRightClick`。
- 右键/SA 走的是 `EntityPlayer` 代理，SA 内部仍以代理为施放者（位置与女仆一致）。如果某个 SA 需要"玩家必须是世界里的真实实体"（按 entityId 回溯之类），可能表现异常。
- 双刀流的近似：女仆左键直接走 Force 链（原版玩家是右键 Force 链、左键仍是 Kiriage/Kiriorosi）；普通左键不触发 `ItemSlashBlade.hitEntity`（KillCount/ProudSoul 不因女仆近战命中增长，0.1.0 起就如此），双刀流只把副手刀作为出手物品结算伤害/附魔/耐久；原版 `Force3`/`Force4` 的固定伤害分支只在右键（走原版 `doAttack`）时生效，左键走 `attackEntityAsMob` 的普通攻击力；`hasScabbardInOffhand`（副手空刀鞘）与 `IsThrownOffhand` 已按原版处理。
- 未在游戏里实测（本环境不能启动游戏）；所有结论来自 1.12.2 源码与字节码。
