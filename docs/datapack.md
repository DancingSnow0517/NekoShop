[← Back to README](../README.md) · **English** | [简体中文](datapack_zh.md) · [KubeJS Guide](kubejs.md) · [Integrations & Config](integrations_and_config.md)

# Datapack Guide

NekoShop is fully data-driven. All shop entries reload live with `/reload` and are automatically synced to connected clients.

## Directory Layout

```text
data/<namespace>/nekoshop/
├── coins/       # Additional physical currency items (optional)
├── categories/  # Shop categories shown in the left sidebar
├── groups/      # Shared-quota & shared-cooldown offer groups
└── offers/      # Shop trades (buy / sell / barter / mixed)
```

Each file's resource ID is `<namespace>:<relative_path_without_json>`.
For example, `data/mypack/nekoshop/offers/materials/diamond.json` produces ID `mypack:materials/diamond`.

---

## 1. Physical Coins (`nekoshop/coins/*.json`)

> **Note:** Built-in coins (`nekoshop:copper_coin`, `silver_coin`, `gold_coin`, `platinum_coin`) and any `PhysicalCoinItem` subclass (including KubeJS `'nekoshop:coin'` items) are **auto-discovered** and do not need JSON files. Use `nekoshop/coins/` only to register ordinary items (e.g., `minecraft:emerald`) as physical currency.

```json
{
  "item": "minecraft:emerald",
  "value": 50,
  "allow_withdraw": true,
  "allow_deposit": true,
  "nbt": "{CustomCoin:1b}"
}
```

| Field | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `item` | `string` | *(required)* | Item registry ID |
| `value` | `long` | `1` | Virtual currency value per item (minimum `1`) |
| `nbt` | `string \| object` | `null` | Optional SNBT string or JSON NBT required to match & granted on withdraw |
| `allow_withdraw` | `boolean` | `true` | Whether players can withdraw balance into this item |
| `allow_deposit` | `boolean` | `true` | Whether players can deposit this item into virtual currency |

---

## 2. Categories (`nekoshop/categories/*.json`)

```json
{
  "name": "mypack.shop.category.materials",
  "description": { "text": "Ores, ingots, and gems", "color": "gray" },
  "icon_item": "minecraft:diamond",
  "sort_order": 10,
  "enabled": true,
  "required_advancement": "minecraft:story/mine_diamond",
  "min_permission_level": 0
}
```

| Field | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `name` | `string \| Component JSON` | Auto key `nekoshop.<ns>.category.<path>` (fallback: path) | Display name; plain strings are treated as translation keys (raw text also renders as-is if untranslated) |
| `description` | `string \| Component JSON` | `""` | Tooltip description shown when hovering the category |
| `icon_item` | `string` | `"minecraft:emerald"` | Item ID rendered as the category icon |
| `sort_order` | `int` | `0` | Ascending order in the sidebar |
| `enabled` | `boolean` | `true` | Set `false` to hide/disable without deleting the file |
| `required_advancement` | `string` | `null` | Optional advancement required to trade in this category |
| `min_permission_level` | `int` | `0` | Minimum OP permission level (`0`–`4`) |

---

## 3. Shared Offer Groups (`nekoshop/groups/*.json`)

Offers assigned to the same `group` share a single usage quota and/or cooldown, stay grouped together in the UI, and glow together on hover in both List and Card views.

