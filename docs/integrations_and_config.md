[← Back to README](../README.md) · **English** | [简体中文](integrations_and_config_zh.md) · [Datapack Guide](datapack.md) · [KubeJS Guide](kubejs.md)

# Mod Integrations & Configuration

All mod integrations below are **optional soft dependencies**. NekoShop works standalone with only Forge 1.20.1 and LDLib 1.

---

## 1. FTB Library Integration

When **FTB Library** is installed:
- Adds a **NekoShop** quick-access button to the inventory sidebar (using the NekoShop Terminal icon).
- Controlled on the server via `shop.allowFtbSidebarOpen` (default `true`).

---

## 2. FTB Teams Integration

When **FTB Teams** is installed and `team.enableTeamAccount = true`:
- Players in a **Party Team** gain access to a shared **Team Account** alongside their Personal Account.
- Players can switch between Personal and Team accounts from the bottom-left icons in the shop or directly inside the draggable **Balance Manager** panel.
- **Right-click Coin Deposit**: Depositing physical coins via right-click (or Shift+Right-click) automatically credits whichever account (Personal or Team) is selected in the player's client preference (falling back to Personal if not in a team).
- **Per-Team Withdraw / Transfer Permission**:
  - Adds a native team property under **FTB Teams Settings → NekoShop → Allow Team Withdraw & Transfer** (`nekoshop:allow_member_withdraw`, default `true`).
  - When disabled, only the team **Owner** and **Officers** can withdraw physical coins from the team account or transfer team funds to a personal account; regular members can still trade with the team balance and deposit into it.
- **Team Disband Refund**:
  - When a party team is disbanded, any remaining team balance is automatically refunded to the team owner's personal account (queued safely if the owner is offline).

---

## 3. FTB Quests Integration

When **FTB Quests** is installed, NekoShop adds two custom reward types:

### A. Unlock Shop Offer (`nekoshop:unlock_offer`)
- Unlocks a specific offer ID (e.g. `kubejs:quest_elytra`) or a shared `unlock_key` (e.g. `mypack:tier_2`) for any offer configured with `require_unlock: true`.
- **Always auto-claimed immediately** on quest completion (`RewardAutoClaim.ENABLED`), so players never forget to click-claim an unlock.
- **Built-in Searchable Picker UI**: Clicking the target field in FTB Quests edit mode opens a searchable selector listing all registered offers and unlock keys (filterable by *All / Offers Only / Unlock Keys Only*, plus manual entry).
- Displays the unlocked item's icon with a small NekoShop Terminal badge at the bottom-right so players can clearly distinguish a shop unlock from a direct item reward.

### B. Virtual Currency (`nekoshop:currency`)
- Grants a configurable amount of virtual currency directly upon claim.
- Supports a `Deposit to Team Account` toggle (falls back to Personal Account if the player is not in a team).

### C. Direct Quest Prerequisite on Offers
- You can also gate any offer directly on a quest's hex ID using `rules.required_ftb_quest` (datapack) or `.requiredFtbQuest('HEX_ID')` (KubeJS) without adding a reward.

---

## 4. JEI Integration

When **JEI** (`15.2+`) is installed on the client:
- **Recipe Lookup (`R`)**: Press `R` on any item to see all NekoShop **Buy**, **Barter**, and **Mixed** offers that grant it.
- **Usage Lookup (`U`)**: Press `U` on any item (including items matching tag requirements like `#minecraft:logs`) to see all **Sell**, **Barter**, and **Mixed** offers that accept it.
- **Catalysts**: Pressing `U` on the **NekoShop Terminal** or any **Physical Coin** (built-in or KubeJS `'nekoshop:coin'`) opens the full NekoShop recipe category.
- **Live Hot-Reload Sync**: Running `/reload` or `/kubejs reload server_scripts` automatically refreshes JEI's NekoShop recipes via `ModIntegrations` without restarting the client.
- **Rich Rule Tooltips**: Displays trade type badges, currency cost/reward pills, shared offer group stripes, cooldowns, quotas, price scaling, and unlock hints on hover. Offers marked `hide_when_locked: true` are automatically omitted from JEI.

---

## 5. Configuration Reference

### Server Config (`<world>/serverconfig/nekoshop-server.toml`)

| Section & Key | Default | Description |
| :--- | :--- | :--- |
| `currency.symbol` | `"NC"` | Currency unit suffix displayed after amounts |
| `currency.initialBalance` | `0` | Starting balance granted once to new players |
| `currency.maxBalance` | `9223372036854775807` | Maximum balance cap per personal/team account |
| `currency.withdrawTaxRate` | `0.0` | Tax rate (`0.0`–`0.95`) applied when withdrawing virtual balance into physical coins |
| `currency.depositTaxRate` | `0.0` | Tax rate (`0.0`–`0.95`) deducted when depositing physical coins into virtual balance |
| `team.enableTeamAccount` | `true` | Enable/disable FTB Teams shared accounts server-wide |
| `shop.enableRightClickDeposit` | `true` | Allow right-clicking / Shift+right-clicking `PhysicalCoinItem` to deposit |
| `shop.allowFtbSidebarOpen` | `true` | Allow opening the shop via the FTB Library sidebar button |

### Client Config (`config/nekoshop-client.toml`)

Automatically saved whenever you change UI options in-game:

| Key | Values / Default | Description |
| :--- | :--- | :--- |
| `ui.displayMode` | `LIST` / `CARD` (`LIST`) | Remembered shop offer layout mode |
| `ui.sortMode` | `SMART` / `NAME` (`SMART`) | Remembered shop offer sort order |
| `ui.selectedCategory` | `""` | Last selected category ID (empty = All) |
| `ui.preferredAccount` | `PERSONAL` / `TEAM` (`PERSONAL`) | Preferred active account for trades and coin deposits |

---

## 6. Data Storage Architecture (On-Demand)

NekoShop avoids monolithic world-save bloat by storing data where it naturally belongs:
- **Personal balance, favorites, unlocks & player quotas**: Stored in each player's entity data via Forge Capability (`ForgeCaps → nekoshop:player_shop_data`), loaded on demand when the player joins and preserved across death/respawn.
- **Team balance & team quotas**: Stored inside the FTB Team's `extraData` (`nekoshop` compound tag).
- **Global quotas & offline pending refunds/unlocks**: Stored in lightweight `SavedData` (`data/nekoshop_global.dat`) and drained automatically when an offline player logs in.
