<div align="center">

# NekoShop

**A data-driven & KubeJS-ready virtual currency shop mod for Minecraft Forge 1.20.1**

**English** | [简体中文](README_zh.md)

</div>

---

## Documentation

| Guide | English | 简体中文 |
| :--- | :--- | :--- |
| **Datapack Guide** (Coins, Categories, Groups, Offers, Rules) | [docs/datapack.md](docs/datapack.md) | [docs/datapack_zh.md](docs/datapack_zh.md) |
| **KubeJS 6 Guide** (Coin Item Builder, `NekoShopEvents.register`, Wrappers) | [docs/kubejs.md](docs/kubejs.md) | [docs/kubejs_zh.md](docs/kubejs_zh.md) |
| **Integrations & Config** (FTB Teams, FTB Quests, FTB Library, Configs) | [docs/integrations_and_config.md](docs/integrations_and_config.md) | [docs/integrations_and_config_zh.md](docs/integrations_and_config_zh.md) |

---

## Features

- **Unified Virtual Currency System**
  - **Personal Account** stored directly in each player's capability data (loaded on demand, preserved across death).
  - **Team Account** (optional, requires **FTB Teams**) stored in team extra data, with per-team withdrawal/transfer permission (`allow_member_withdraw`) and automatic refund to the team owner on disband.
  - **Physical Currency Coins**: Built-in Copper (`1`), Silver (`10`), Gold (`100`), and Platinum (`1000`) coins, plus custom coins via Datapacks or KubeJS (`'nekoshop:coin'`). Right-click to deposit 1 coin (Shift + Right-click for the whole stack) into your preferred account (Personal or Team).
- **Four Trade Modes**
  - **Buy**: Virtual currency → Items
  - **Sell**: Items / Tags / Ingredients → Virtual currency
  - **Barter**: Items / Tags / Ingredients → Items
  - **Mixed**: Any combination of currency and items on both sides
- **Rich Rules & Shared Offer Groups**
  - Per-offer or shared **Offer Group** quotas (`player` / `team` / `global`), rolling or fixed reset windows (`interval`, `daily`, `weekly`, `monthly`, `mc_day`, `never`), cooldowns, dynamic price scaling (`linear` / `multiplicative`), account restrictions, advancement / dimension / permission / FTB Quest / unlock-key requirements.
  - Grouped offers automatically stay adjacent, share a unified hover glow in both List and Card views, and display a dark reset countdown overlay when on cooldown or awaiting quota reset.
- **Modern LDLib 1 Shop UI**
  - Translucent dark glass theme, searchable offer list, List / Card view modes, Smart / Name sorting with favorites, deferred hover re-sorting to prevent spam-click mispurchases, and persistent client preferences (`config/nekoshop-client.toml`).
  - Draggable **Balance Manager** floating panel for switching accounts, withdrawing coins (single / bulk / smart change), depositing all coins, and transferring between Personal and Team accounts.
  - Access via the **NekoShop Terminal** item (custom 3D handheld model & pose) or the **FTB Library** sidebar button.
- **Data-Driven & KubeJS 6 Native Support**
  - Define everything via Datapacks (`data/<namespace>/nekoshop/...`) or KubeJS 6 scripts (`StartupEvents.registry('item', ...)` & `NekoShopEvents.register(...)`), with `/reload` and `/kubejs reload server_scripts` hot-reload support.

---

## Dependencies

| Dependency | Type | Notes |
| :--- | :--- | :--- |
| **Minecraft Forge 1.20.1** (`47.4+`) | Required | Built & tested on `47.4.29` |
| **LDLib 1** (`1.0.52+`) | Required | Powers the shop UI and client-server synchronization |
| **FTB Library** | Optional | Adds a quick-access NekoShop button to the inventory sidebar |
| **FTB Teams** | Optional | Enables shared Team Accounts, team quotas, and team settings |
| **FTB Quests** | Optional | Adds **Unlock Shop Offer** (`nekoshop:unlock_offer`) and **Virtual Currency** (`nekoshop:currency`) rewards |
| **KubeJS 6** (`2001.6+`) & **Rhino** | Optional | Enables custom `'nekoshop:coin'` item builder and `NekoShopEvents.register` scripting |
| **JEI** (`15.2+`) | Optional | Look up shop Buy / Sell / Barter / Mixed offers via `R` & `U`, with live reload sync |

---

## Quick Start

### 1. Add an Offer with a Datapack
Create `data/mypack/nekoshop/offers/buy_diamond.json`:

```json
{
  "category": "mypack:materials",
  "name": "Diamond",
  "description": "Purchase a diamond with virtual currency.",
  "inputs": {
    "currency": 50
  },
  "outputs": {
    "items": [
      { "item": "minecraft:diamond", "count": 1 }
    ]
  },
  "rules": {
    "max_uses": 5,
    "limit_scope": "player",
    "reset_policy": "daily"
  }
}
```

Run `/reload` in-game — changes sync to all online players immediately. See [docs/datapack.md](docs/datapack.md) for the full schema.

### 2. Add Coins & Offers with KubeJS 6
`kubejs/startup_scripts/nekoshop_coins.js`:
```js
StartupEvents.registry('item', event => {
    event.create('diamond_coin', 'nekoshop:coin')
        .value(10000)
        .displayName('Diamond Coin')
        .texture('nekoshop:item/silver_coin')
        .color(0, '#55EEFF')
        .glow(true)
})
```

`kubejs/server_scripts/nekoshop.js`:
```js
NekoShopEvents.register(event => {
    const supplies = event.addCategory('supplies')
        .name('Supplies')
        .icon('minecraft:chest')

    event.buy('starter_iron', 15, '4x minecraft:iron_ingot')
        .category(supplies)

    event.sell('sell_logs', '16x #minecraft:logs', 25)
        .category(supplies)
})
```

Run `/kubejs reload server_scripts` to hot-reload shop entries in-game. See [docs/kubejs.md](docs/kubejs.md) for the full API reference.
