# UCUCraft Utils

Server rules for PvP, combat tagging, item limits, and optional Simple Voice Chat integration, plus the
tab list: TPS and your ping under it, and one entry per player (`tab-list` in `config.yml`).

## Voice chat hint

With the Simple Voice Chat plugin on the server, players who join without the mod get a chat message with a download link (`voice-hint` in `config.yml`, text in `lang/<locale>.yml`). Players with the mod never see it.

## Bell recipe

A stick on top, five gold ingots around and a gold nugget at the bottom make a bell (`bell-recipe`). Vanilla has none, and the Town Hall needs a bell.

## Portable barrels

A broken or blown-up barrel keeps its contents, like a shulker box, and placing it puts them back. In return barrels can't be put into chests or any other storage (`portable-barrels`; `block-empty: false` allows empty ones). Shulker boxes inside a barrel drop beside it. An existing `config.yml` needs the section copied in, or the module stays off.

## Chat channels

A chat line is heard within 100 blocks (`chat-channels.local-radius`). `!hello` goes to everybody, `/cc hello` to the citizens of your country. `/l` (or `/local`), `/g` (or `/global`) and `/cc` without text switch your channel until you leave. `/l` with text stays UcucraftAuth's login, so a password never lands in chat. Someone nobody hears is told so. The console sees every channel, Dynmap's web chat only the global one. The chat plugin (LPC) still formats the line. An existing `config.yml` needs the `chat-channels` section copied in, or the module stays off.

## Tab list

Each entry reads `Country Name ☾ 42 ms`. With [Countries](https://github.com/ucucraft/ucucraft-countries) installed, the tag is the player's country in the colour of the country's rating, the average of its citizens'; names stay white. Red is bad, yellow neutral and green good (`rating.tiers` in the Countries config), and ☾ marks a player Countries counts as away (`raid.afk.minutes` there, 5 by default; turning the view, chatting, commands and building reset it). Without Countries the entry is the plain name and ping. `countries: false` drops the Countries parts and `ping-in-names: false` the ping. The text is under `tab-list` in `lang/<locale>.yml`; servers updated from an older build keep their language file, so the new `player`, `country` and `afk` keys are added and the old `name` key is no longer used.

## Choosing where to start

New players choose a starting place in the lobby ([Auth](https://github.com/ucucraft/ucucraft-auth), `proxy.starts`), which names it to this server on the `ucucraft:start` channel; the ids must match. Without a choice from the lobby, a player gets the menu here on their first join (`spawn-choice` in `config.yml`) and stays put, unable to move or be hurt, until they pick one. It comes back if closed, and after a reconnect. Each place is only an `x` and `z`: the player arrives on dry ground within `scatter` blocks of it, or as far as `search-radius` if the point is built over. The choice is stored with the player's own data, so wiping the player folder for a new season asks everyone again, and people who already played are not asked here, though a first choice in the lobby still moves them once. With `respawn-there`, a death without a bed or anchor leads back to the spot they arrived at; Countries battles still use their own. Names and descriptions are in the language files under `spawn-choice.places.<id>`. `/utils spawn <player>` asks somebody again.

With Dynmap, the places are flags on the web map in a layer of their own (`on-dynmap`); clicking one shows its description and coordinates.

| Place | X | Z | Land |
|---|---|---|---|
| Heartland | 389 | -478 | meadow and plains by a river, centre |
| Snowpine | -922 | -2642 | snowy taiga by the frozen sea, north |
| Emberleaf | -3349 | 3254 | savanna and sparse jungle at a river mouth, south-west |
| Kharadun | 3920 | -827 | dappled forest under the mountains, east |
| Westwood | 6487 | -877 | birch and dappled forest on the coast, far east |

The section is not added to an existing `config.yml`: copy it from the bundled one, or the module stays off.

## No villagers

There are no villagers on the server (`no-villagers` in `config.yml`). They do not spawn by breeding, from spawn eggs, by command or with new villages. Zombie villagers stay but cannot be cured. Villagers already in the world are removed when their chunk loads, and the console logs how many were in loaded chunks at startup. Wandering traders and their llamas go too unless `wandering-traders: false`. Village buildings still generate, empty.

## Faster roads

Roads are faster (`road-speed` in `config.yml`). A player on a road walks 12% faster (`player`), and whatever a player rides and steers, whether a horse, donkey, mule, camel, llama, pig, strider or Mobs steed, runs 35% faster (`mount`). Roads are dirt paths and paved blocks (`roads`: bricks, tiles, polished stone, cobblestone and smooth stone with their slabs and stairs); gravel, packed mud and wooden planks, slabs and stairs are rough road (`rough`) and give half. Entries are block names with `*` as a wildcard, or `#tag` for a block tag. The block a little under the feet counts, so a carpet on a road still counts. The bonus is a transient movement-speed modifier (`ucucraftutils:road_speed`), never saved with the player or animal. It is kept while off the ground and removed on stepping off the road, dismounting, flying, gliding or swimming. A rider's own modifier is taken off, so their view doesn't widen. The section is not added to an existing `config.yml`: copy it from the bundled one, or the module stays off.

Targets Paper 26.4 and Java 25. Build from this checkout with `sh gradlew build`.

## Commands

| Command | Who | Effect |
|---|---|---|
| `/utils` or `/utils help` | everyone | List the commands you can use |
| `/local`, `/global` (`/g`), `/cc` `[message]` | everyone | Send a line to that channel, or switch to it |
| `/utils pvp <add\|remove\|list> [player]` | everyone | Your PvP whitelist. Hits between two players who added each other do not start combat tagging. Citizens of one country need no whitelist: their hits never do (`combat-logout.ignore-countrymen`) |
| `/utils combat <player> [seconds]` | admin | Combat-tag a player, for testing |
| `/utils spawn <player>` | admin | Let a player choose their starting place again |
| `/utils reload` | admin | Reload the configuration, modules and language |

## Permissions

| Permission | Default | Grants |
|---|---|---|
| `ucucraft.utils.use` | true | `/utils help`, `/utils pvp` |
| `ucucraft.utils.chat` | true | `/local`, `/global`, `/cc` |
| `ucucraft.utils.admin` | op | `/utils combat`, `/utils spawn`, `/utils reload` |
| `ucucraft.utils.totem-limit.bypass` | false | No totem limit. Not granted to operators |

## Messages

Chat messages use the `[Server]` prefix in white (`[Сервер]` in Ukrainian). The combat tag countdown and respawn protection show in the action bar and mark it for the [Weather season line](https://github.com/ucucraft/ucucraft-map/blob/main/CONVENTIONS.md#sharing-the-action-bar). Everything else follows the [plugin conventions](https://github.com/ucucraft/ucucraft-map/blob/main/CONVENTIONS.md). `lang/en.yml` and `lang/uk.yml` hold the text; pick one with `language` in `config.yml`. New keys are added to an existing file on startup and edited values are kept.

[Server modules](src/main/java/com/ucucraft/utils/modules)
