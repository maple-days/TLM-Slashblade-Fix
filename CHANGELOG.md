# Changelog

## 0.1.0

- 女仆手持拔刀剑时改用本 mod 的固定偏移（默认 -1.5 / -5.5 / 2.5，可在配置中改），不再依赖/修改拔刀剑 NBT
- 禁用「潜行 + 木棍右击女仆」的旧入口（车万女仆 1.2.5 的 `SlashBladeEvent`）
- 自动清除旧入口写进拔刀剑的 `adjustX/Y/Z`（仅当三个值恰好等于旧入口写入值）
- 女仆用拔刀剑攻击时复现玩家左键的连段（推进 ComboSequence、LastActionTime、重置目标无敌时间、挥砍音效；Force5/Force6/SSlashBlade 触发斩击波）；不处理右键与 SA
