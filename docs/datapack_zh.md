[← 返回主页](../README_zh.md) · [English](datapack.md) | **简体中文** · [KubeJS 指南](kubejs_zh.md) · [联动与配置](integrations_and_config_zh.md)

# 数据包配置指南（Datapack）

NekoShop 完全支持数据驱动。修改数据包后在游戏内执行 `/reload` 即可热重载，并自动同步至所有在线客户端。

## 目录结构

```text
data/<命名空间>/nekoshop/
├── coins/       # 额外实体货币定义（可选）
├── categories/  # 左侧商品分类
├── groups/      # 共享限额 / 共享冷却商品组
└── offers/      # 商店交易条目（购买 / 出售 / 以物易物 / 混合）
```

每个 JSON 文件的资源 ID 规则为 `<命名空间>:<相对路径（去掉 .json）>`。
例如：`data/mypack/nekoshop/offers/materials/diamond.json` 对应的 ID 为 `mypack:materials/diamond`。

---

## 1. 实体货币（`nekoshop/coins/*.json`）

> **说明**：内置货币（`nekoshop:copper_coin`、`silver_coin`、`gold_coin`、`platinum_coin`）以及任何继承自 `PhysicalCoinItem` 的物品（包括 KubeJS 通过 `'nekoshop:coin'` 注册的货币）都会**自动识别**，无需编写 JSON。`nekoshop/coins/` 仅用于将普通物品（如原版绿宝石）映射为实体货币。

```json
{
  "item": "minecraft:emerald",
  "value": 50,
  "allow_withdraw": true,
  "allow_deposit": true,
  "nbt": "{CustomCoin:1b}"
}
```

| 字段 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `item` | `string` | *（必填）* | 物品注册 ID |
| `value` | `long` | `1` | 单枚对应的虚拟货币面额（最小 `1`） |
| `nbt` | `string \| object` | `null` | 可选 SNBT 字符串或 JSON 对象；存入时需匹配，取出时自动附带 |
| `allow_withdraw` | `boolean` | `true` | 是否允许从余额取出为该物品 |
| `allow_deposit` | `boolean` | `true` | 是否允许将该物品存入为虚拟货币 |

---

## 2. 商品分类（`nekoshop/categories/*.json`）

```json
{
  "name": "mypack.shop.category.materials",
  "description": { "text": "常见矿石、金属锭与宝石补给", "color": "gray" },
  "icon_item": "minecraft:diamond",
  "sort_order": 10,
  "enabled": true,
  "required_advancement": "minecraft:story/mine_diamond",
  "min_permission_level": 0
}
```

| 字段 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `name` | `string \| 文本组件 JSON` | 自动键 `nekoshop.<ns>.category.<path>`（fallback 为路径名） | 分类显示名称；写字符串时按翻译键解析（未命中翻译时直接显示原文本） |
| `description` | `string \| 文本组件 JSON` | `""` | 鼠标悬浮分类时显示的描述 |
| `icon_item` | `string` | `"minecraft:emerald"` | 分类图标物品 ID |
| `sort_order` | `int` | `0` | 侧边栏排序权重（升序） |
| `enabled` | `boolean` | `true` | 设为 `false` 可禁用隐藏该分类 |
| `required_advancement` | `string` | `null` | 可选，进入/兑换该分类所需的前置进度 |
| `min_permission_level` | `int` | `0` | 最低权限等级（`0`–`4`） |

---

## 3. 共享限额商品组（`nekoshop/groups/*.json`）

属于同一个 `group` 的所有商品会共享同一份限购额度与冷却时间，在商店列表中自动相邻排列，且鼠标悬浮任意一项时同组所有商品会在列表/卡片模式下同步触发分组高亮光晕。

```json
{
  "name": "树苗补给组",
  "description": "所有树苗共享每小时 10 次购买额度。",
  "max_uses": 10,
  "limit_scope": "player",
  "reset_policy": "interval",
  "reset_interval_seconds": 3600,
  "align_fixed_reset_window": false,
  "mc_day_interval": 1,
  "cooldown_seconds": 0,
  "highlight_color": "#55FF55",
  "sort_order": 5
}
```

