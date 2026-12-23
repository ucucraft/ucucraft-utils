# UCUCraft Utils

Server rules for PvP, combat tagging, item limits, and optional Simple Voice Chat integration, plus the
tab list: TPS and your ping under it, and one entry per player (`tab-list` in `config.yml`).

## Tab list

Each entry reads `[Country] Name ☾ 42 ms`. With [Countries](https://github.com/ucucraft/ucucraft-countries) installed, the tag is the player's country, the name takes the colour of their social rating tier (dark red for Hostile up to gold for Revered, set by `rating.tiers` in the Countries config), and ☾ marks a player Countries counts as away (`raid.afk.minutes` there, 5 by default; turning the view, chatting, commands and building reset it). Without Countries the entry is the plain name and ping. `countries: false` drops the Countries parts and `ping-in-names: false` the ping. The text is under `tab-list` in `lang/<locale>.yml`; servers updated from an older build keep their language file, so the new `player`, `country` and `afk` keys are added and the old `name` key is no longer used.

## No villagers

There are no villagers on the server (`no-villagers` in `config.yml`). They do not spawn by breeding, from spawn eggs, by command or with new villages. Zombie villagers stay but cannot be cured. Villagers already in the world are removed when their chunk loads, and the console logs how many were in loaded chunks at startup. Wandering traders and their llamas go too unless `wandering-traders: false`. Village buildings still generate, empty.

## Faster roads

Roads are faster (`road-speed` in `config.yml`). A player on a road walks 12% faster (`player`), and whatever a player rides and steers, whether a horse, donkey, mule, camel, llama, pig, strider or Mobs steed, runs 35% faster (`mount`). Roads are dirt paths and paved blocks (`roads`: bricks, tiles, polished stone, cobblestone and smooth stone with their slabs and stairs); gravel, packed mud and wooden planks, slabs and stairs are rough road (`rough`) and give half. Entries are block names with `*` as a wildcard, or `#tag` for a block tag. The block a little under the feet counts, so a carpet on a road still counts. The bonus is a transient movement-speed modifier (`ucucraftutils:road_speed`), never saved with the player or animal. It is kept while off the ground and removed on stepping off the road, dismounting, flying, gliding or swimming. A rider's own modifier is taken off, so their view doesn't widen. The section is not added to an existing `config.yml`: copy it from the bundled one, or the module stays off.

Targets Paper 26.4 and Java 25. Build from this checkout with `sh gradlew build`.

## Commands

| Command | Who | Effect |
|---|---|---|
| `/utils` or `/utils help` | everyone | List the commands you can use |
| `/utils pvp <add\|remove\|list> [player]` | everyone | Your PvP whitelist. Hits between two players who added each other do not start combat tagging |
| `/utils combat <player> [seconds]` | admin | Combat-tag a player, for testing |
| `/utils reload` | admin | Reload the configuration, modules and language |

## Permissions

| Permission | Default | Grants |
|---|---|---|
| `ucucraft.utils.use` | true | `/utils help`, `/utils pvp` |
| `ucucraft.utils.admin` | op | `/utils combat`, `/utils reload` |
| `ucucraft.utils.totem-limit.bypass` | false | No totem limit. Not granted to operators |

## Messages

Chat messages use the `[Server]` prefix in white (`[Сервер]` in Ukrainian). The combat tag countdown and respawn protection show in the action bar and mark it for the [Weather season line](https://github.com/ucucraft/ucucraft-map/blob/main/CONVENTIONS.md#sharing-the-action-bar). Everything else follows the [plugin conventions](https://github.com/ucucraft/ucucraft-map/blob/main/CONVENTIONS.md). `lang/en.yml` and `lang/uk.yml` hold the text; pick one with `language` in `config.yml`. New keys are added to an existing file on startup and edited values are kept.

[Server modules](src/main/java/com/ucucraft/utils/modules)
