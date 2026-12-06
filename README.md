# SBedwarsItem

把 **BedwarsRel** 与 **ScreamingBedwars** 的原生特殊道具整合到一个插件里,运行在 ScreamingBedwars 服务器上。

> 作者:NanChi765 · 描述:Item Addon for ScreamingBedwars - Visit mc.mcyyt.cn for more info

- 不依赖 BedwarsRel(项目内的 `rel` 模式是把 BedwarsRel 的道具**行为**重新实现了一遍)
- 木有 NMS,全部走 Bukkit / ScreamingBedwars API
- BedwarsRel 的 TNT 羊按要求**不移植**(ScreamingBedwars 版本里的 `tnt_sheep` 是另一套实现)

## 功能

- `mode` 在 `rel` 与 `screaming` 之间切换,决定注册哪一套道具
- 每个道具都有独立开关(`items.<id>.enabled`),关掉就不注册、不显示在商店里
- 道具 id 存在物品 NBT(`SBedwarsItemId`)里,玩家看不到任何标记,改名/附魔也不会失效
  (极少数环境反射失败时自动退回"名字后缀"兼容模式,启动日志会说明用的是哪种)
- 统一的右键使用入口 + 冷却控制
- 与 **SBedwarsShop** 联动:`special.yml` 里的商品通过 `require-item` 绑定本插件的道具,
  没有启用/没有安装时商品自动隐藏,购买后直接 `sbwitem give` 发放

### rel 模式(7 个)

| id | 道具 | 行为 |
| --- | --- | --- |
| `arrow_blocker` | 弓箭格挡 | 右键获得 5 秒免疫箭矢护盾 |
| `magnet_shoe` | 磁铁鞋 | 右键 30 秒内自动拾取周围掉落物 |
| `protection_wall` | 保护墙 | 面朝方向立起一面 5×4 的墙,30 秒后自动消失 |
| `rescue_platform` | 救援平台 | 脚下生成 5×5 安全平台,15 秒后消失 |
| `tracker` | 追踪器 | 右键锁定最近的敌人,持续显示其位置 |
| `trap` | 陷阱 | 在脚下放置陷阱,敌人踩中减速/致盲 |
| `warp_powder` | 传送粉 | 传送到己方队伍出生点 |

### screaming 模式(12 个)

`arrow_blocker`、`protection_wall`、`rescue_platform`、`trap`、`warp_powder`(行为同上,走 screaming 版实现)
加上:

| id | 道具 | 行为 |
| --- | --- | --- |
| `auto_tnt` | 自动点燃 TNT | 放置后自动点燃,爆炸前提示 |
| `bridge_egg` | 搭桥蛋 | 掷出后沿途自动铺桥 |
| `golem` | 铁傀儡 | 召唤己方铁傀儡助战 |
| `lucky_block` | 幸运方块 | 放置后随机奖励/爆炸 |
| `popup_tower` | 弹出塔 | 一键升起带梯子的防御塔 |
| `tnt_sheep` | TNT 羊 | 召唤会自爆的羊 |
| `throwable_fireball` | 投掷火球 | 右键发射火球 |

## 配置

`plugins/SBedwarsItem/config.yml`:

```yaml
mode: rel        # rel 或 screaming
items:
  arrow_blocker:
    enabled: true
  # ... 其余 13 个 id 同理
cooldown: 1      # 右键冷却(秒)
debug: false
```

- `mode` 写 `rel`/`bedwarsrel` → 7 个道具;写 `screaming`/`sbw` → 12 个道具
- 切换模式后 `/sbwitem reload` 即可生效
- 文字都在 `language.yml`(`item.<id>.name` / `item.<id>.lore`)

## 指令与权限

| 指令 | 说明 | 权限 |
| --- | --- | --- |
| `/sbwitem reload` | 重载配置并重新注册道具 | `sbedwarsitem.admin` |
| `/sbwitem list` | 列出当前模式已注册的道具 id | `sbedwarsitem.admin` |
| `/sbwitem give <玩家> <id> [数量]` | 给玩家发放道具 | `sbedwarsitem.admin` |

别名:`/sbi`、`/sbitem`。

## 构建

```bash
gradle build          # 产物: build/libs/SBedwarsItem-1.0.jar
```

依赖已放在 `lib/`(`BedWars-API-0.2.42.2.jar`、`spigot-api-1.12.2.jar`),可离线构建。

## 安装