| 字段 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `name` | `string \| 文本组件 JSON` | 自动键 `nekoshop.<ns>.group.<path>` | 商品组显示名称 |
| `description` | `string \| 文本组件 JSON` | `""` | 商品组描述 |
| `max_uses` | `int` | `0` | 同组共享的限购总次数（`0` 表示不限） |
| `limit_scope` | `string` | `max_uses > 0` 时为 `"player"`，否则 `"none"` | `"none"`、`"player"`（个人）、`"team"`（团队共享）、`"global"`（全服共享） |
| `reset_policy` | `string` | `"never"` | `"never"`（永久）、`"interval"`（固定秒数）、`"daily"`（每日）、`"weekly"`（每周）、`"monthly"`（每月）、`"mc_day"`（游戏日） |
| `reset_interval_seconds` | `long` | `0` | 当 `reset_policy` 为 `"interval"` 时的重置周期（秒） |
| `align_fixed_reset_window` | `boolean` | `false` | `false` = 从满额度首次交易开始滚动计时；`true` = 按固定自然日/时钟边界对齐重置 |
| `mc_day_interval` | `int` | `1` | 当 `reset_policy` 为 `"mc_day"` 时的游戏日间隔 |
| `cooldown_seconds` | `long` | `0` | 组内共享的单次交易冷却时间（秒） |
| `highlight_color` | `string \| int` | `"#55FFFF"` | 分组高亮色，支持 `"#RRGGBB"`、`"#AARRGGBB"`、`"0x..."` 或整数 ARGB |
| `sort_order` | `int` | `0` | 商品组排序权重 |

---

## 4. 商店交易条目（`nekoshop/offers/*.json`）

### 基本结构

```json
{
  "category": "mypack:materials",
  "group": "mypack:sapling_bundle",
  "name": "橡树树苗",
  "description": "属于树苗补给组，与同组其他树苗共享限购额度。",
  "type": "buy",
  "inputs": {
    "currency": 10,
    "items": [
      { "item": "minecraft:dirt", "count": 1 }
    ]
  },
  "outputs": {
    "currency": 0,
    "items": [
      { "item": "minecraft:oak_sapling", "count": 1 }
    ]
  },
  "rules": { },
  "sort_order": 0,
  "enabled": true
}
```

- `type` 可省略，NekoShop 会根据输入/输出自动判定为 `"buy"`（货币买物品）、`"sell"`（物品换货币）、`"barter"`（以物易物）或 `"mixed"`（混合）。
- 同时支持顶层简写字段 `currency_input`、`item_inputs`、`currency_output`、`item_outputs`，以及单物品对象 `inputs.item` / `outputs.item`。

### 物品输入格式（`inputs.items[]`）

支持三种写法：

1. **指定物品**（可选 `nbt` 与 `strict_nbt`）：
   ```json
   { "item": "minecraft:iron_ingot", "count": 4 }
   ```
   ```json
   { "item": "minecraft:potion", "count": 1, "nbt": "{Potion:\"minecraft:healing\"}", "strict_nbt": true }
   ```
2. **物品标签**：
   ```json
   { "tag": "minecraft:logs", "count": 16 }
   ```
3. **标准原版 / Forge `Ingredient`**（支持复合 Ingredient、`forge:partial_nbt`、`forge:nbt` 等）：
   ```json
   {
     "ingredient": { "tag": "forge:ingots/iron" },
     "count": 8,
     "label": "任意铁锭"
   }
   ```

### 物品输出格式（`outputs.items[]`）

```json
{ "item": "minecraft:enchanted_book", "count": 1, "nbt": "{StoredEnchantments:[{id:\"minecraft:mending\",lvl:1s}]}" }
```

---

## 5. 交易规则字段（`rules`）

