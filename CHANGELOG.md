# Changelog

## 0.1.10

- 修正副手背刀偏移配置不生效：`renderBack` 在 `StandbyRenderType != 1`（副手强制为 3）时会把 X/Z 的 adjust 清零；现在把它的第一处 `GL11.glTranslatef` 重定向为女仆按 `maidBackAdjustX/Y/Z` 三轴平移
- 修正女仆副手妖刀不自我修复：主手与副手各自独立结算经验修补（之前主手是妖刀就不再看副手）

## 0.1.9

- 修正女仆副手拔刀剑「背在背上」（`LayerSlashBlade.renderBack`）的渲染偏移：之前它读刀 NBT 的 `adjustX/Y/Z`（一般 0），现在女仆改用 `maidBackAdjustX/Y/Z`（默认与手持偏移相同）

## 0.1.8

- 游戏内配置界面支持 i18n：配置项名称、说明、界面标题改从本 mod 的 `lang` 文件取（`zh_cn` / `en_us`），缺失翻译时回退到配置原文

## 0.1.7

- 女仆双刀流：主副手各持拔刀剑时，左键攻击走拔刀剑的 `Force1→…→Force6` 连段链，`Force1`/`Force2`/`Force6` 按原版 `attackTargetEntity` 的换手规则由副手刀出手（手部对调后结算攻击，换回）；右键连段体用原版的 Force 链与副手换手攻击（代理副手已同步）
- 右键连段不再要求主手刀带附魔（原版 `onItemRightClick` 对任何刀都生效）；只有蓄力/放 SA 仍要求 `Enchanted` 且未 `Broken`

## 0.1.6

- 修正妖刀自我修补的实现：不再要求「经验修补（Mending）」附魔，改为按拔刀剑自带的妖刀（`SwordType.Bewitched`）机制，用女仆的 EXP 自我修复（普通妖刀每 20 tick 修 1 点、+10 ProudSoul、消耗 10 点经验；断刀修最大耐久 1/10、+20 ProudSoul）

## 0.1.5

- 女仆手里的经验修补（Mending）拔刀剑现在会消耗女仆自己的经验（TLM EXP 数值）来自我修补，换算同原版 Mending（1 点经验 = 2 点耐久，按 `Item.getXpRepairRatio`）
- 新增游戏内配置界面：模组列表里本 mod 的「配置」按钮，或客户端命令 `/tlmslashbladefix config`（别名 `/tlmfix`）

## 0.1.4

- 新增 Xaero's Minimap 兼容：女仆死亡位置消息的坐标可点击，生成 `xaero_waypoint_add:` 命令走 Xaero 的路径点新建界面（JourneyMap 的 `/jm wpedit` 保留）
- 手持御币时的 P 点 HUD 改为可配置：`enablePowerHud` 开关 + `powerHudX/Y` 位置（缩放后 GUI 像素）
- 祭坛上的物品改为直接 `RenderItem` 渲染（绕开 1.12.2 的 `EntityItem` + `RenderManager.renderEntity` 路径），尝试解决 Nothirium 下不显示的问题

## 0.1.3

- 修正女仆击杀怪物后服务器崩溃：`EntityLivingBase.attackingPlayer` 被设成了代理，死亡掉落经验时被其他 mod 强转 `EntityPlayerMP`（Nebula PlayerHurtMobEvent）。清理逻辑改为把它换回女仆的主人（在线时）或清空

## 0.1.2

- 修正女仆持刀位置：补上 `LayerSlashBlade.render` 的 adjustX/Y/Z 重定向（0.1.1 只改了 `ItemRendererBaseWeapon`，而女仆的刀实际由 LayerSlashBlade 画）
- 修正右键/SA 导致的服务端崩溃：把被打怪指向 `MaidProxyPlayer` 的 revengeTarget/attackTarget 还原为女仆；代理 `attackEntityFrom` 一律拒绝
- 修复 mod description 乱码：`mod_description` 改为与兄弟仓库一致的 ASCII 英文（Gradle 以 ISO-8859-1 读 `gradle.properties`）

## 0.1.1

- 女仆战斗中模拟右键：右键连段（`ItemSlashBlade.onItemRightClick`）+ 蓄力后释放 SA（`doChargeAttack`，仅 `Enchanted` 且未断的刀）；参数可配置
- 修正左键连段：1.12.2 r33 的左键走 `getNextComboSeq(..., false, ...)` 分支（地面 `Kiriage ⇄ Kiriorosi`、空中 `Iai`）；0.1.0 误用了右键分支（`Saya1 → Saya2 → ...`）
- 新增 `MaidProxyPlayer`：仅在服务端使用、不加入世界，用来容器化运行只接受 `EntityPlayer` 的拔刀剑代码

## 0.1.0

- 女仆手持拔刀剑时改用本 mod 的固定偏移（默认 -1.5 / -5.5 / 2.5，可在配置中改），不再依赖/修改拔刀剑 NBT
- 禁用「潜行 + 木棍右击女仆」的旧入口（车万女仆 1.2.5 的 `SlashBladeEvent`）
- 自动清除旧入口写进拔刀剑的 `adjustX/Y/Z`（仅当三个值恰好等于旧入口写入值）
- 女仆用拔刀剑攻击时复现玩家左键的连段（推进 ComboSequence、LastActionTime、重置目标无敌时间、挥砍音效；Force5/Force6/SSlashBlade 触发斩击波）；不处理右键与 SA
