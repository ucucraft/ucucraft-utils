# Testing and known bugs

This file feeds the repo's GitHub issues. Each `###` entry under **Known bugs** becomes a Bug issue, and each one under **To test** a Testing issue. After adding entries, run `python3 scripts/sync_issues.py <path to this checkout>` from [ucucraft/.github](https://github.com/ucucraft/.github). It opens the missing issues and writes their numbers after the headings. When an issue is closed, remove its entry.

## Known bugs

No known bugs.

## To test

### PvP whitelist and combat tagging · #5

**Kind:** Needs testing · **Environment:** scratch Paper 26.4 server, two real clients

- [ ] Hits between two players who added each other with `/utils pvp add` don't start combat tagging
- [ ] A one-sided entry still tags
- [ ] The combat tag countdown in the action bar; logging out while tagged is handled as configured
- [ ] `/utils combat <player> [seconds]` as admin

### Item limits and respawn protection · #6

**Kind:** Needs testing

- [ ] The totem limit applies, and `ucucraft.utils.totem-limit.bypass` lifts it (operators don't get it automatically)
- [ ] Respawn protection shows in the action bar and ends as configured

### Portable barrels

**Kind:** Needs testing · **Environment:** a real client

Checked on a scratch server with a server-side player: breaking, placing, explosions, clicks, hoppers and droppers.

- [ ] The tooltip of a full barrel lists its contents
- [ ] Barrels can't be put into a donkey's saddlebags, a chest boat or a Countries vault
- [ ] On claimed land nobody else can carry a barrel off

### Simple Voice Chat integration · #7

**Kind:** Needs testing · **Environment:** with Simple Voice Chat and two clients that have the mod

- [ ] The voice features from `config.yml` work, and the plugin starts cleanly without Simple Voice Chat
- [ ] A player without the mod gets the download message about 10 seconds after joining and the link opens; a player with the mod gets nothing

### Tab list with Countries on the live server · #8

**Kind:** Needs testing · **Environment:** live server with Countries, then a server without Countries

Checked locally with two clients: country tag, ☾ after a minute idle and gone after a chat line.

- [ ] The country changes colour when its rating crosses a tier, within a few seconds; names stay white
- [ ] Leaving or joining a country updates the tag
- [ ] Without Countries the entries are plain names with ping, and nothing is logged
- [ ] A tab-list plugin such as TAB, if one is ever installed, does not fight these names

### Faster roads

**Kind:** Needs testing · **Environment:** live or scratch server with a real client

Checked on a scratch server with a test bot (the modifier is read from the console): +12% for a player on a dirt path, +6% on gravel, none on stone; +35% on a horse on a path, +17.5% on a pig on gravel, none on stone; the rider carries none, and the animal loses it on dismount.

- [ ] Walking and sprinting along a path feel faster, and the speed drops right after stepping off
- [ ] Jumping along a road keeps the speed, and there is no stutter or rubber-banding
- [ ] A horse, camel and a pig with a carrot on a stick run faster on a road
- [ ] A Mobs steed runs faster on a road and keeps its own speed elsewhere
- [ ] The view (FOV) change when stepping on and off a road is not distracting
- [ ] Opening a Countries menu while seated does not leave the view widened or narrowed

### Choosing where to start

**Kind:** Needs testing · **Environment:** live or scratch server with a real client

- [ ] A brand new player sees the menu after the resource packs load, and it comes back when closed
- [ ] Each of the five places leads to dry ground with room to stand
- [ ] After a death without a bed the player comes back to their place; with a bed, to the bed
- [ ] `/utils spawn <player>` shows the menu again