| 字段 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `max_uses` | `int` | `0` | 单商品限购次数（`0` = 不限） |
| `limit_scope` | `string` | `max_uses > 0` 时为 `"player"`，否则 `"none"` | `"none"`、`"player"`（个人）、`"team"`（FTB 队伍共享，未入队按个人算）、`"global"`（全服限量） |
| `reset_policy` | `string` | `"never"` | `"never"`、`"interval"`、`"daily"`、`"weekly"`、`"monthly"`、`"mc_day"` |
| `reset_interval_seconds` | `long` | `0` | `reset_policy` 为 `"interval"` 时的秒数 |
| `align_fixed_reset_window` | `boolean` | `false` | `false` = 交易触发滚动计时；`true` = 按固定自然时间窗口对齐重置 |
| `mc_day_interval` | `int` | `1` | `reset_policy` 为 `"mc_day"` 时的游戏日间隔 |
| `cooldown_seconds` | `long` | `0` | 每次交易后的冷却时间（秒） |
| `account_policy` | `string` | `"any"` | `"any"`（任意账户）、`"personal_only"`（仅个人账户）、`"team_only"`（仅团队账户） |
| `price_scaling` | `object` | `{ "mode": "none" }` | 阶梯涨价配置（见下方） |
| `required_advancement` | `string` | `null` | 所需前置进度 ID |
| `min_permission_level` | `int` | `0` | 最低 OP 权限等级（`0`–`4`） |
| `allowed_dimensions` | `string[]` | `[]` | 限制仅在指定维度可兑换（如 `["minecraft:the_nether"]`） |
| `require_unlock` | `boolean` | `false` | 是否需要通过 FTB Quests 的 `nekoshop:unlock_offer` 奖励解锁 |
| `unlock_key` | `string` | `null` | 自定义共享解锁键（如 `"mypack:tier_2"`），配置后会自动启用 `require_unlock` |
| `lock_hint` | `string \| 文本组件 JSON` | `""` | 未解锁时在 Tooltip 中显示的自定义提示 |
| `required_ftb_quest` | `string` | `null` | 需完成的 FTB Quests 任务十六进制 ID |
| `hide_when_locked` | `boolean` | `false` | 未解锁时是否在商店中完全隐藏 |
| `hide_when_sold_out` | `boolean` | `false` | 额度用完（售罄）时是否隐藏 |
| `allow_bulk` | `boolean` | `true` | 是否允许 Shift+左键批量兑换 |
| `max_per_transaction` | `int` | `64` | 单次批量兑换数量上限 |
| `drop_overflow` | `boolean` | `false` | `false` = 背包满时阻止交易；`true` = 溢出物品掉落在脚下 |

### 阶梯涨价（`rules.price_scaling`）

```json
"price_scaling": {
  "mode": "linear",
  "step": 0.25,
  "max_multiplier": 3.0
}
```

- `"linear"`（线性）：倍率 = `min(max_multiplier, 1 + step * 已兑换次数)`（如 `step: 0.25` 表示每次 +25%）。
- `"multiplicative"`（指数）：倍率 = `min(max_multiplier, step ^ 已兑换次数)`（如 `step: 1.15` 表示每次 ×1.15）。

---

## 6. 常用示例

### 按标签出售物品换货币
```json
{
  "category": "mypack:recycle",
  "name": "原木收购",
  "inputs": {
    "items": [{ "tag": "minecraft:logs", "count": 16 }]
  },
  "outputs": {
    "currency": 25
  },
  "rules": {
    "max_uses": 20,
    "limit_scope": "player",
    "reset_policy": "daily"
  }
}
```

### 以物易物（物品换物品）
```json
{
  "category": "mypack:barter",
  "name": "煤炭换铁锭",
  "inputs": {
    "items": [{ "item": "minecraft:coal", "count": 8 }]
  },
  "outputs": {
    "items": [{ "item": "minecraft:iron_ingot", "count": 2 }]
  }
}
```

### 任务解锁商品
```json
{
  "category": "mypack:special",
  "name": "§d鞘翅（任务解锁）",
  "inputs": { "currency": 10000 },
  "outputs": { "items": [{ "item": "minecraft:elytra", "count": 1 }] },
  "rules": {
    "require_unlock": true,
    "unlock_key": "mypack:endgame_unlock",
    "lock_hint": "完成终章任务后解锁购买。",
    "max_uses": 1,
    "limit_scope": "player",
    "reset_policy": "never",
    "allow_bulk": false
  }
}
```

---

## 7. 本地化与彩色文本

`name`、`description`、`lock_hint` 均支持两种写法：
1. **字符串**：按 `Component.translatable(raw)` 解析，可直接填语言文件翻译键（如 `"mypack.offer.diamond"`），也可直接写带 `§` 颜色代码的文本（如 `"§d鞘翅"`）。
2. **完整原版文本组件 JSON**（对象或数组）：如 `{"translate": "mypack.offer.diamond", "fallback": "钻石", "color": "aqua", "bold": true}`。