```json
{
  "name": "Sapling Bundle",
  "description": "All saplings share 10 purchases per hour.",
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

| Field | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `name` | `string \| Component JSON` | Auto key `nekoshop.<ns>.group.<path>` | Group display name |
| `description` | `string \| Component JSON` | `""` | Group description |
| `max_uses` | `int` | `0` | Shared usage cap (`0` = unlimited) |
| `limit_scope` | `string` | `"player"` if `max_uses > 0` else `"none"` | `"none"`, `"player"`, `"team"`, `"global"` |
| `reset_policy` | `string` | `"never"` | `"never"`, `"interval"`, `"daily"`, `"weekly"`, `"monthly"`, `"mc_day"` |
| `reset_interval_seconds` | `long` | `0` | Interval in seconds when `reset_policy` is `"interval"` |
| `align_fixed_reset_window` | `boolean` | `false` | `false` = rolling timer starts upon first trade from full quota; `true` = aligned to fixed clock/calendar boundaries |
| `mc_day_interval` | `int` | `1` | Number of in-game days when `reset_policy` is `"mc_day"` |
| `cooldown_seconds` | `long` | `0` | Shared cooldown in seconds between trades in this group |
| `highlight_color` | `string \| int` | `"#55FFFF"` | Hex color (`"#RRGGBB"`, `"#AARRGGBB"`, `"0x..."`) or ARGB integer used for group accent bar & hover glow |
| `sort_order` | `int` | `0` | Group ordering priority |

---

## 4. Offers (`nekoshop/offers/*.json`)

### Structure Overview

```json
{
  "category": "mypack:materials",
  "group": "mypack:sapling_bundle",
  "name": "Oak Sapling",
  "description": "Shares hourly quota with other saplings.",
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

- `type` is optional — if omitted, NekoShop auto-detects `"buy"` (currency → items), `"sell"` (items → currency), `"barter"` (items → items), or `"mixed"`.
- Shorthand top-level keys `currency_input`, `item_inputs`, `currency_output`, `item_outputs`, as well as single-object `inputs.item` / `outputs.item`, are also supported.

### Item Inputs (`inputs.items[]`)

Each item requirement supports three formats:

1. **Specific item** (optional `nbt` & `strict_nbt`):
   ```json
   { "item": "minecraft:iron_ingot", "count": 4 }
   ```
   ```json
   { "item": "minecraft:potion", "count": 1, "nbt": "{Potion:\"minecraft:healing\"}", "strict_nbt": true }
   ```
2. **Item tag**:
   ```json
   { "tag": "minecraft:logs", "count": 16 }
   ```
3. **Standard Vanilla / Forge `Ingredient`** (supports compound ingredients, `forge:partial_nbt`, `forge:nbt`, etc.):
   ```json
   {
     "ingredient": { "tag": "forge:ingots/iron" },
     "count": 8,
     "label": "Any Iron Ingot"
   }
   ```

### Item Outputs (`outputs.items[]`)

```json
{ "item": "minecraft:enchanted_book", "count": 1, "nbt": "{StoredEnchantments:[{id:\"minecraft:mending\",lvl:1s}]}" }
```

---

## 5. Offer Rules (`rules`)

| Field | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `max_uses` | `int` | `0` | Per-offer usage limit (`0` = unlimited) |
| `limit_scope` | `string` | `"player"` if `max_uses > 0` else `"none"` | `"none"`, `"player"`, `"team"` (shared by FTB Team; falls back to player if solo), `"global"` (server-wide) |
| `reset_policy` | `string` | `"never"` | `"never"`, `"interval"`, `"daily"`, `"weekly"`, `"monthly"`, `"mc_day"` |
| `reset_interval_seconds` | `long` | `0` | Seconds per reset cycle when `reset_policy` is `"interval"` |
| `align_fixed_reset_window` | `boolean` | `false` | `false` = countdown starts when trading from full quota; `true` = aligned to fixed wall-clock / calendar boundaries |
| `mc_day_interval` | `int` | `1` | Game days per reset cycle when `reset_policy` is `"mc_day"` |
| `cooldown_seconds` | `long` | `0` | Cooldown in seconds after each trade |
| `account_policy` | `string` | `"any"` | `"any"`, `"personal_only"`, `"team_only"` |
| `price_scaling` | `object` | `{ "mode": "none" }` | Dynamic currency cost scaling per use (see below) |
| `required_advancement` | `string` | `null` | Advancement ID required to unlock |
| `min_permission_level` | `int` | `0` | Minimum OP permission level (`0`–`4`) |
| `allowed_dimensions` | `string[]` | `[]` | Restrict trade to specific dimensions (e.g. `["minecraft:the_nether"]`) |
| `require_unlock` | `boolean` | `false` | Requires unlocking via FTB Quests `nekoshop:unlock_offer` reward |
| `unlock_key` | `string` | `null` | Shared unlock key (e.g. `"mypack:tier_2"`); setting it automatically enables `require_unlock` |
| `lock_hint` | `string \| Component JSON` | `""` | Custom hint displayed on locked offers |
| `required_ftb_quest` | `string` | `null` | FTB Quests quest hex ID that must be completed |
| `hide_when_locked` | `boolean` | `false` | Hide the offer completely while locked |
| `hide_when_sold_out` | `boolean` | `false` | Hide the offer when remaining uses reach `0` |
| `allow_bulk` | `boolean` | `true` | Allow Shift+Click bulk trading |
| `max_per_transaction` | `int` | `64` | Maximum quantity per single transaction |
| `drop_overflow` | `boolean` | `false` | `false` = fail trade if inventory is full; `true` = drop overflow items on the ground |

### Price Scaling (`rules.price_scaling`)

```json
"price_scaling": {
  "mode": "linear",
  "step": 0.25,
  "max_multiplier": 3.0
}
```

- `"linear"`: multiplier = `min(max_multiplier, 1 + step * usedCount)` (e.g., `step: 0.25` → +25% per purchase).
- `"multiplicative"`: multiplier = `min(max_multiplier, step ^ usedCount)` (e.g., `step: 1.15` → ×1.15 per purchase).

---

## 6. Examples

### Sell Items by Tag
```json
{
  "category": "mypack:recycle",
  "name": "Sell Logs",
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

### Barter (Item for Item)
```json
{
  "category": "mypack:barter",
  "name": "Coal to Iron",
  "inputs": {
    "items": [{ "item": "minecraft:coal", "count": 8 }]
  },
  "outputs": {
    "items": [{ "item": "minecraft:iron_ingot", "count": 2 }]
  }
}
```

### Quest-Unlocked Offer
```json
{
  "category": "mypack:special",
  "name": "§dElytra (Quest Unlock)",
  "inputs": { "currency": 10000 },
  "outputs": { "items": [{ "item": "minecraft:elytra", "count": 1 }] },
  "rules": {
    "require_unlock": true,
    "unlock_key": "mypack:endgame_unlock",
    "lock_hint": "Complete the End Chapter quest to unlock.",
    "max_uses": 1,
    "limit_scope": "player",
    "reset_policy": "never",
    "allow_bulk": false
  }
}
```

---

## 7. Localization & Styled Text

Fields `name`, `description`, and `lock_hint` accept:
1. A **plain string**: parsed as `Component.translatable(raw)`. Put a translation key (like `"mypack.offer.diamond"`) or literal text with optional `§` formatting codes (like `"§dElytra"`).
2. A **full Minecraft JSON Text Component** (object or array): e.g. `{"translate": "mypack.offer.diamond", "fallback": "Diamond", "color": "aqua", "bold": true}`.
