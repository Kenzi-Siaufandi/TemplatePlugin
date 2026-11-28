# DESIGN.md

Single source of truth for the project's visual language, independent of game
mode. Every player-facing string lives in configuration and must follow this
system so messages stay consistent. Use the project's message configuration
and any feature-specific configuration for display values.

All formatting is MiniMessage. Placeholders are written as `<name>`.
`<brand>` represents the configured project or server display name; use the
same name consistently across all game modes. Examples use `<body>` to mark
where message content belongs, not as a literal MiniMessage formatting tag.

## Palette

| Token          | Value                           | Use                                               |
| -------------- | ------------------------------- | ------------------------------------------------- |
| Brand gradient | `#FFB800` → `#FF7A00`, bold outer | `<bold><gradient:...>...</gradient></bold>` headers, titles, major announcements |
| Accent gold    | `#FFC233`                       | Player names, values, highlights, GUI item names   |
| Muted gray     | `#8E9297`                       | Descriptions, lore, labels, secondary text         |
| Body gray      | `#E0E0E0`                       | Body copy inside chat lines                       |
| Success green  | `#48E588` / `#C8F5D8`            | `[✔]` mark / success body                          |
| Error red      | `#FF5C5C` / `#FFD0D0` / `#FFB3B3` | `[✖]` mark / plain error body / `Error:` label      |
| Info gold      | `#FFC233`                       | `Info:` prefix for neutral notices                |
| Info mark      | `#FFB800`                       | `[ℹ]` prefix for info notices, body stays body gray |
| Separator      | `dark_gray`                     | `»` after the header, summary rules                |
| Bronze         | `#CD7F32`                       | Third-place or bronze-tier highlights             |

Names like `gray`, `white`, `dark_gray` are MiniMessage named colors; hex
colors use `<#RRGGBB>`. Never use legacy `&` / `§` codes.

## Rarity scale

Common `<#B0B0B0>` → Rare `<#4FA3FF>` → Epic `<#B061FF>` →
Legendary `<#FFB020>` → Mythic `<#FF4D6D>`. Rarity labels are plain
(non-bold) colored words.

## Chat lines

Broadcast shape (join, leave, results, event notices):

```text
<bold><gradient:#FFB800:#FF7A00><brand></gradient></bold> <dark_gray>» <body>
```

- Bold wraps the gradient, never the reverse.
- Names/values inside `<body>` are accent gold (`<#FFC233><player>`),
  surrounding copy is body gray (`<#E0E0E0>`),
  e.g. `<#E0E0E0>Welcome back, <#FFC233><player><#E0E0E0>!`.
- Named activities or events are quoted: `'<#FFC233><event><#E0E0E0>'`.
- Status lines start with a mark + tinted body:
  success `[✔]` = `<#48E588>[✔] <#C8F5D8>Your transaction was completed!`,
  error plain `[✖]` = `<#FF5C5C>[✖] <#FFD0D0>You do not have enough funds.`,
  error labeled `[✖]` = `<#FF5C5C>[✖] <#FFB3B3>Error: <#E0E0E0>Target player is currently offline.`,
  info text = `<#FFC233>Info: <#E0E0E0>Server restarts in 5 minutes.`,
  info mark `[ℹ]` = `<#FFB800>[ℹ] <#E0E0E0>Teleporting to spawn in <#FFC233>3 seconds<#E0E0E0>...`.
- Plain neutral lines are muted gray with no header.
- Clickable extras are muted gray in parens: `<#8E9297>(Click to view details)`.
- Countdowns embed value + unit in gold and return to body gray:
  `<#FFC233>3 seconds<#E0E0E0>`, never a bare number.

## GUI conventions

- GUI titles: brand gradient + bold for primary menus
  (`Settings`, `Rewards — Page <page>/<pages>`),
  `<#FFB800><bold>...</bold>` for secondary utility menus.
- Item names: accent gold + muted suffix, e.g.
  `<#FFC233>Teleporter <#8E9297>(Right Click)`.
  Hotbar items that open on right-click always carry the `(Right Click)` suffix.
- Item lore: muted gray description lines, one idea per line.
- Picker rows: name (accent gold) → description (muted gray) →
  rarity or live preview → hint. Hints: `<#8E9297>Click to equip`,
  `<#48E588>Equipped`, `<#FF5C5C>Locked`.
  Use equivalent action wording for choices that are not equipped.
- Nav buttons: `<#FFC233>« Previous` / `Next »`, `<#8E9297>« Back`.
- Empty states: muted gray, e.g. `<#8E9297>No entries available`.

## Rules for new messages

1. Reuse the tokens above; do not invent new hex colors without updating this file.
2. Chat broadcasts use the `<brand> »` header; lore/labels never do.
3. Dynamic values are always wrapped in accent gold, never left uncolored.
4. Errors always use `[✖]`; plain `<#FFD0D0>` body for simple denials,
   `Error:` label for command/target failures. Successes always use `[✔]`;
   infos use either `Info:` or `[ℹ]`.
5. Keep configured message defaults and any corresponding code fallback defaults in sync.
6. Apply the same palette, header structure, status indicators, and layout rules
   across all game modes; only the content changes.