1. 把 `SBedwarsItem-1.0.jar` 放进 `plugins/`
2. 需要 ScreamingBedwars(`BedWars`)本体
3. 可选:SBedwarsShop(商店里才会出现特殊道具分类)、SBedwarsAddon / SBedwarsXP
4. 重启服务器,`/sbwitem list` 确认注册的道具

## 目录结构

```
src/main/java/cn/mcyyt/sbedwarsitem/
├── Main.java              插件入口
├── Config.java            配置读取
├── command/ItemCommand.java
├── listener/ItemListener.java
├── item/                  道具框架(SpecialItem/AbstractItem/Items/ItemStackFactory)
│   ├── rel/               BedwarsRel 版 7 个道具
│   └── screaming/         ScreamingBedwars 版 12 个道具
└── util/Util.java
```

## 已知限制

- 道具不会自动出现在 ScreamingBedwars 原生商店里,需要用 SBedwarsShop 的 `special.yml` 售卖,
  或由其它插件/指令发放
- `rel` 模式的道具是重新实现的行为,细节(粒子、音效)可能与 BedwarsRel 原版略有差别

## 每个道具单独选择版本 + 冷却

`config.yml` 里每个道具都可以单独写 `version` 和 `cooldown`,不再只有全局 `mode`:

```yaml
mode: rel          # 全局默认版本, 道具没写 version 时用它
cooldown: 1        # 全局默认冷却, 道具没写 cooldown 时用它

items:
  rescue_platform:
    enabled: true
    version: rel        # 这个道具用 BedwarsRel 版行为
    cooldown: 20
  auto_tnt:
    enabled: true
    version: screaming  # 这个道具用 ScreamingBedwars 版行为
    cooldown: 10
```

| 道具 id | 可用版本 | 说明 |
| --- | --- | --- |
| `arrow_blocker` | rel / screaming | 竖盾挡箭 |
| `protection_wall` | rel / screaming | 保护墙 |
| `rescue_platform` | rel / screaming | 救援平台 |
| `trap` | rel / screaming | 陷阱 |
| `warp_powder` | rel / screaming | 传送粉 |
| `magnet_shoe` | rel | 磁铁鞋(按 Shift 吸资源) |
| `tracker` | rel | 追踪器 |
| `auto_tnt` | screaming | 自动点燃 TNT |
| `bridge_egg` | screaming | 搭桥蛋 |
| `golem` | screaming | 铁傀儡 |
| `lucky_block` | screaming | 幸运方块 |
| `popup_tower` | screaming | 弹出塔 |
| `tnt_sheep` | screaming | TNT 羊 |
| `throwable_fireball` | screaming | 投掷火球 |

写错版本(例如给 `magnet_shoe` 写 `screaming`)会自动回退到另一个版本并在控制台提示。

## 在商店里卖道具(教程)

### 方式一:用 SBedwarsShop 的 special.yml(推荐)

`plugins/SBedwarsShop/special.yml` 里每一条 offer 就是一个商品,关键两点:

```yaml
shop-settings:
  index-size: 54

categories:
  special:
    target: 'usefulstuff,utility'   # 追加到已有分类里, 不新开分类
    item: NETHER_STAR               # 分类图标(如果没有 target)
    name: '&d特殊道具'
    offers:
      'offer1':
        require-item: rescue_platform  # 必须存在这个道具才显示
        row: 5
        column: 2
        price:
          - type: GOLD_INGOT
            amount: 4
        item:                          # 商店里显示的图标 + 名字 + 介绍
          type: 'BLAZE_ROD'
          name: '&e救援平台'
          lore:
            - '&7右键放置平台'
            - '&7价格: &64 金锭'
        buy-cmds:
          - 'sbwitem give {player} rescue_platform'
```

购买时执行 `buy-cmds`,`{player}` 会替换成购买的玩家名。
`require-item` 指向的 id 不存在(被 `enabled: false` 关掉)时,该商品直接不显示。
加完道具后 `/sbwshop reload` 即可生效。

### 方式二:挂到任意商店 / 命令方块 / 菜单插件

直接调用指令即可,和商店系统无关:

```
/sbwitem give <玩家> <道具id> [数量]
/sbwitem list
/sbwitem reload
```

例如在 BedWars1058 风格的 `shop.yml` 里,可以写:

```yaml
        buy-cmds:
          - 'sbwitem give {player} protection_wall'
```

## 冷却

冷却按「玩家 + 道具」单独计算,单位秒,写在 `items.<id>.cooldown`,
没写就用全局 `cooldown`。提示文字在 `language.yml` 的 `message.cooldown`,
支持 `{seconds}` 占位符。

