# SkyNet Discord bot: content and spec

The bot posts to the Discord server. Webhooks are no longer used (scripts and workflow removed).
This folder only holds content and the contract; the bot code lives elsewhere.

## Files
- `channels.json`: channel key -> channel id.
- `posts.json`: info posts. Per key: `channel` (key in channels.json), `ping`, `embeds` (ready Discord embed objects).

## Info posts (welcome, rules, download, installation, faq, announcements)
1. Send `embeds` as one message to the channel (`allowed_mentions: {parse: []}`).
2. Then send `ping` as a second message with `allowed_mentions: {parse: ["everyone"]}` (embeds cannot ping; every important post ends with @everyone).
3. Store the message id per key. On later runs edit that message in place (no ping). A `repost` option posts anew with ping.
4. Old messages were written by webhooks, so the bot cannot edit them. Post new ones and delete the old ones.
5. Embeds with a `timestamp` field: set it to "now" when posting.

## Changelog (#changelog, id in channels.json)
Trigger: a GitHub release `v<version>` is published (GitHub webhook `release` event on this repo, or polling `releases/latest`).
Embed:
- author: `SkyNet • Hypixel SkyBlock Mod`, icon + url = repo
- title `✦ SkyNet v<version> ✦`, url = release page, color `0xFFAA00`, thumbnail = icon
- description: release body, bullets `- x` / `* x` -> `▸ x`, `#` headings dropped, max 3900 chars (then `… *full notes on GitHub*`)
- fields: `📥 Download` = `[SkyNet <version>](<release url>)` (inline), `🎮 Needs` = `MC 26.2 or 26.3 (one jar each) • Fabric API` (inline)
- footer `SKYNET UPDATE` + icon, timestamp now
Then a second message: `**SkyNet v<version> is out!** ⚡ Grab it from the release above. @everyone` (allowed_mentions everyone).

## Assets
- Icon / bot avatar: `docs/skynet-avatar.png` (512 px), embed icon: `src/main/resources/assets/skynet/icon.png`.
- Banner: `docs/logo.webp`.

## Style
SkyBlock rarity colours: COMMON `0xFFFFFF`, UNCOMMON `0x55FF55`, RARE `0x5555FF`, EPIC `0xAA00AA`, LEGENDARY `0xFFAA00`, MYTHIC `0xFF55FF`, DIVINE `0x55FFFF`, SPECIAL `0xFF5555`.