## 可自定义的道具参数(options)

写在 `items.<id>.options.<键>` 下,改完 `/sbwitem reload` 生效。

### protection_wall 保护墙

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `width` | 5 | 墙宽(1~15) |
| `height` | 3 | 墙高(1~10) |
| `distance` | 2 | 立在身前几格(1~8) |
| `block` | BRICK | 方块材质,支持 `SANDSTONE` 或 1.12 数值 id |
| `data` | 0 | 方块数据值(染色/朝向) |
| `duration` | 15 | 存在秒数,`0` = 到游戏结束 |

### rescue_platform 救援平台

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `width` | 5 | 平台宽度 |
| `depth` | 5 | 平台深度 |
| `block` | WOOL | 方块材质 |
| `team-color` | true | 方块是羊毛时按队伍颜色染色 |
| `missing-corner` | true | 缺一个角(和参考图一致) |
| `duration` | 15 | 存在秒数,`0` = 永久 |
| `data` | 0 | 方块数据值 |

### tnt_sheep TNT 羊

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `fuse-seconds` | 8 | 引信秒数 |
| `damage` | 4.0 | 爆炸伤害/破坏力 |
| `speed` | 6.0 | 追击速度(格/秒) |
| `follow-range` | 32 | 索敌半径 |
| `team-color` | true | 羊按队伍颜色染色 |

羊身上驮着 TNT 追最近的敌人,引信结束时羊消失、TNT 正常爆炸,不掉羊肉羊毛。
---

## 近期改动(第 7 轮反馈)

### 救援平台 / 守卫墙: 默认不消失, 方块可配

```yaml
items:
  rescue_platform:
    options:
      width: 5             # 东西向格数
      depth: 5             # 南北向格数
      block: 'SLIME_BLOCK' # 平台方块, 默认粘液块
      team-color: true     # 方块是羊毛/染色玻璃/染色粘土时染成队伍色
      missing-corner: true # 5x5 少一个角
      duration: 0          # 0 = 不消失(默认), 大于 0 是存在秒数
  protection_wall:
    options:
      width: 5
      height: 3
      distance: 2
      block: 'BRICK'       # 默认砖块
      duration: 0          # 默认不消失
```

### 每个道具都能在 cfg 里改名字 / 说明

```yaml
items:
  protection_wall:
    name: '&e守卫墙'        # 物品显示名(支持 & 颜色)
    lore:
      - '&7右键使用'
```

不写就回退到 language.yml 的 `item.<id>.name` / `item.<id>.lore`。

### TNT 羊现在会追人

- 羊关掉 AI, 但保留重力, 由插件每 tick 传送式迈步追最近的敌人(速度 = `speed` 格/秒), 遇到 1 格高的坎会自己抬脚;
- TNT 一直骑在羊身上(传送后会重新挂载), 引信结束前羊先被移除, 所以不会掉羊肉羊毛;
- 可配: `fuse-seconds / damage / speed / follow-range / team-color`。

### 兼容老 BedwarsItem 的刷怪指令

| 指令 | 说明 |
|---|---|
| `/sbwitem`(`/sbi` `/sbitem` `/bedwarsitem` `/bwitem`) | `reload` / `list` / `give <玩家> <id> [数量]` |
| `/spawnzombies [地图]` | 每队出生点朝中心 3 格刷僵尸, 数量 `mobs.zombie-count`(默认 2) |
| `/spawnpigzombies [地图]` | 地图区域中心刷僵尸猪人, 数量 `mobs.pig-zombie-count`(默认 3) |

## 第 8 轮反馈相关

- 背包图标与放出来的方块分开配置: `items.<id>.item` / `items.<id>.item-data` 决定手里拿的物品,
  `items.<id>.options.block` 决定放出来的方块(例: 救援平台 = 烈焰棒 + 粘液块)。
- 救援平台默认 5x5 **四个角各缺一格**(共 21 块); `missing-corner: false` 可恢复完整 5x5。
- 守卫墙 / 救援平台新增 `can-break`(默认 false, 挖不了) 与 `can-explode`(默认 true, 可以炸),
  两者独立; 被保护的方块登记在 `PlacedBlocks`, 玩家挖掘与爆炸都会被拦截。
- `auto_tnt` 新增 `fuse-ticks` / `power` / `block-breaking`: 可调引信、爆炸威力(范围与伤害)与是否破坏地形。
- `config.yml` 新增 `messages.use` / `messages.cooldown`: 关掉道具使用与冷却提示。
- 所有道具的显示名字都能在 `items.<id>.name` 里改, 说明文字在 `language.yml`。
- `/sbwitem give` 由商店自动调用时不再往控制台刷"已给予 xxx"(仅 `debug: true` 时打印)。

## 第 9 轮反馈(2026-11-27)

### 新增 hyt 模式
每个道具都可以单独写 `version: rel / screaming / hyt`：

| 道具 | hyt 行为 |
| --- | --- |
| `auto_tnt` | 华雨庭自制 TNT：右键放一个点燃的 TNT，可配置 `fuse-ticks`、`power`、`damage`、`kill-distance`、`damage-self`、`same-team-damage`、`block-breaking` |
| `throwable_fireball` | 华雨庭火球：`yield`、`velocity`、`damage`、`damage-self`、`same-team-damage`、`block-breaking`、`incendiary` |
| `bridge_egg` | 华雨庭十字桥：`block`、`data`、`step`、`min-distance`、`max-blocks` |
| `explosion_proof` | 新增道具「防爆玻璃」：准星处放玻璃，能挖但炸不掉；`all-glass: true` 时所有玻璃都免疫爆炸 |
| `protection_wall` | 4x4 砂岩，可挖可炸（和 BedWarsItem 一致） |

### 伤害规则(自制 TNT / 火球)
- `damage-self: false` 不伤害放的人，`same-team-damage: false` 不伤害队友
- `kill-distance` 内直接秒杀，`damage > 0` 时用固定伤害
- `block-breaking: false` 时爆炸不会破坏任何方块

### TNT 羊追踪修复
- 出生点如果卡在方块里会自动往上抬
- 追踪改为「平走 → 抬一格 → 抬两格 → 下一格 → 只走 X → 只走 Z」六种候选，
  撞墙会沿墙滑行，不再卡死；跨区块时自动加载区块
- 传送后自动把 TNT 重新挂回羊身上，`debug: true` 时每 20 tick 打印追踪距离

### 提示文案
- 守卫墙 / 救援平台只提示「已生成XX」，不再带「多少块、持续多久」
- 所有提示可用 `messages.use: false` / `messages.cooldown: false` 关闭
## 第 10 轮更新(TNT 羊 / 提示开关)

- **TNT 羊重写**：原版羊没有攻击目标，单靠 `setTarget` 不会追人，因此改为**插件自己每 2 tick 传送式迈步**（步长 = `speed` 格/秒 换算），撞墙会自动抬高/侧移，保证一定能追人；TNT 掉下来会自动重新挂回羊身上。
- 新增选项（`items.tnt_sheep.options`）：`damage-self`（爆炸是否伤害自己，默认 false）、`same-team-damage`（是否伤害队友，默认 false）、`kill-distance`（多少格内秒杀，0 = 关）、`block-breaking`（是否炸坏地形，默认 true）。
- **生成提示总开关**：`messages.generate`，默认 **false**（不显示"已生成 / 已放出"这类提示，只有加进 `plugins/SBedwarsShop/special.yml` 的特殊道具才会用到）。
- 搭桥蛋现在可以通过商店 `item-replacements` 自动接入：`EGG: bridge_egg`。
## 第 11 轮更新

- 搭桥蛋: 蛋落地后会消失, 现在改为每 2 tick 记录蛋的位置, 蛋碎裂后从最后位置继续铺桥(hyt 模式还会沿飞行方向再补一格), 不会再"甩出去没反应".
- TNT 羊: 抄 ScreamingBedwars 的做法, 反射给羊装上 FloatGoal / MeleeAttackGoal / RandomStrollGoal / RandomLookaround 并每 10 tick 重新 setTarget, 羊会真的跑过去追人; 装不上 AI 的端自动退回传送式追赶. 新增 options: `invulnerable`(默认 true, 玩家打不死; 设 false 可被打死且不掉肉/毛)、`use-ai`、`ai-retarget-ticks`.
- 守卫墙/砂岩/砖头抗爆值高, 原版爆炸算不进去, 现在爆炸时会把"允许被炸"的插件方块强行加入爆炸列表, 所以 TNT 能炸掉守卫墙.
- 救援平台: 使用前检查脚下那一层, 只要有一格是空气/液体(即悬空)才允许放置, 站在实地上会提示"脚下没有空位".
- `messages.generate` 总开关(默认 false): "已生成 XX" 这类提示默认不再发送, 需要的话在 config.yml 里打开.