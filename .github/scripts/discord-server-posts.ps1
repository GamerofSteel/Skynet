# Info posts of the SkyNet Discord (welcome, rules, download, installation, faq, announcements).
# First run posts them (+ an @everyone line), later runs edit the same messages in place (no ping).
# Webhook URLs: ~/.skynet/webhooks.json (never commit). Message ids: ~/.skynet/posts.json
param(
    [string[]]$Only,          # e.g. -Only rules,faq
    [switch]$Repost           # post new messages even if ids exist
)
$ErrorActionPreference = 'Stop'
$dir   = Join-Path $env:USERPROFILE '.skynet'
$hooks = Get-Content -Raw (Join-Path $dir 'webhooks.json') | ConvertFrom-Json
$postsFile = Join-Path $dir 'posts.json'
$posts = @{}
if (Test-Path $postsFile) { (Get-Content -Raw $postsFile | ConvertFrom-Json).psobject.Properties | % { $posts[$_.Name] = $_.Value } }

$repo = 'GamerofSteel/Skynet'
$icon = "https://raw.githubusercontent.com/$repo/main/src/main/resources/assets/skynet/icon.png"
$logo = "https://raw.githubusercontent.com/$repo/main/docs/logo.webp"
$latest = "https://github.com/$repo/releases/latest"

# channel mentions
$C = @{
    welcome='<#1580905830100770836>'; rules='<#1580905844588027904>'; announcements='<#1580905860396359730>'
    changelog='<#1580905900640837723>'; faq='<#1580905914783768667>'; download='<#1580905954088714321>'
    installation='<#1580905969561501706>'; general='<#1579614041909755957>'; skyblock='<#1580906554012471316>'
    drops='<#1580906569741373481>'; bot='<#1580906584735879219>'; support='<#1580906024125071391>'
    bugs='<#1580906069306114141>'; ideas='<#1580906089501954068>'; beta='<#1580906128370573404>'
}
# SkyBlock rarity colours
$R = @{ COMMON=0xFFFFFF; UNCOMMON=0x55FF55; RARE=0x5555FF; EPIC=0xAA00AA; LEGENDARY=0xFFAA00; MYTHIC=0xFF55FF; DIVINE=0x55FFFF; SPECIAL=0xFF5555 }
$line = '▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬'
function F($n, $v, $i = $false) { @{ name = $n; value = $v; inline = $i } }
function Foot($rarity) { @{ text = "$rarity  •  SkyNet • Hypixel SkyBlock Mod"; icon_url = $icon } }

$P = [ordered]@{}

# ───────────────────────── WELCOME ─────────────────────────
$P.welcome = @{
    ping = "> 👋 **Welcome to SkyNet!** Read $($C.rules), then grab the mod in $($C.download). @everyone"
    embeds = @(
        @{ color = $R.LEGENDARY; image = @{ url = $logo } }
        @{
            color = $R.LEGENDARY
            author = @{ name = 'SkyNet • Hypixel SkyBlock Mod'; icon_url = $icon }
            title = '✦ WELCOME TO SKYNET ✦'
            description = "**The all-in-one Fabric mod for Hypixel SkyBlock.**`nProfit tracking with live coins per hour, slayer RNG spins, 3D drop animations, dungeon & fishing tools, party sync and much more — all in **one jar**.`n$line"
            fields = @(
                F '⚔ Slayer'    "Boss HP bar, RNG spin, Sven & Voidgloom solvers, coins/h" $true
                F '☠ Dungeons'  "Solvers, map, score, loot gambling F1–M7" $true
                F '🎣 Fishing'  "60 sea creatures, **real 3D drop animations**, bestiary" $true
                F '⛏ Mining'    "Coins/h, powder/h, corpse loot table" $true
                F '🌾 Farming'  "Crops/h, pest beam & 24-plot pest map" $true
                F '⏣ Money'     "Your own money methods with live HUD" $true
                F '🧪 Experiments' "Superpairs stats & solvers" $true
                F '🌀 Diana'    "Burrow helper & mythological tracking" $true
                F '💎 Hollows'  "Crystal Hollows tools & loot" $true
            )
        }
        @{
            color = $R.EPIC
            title = '➜ GET STARTED'
            description = "**`1`** Read the rules ─ $($C.rules)`n**`2`** Download the latest version ─ $($C.download)`n**`3`** Follow the install guide ─ $($C.installation)`n**`4`** Stuck? ─ $($C.faq) or open a post in $($C.support)"
        }
        @{
            color = $R.DIVINE
            title = '✎ STAY IN THE LOOP'
            fields = @(
                F '📢 News'       "$($C.announcements)" $true
                F '📜 Changelog'  "$($C.changelog)`n-# auto-posted from GitHub" $true
                F '🧪 Beta'       "$($C.beta)" $true
                F '💬 Chat'       "$($C.general)" $true
                F '⚔ SkyBlock'    "$($C.skyblock)" $true
                F '🖼 Your drops' "$($C.drops)" $true
            )
            footer = Foot 'LEGENDARY'
        }
    )
}

# ───────────────────────── RULES ─────────────────────────
$P.rules = @{
    ping = "> 📜 **Rules updated.** By staying on this server you accept them. @everyone"
    embeds = @(
        @{
            color = $R.SPECIAL
            author = @{ name = 'SkyNet • Server Rules'; icon_url = $icon }
            title = '⚔ SERVER RULES ⚔'
            description = "By being on this server you agree to these rules and to Discord's [Terms of Service](https://discord.com/terms) & [Community Guidelines](https://discord.com/guidelines).`n$line"
            thumbnail = @{ url = $icon }
        }
        @{
            color = $R.SPECIAL
            fields = @(
                F '❤ 1 · Be respectful'       '> No harassment, hate speech, discrimination, threats or personal attacks.'
                F '🔇 2 · No spam'            '> No flooding, excessive caps, emoji spam or mass pings.'
                F '📣 3 · No advertising'     '> No self-promo, server invites or DM ads without staff permission.'
                F '🛡 4 · Keep it safe'        '> No NSFW, gore or illegal content. No scam links, IP grabbers or malware.'
                F '🚫 5 · No cheats'          '> SkyNet follows Hypixel''s rules. Don''t share or ask for macros, auto-farm scripts, dupes or other bannable mods.'
                F '💰 6 · No IRL trading'     '> No buying or selling coins, items or accounts for real money.'
                F '📌 7 · Right channel'      "> Help → $($C.support) · Bugs → $($C.bugs) · Ideas → $($C.ideas) · Bots → $($C.bot)"
                F '🌍 8 · English only'       '> So everyone, including staff, can understand you.'
                F '🎭 9 · No impersonation'   "> Don't pretend to be staff, developers or other members."
                F '⚖ 10 · Listen to staff'    '> Staff decisions are final. Disagree? Message a Moderator calmly.'
            )
        }
        @{
            color = $R.SPECIAL
            title = '☠ PENALTIES'
            description = "``⚠ Warning`` ➜ ``⏳ Timeout`` ➜ ``👢 Kick`` ➜ ``☠ Ban```n-# Depending on severity. Staff may skip steps for serious violations."
            footer = Foot 'VERY SPECIAL'
            timestamp = (Get-Date).ToUniversalTime().ToString('o')
        }
    )
}

# ───────────────────────── DOWNLOAD ─────────────────────────
$P.download = @{
    ping = "> 📥 **Download:** always the newest SkyNet → [GitHub Releases]($latest) @everyone"
    embeds = @(
        @{
            color = $R.LEGENDARY
            author = @{ name = 'SkyNet • Download'; icon_url = $icon }
            title = '⬇ DOWNLOAD SKYNET ⬇'
            url = $latest
            description = "## [» Get the latest version «]($latest)`nThe link always points to the **newest release**. Every update also lands in $($C.changelog).`n$line"
            thumbnail = @{ url = $icon }
            fields = @(
                F '🎮 Minecraft' '`26.2`' $true
                F '🧵 Loader'    'Fabric `≥ 0.19.5`' $true
                F '☕ Java'      '`25`' $true
                F '📦 Needs'     '[Fabric API](https://modrinth.com/mod/fabric-api)' $true
                F '📖 Install'   "$($C.installation)" $true
                F '🧪 Beta'      "$($C.beta)" $true
            )
        }
        @{
            color = $R.SPECIAL
            title = '⚠ STAY SAFE'
            description = "**Only download SkyNet from this channel or the official GitHub.**`nStaff will **never** DM you a download link. Anyone sending you 'SkyNet' files in DMs is a scammer ─ report them to a Moderator."
            footer = Foot 'LEGENDARY'
        }
    )
}

# ───────────────────────── INSTALLATION ─────────────────────────
$P.installation = @{
    ping = "> 📖 **New install guide** ─ set up SkyNet in under 2 minutes. @everyone"
    embeds = @(
        @{
            color = $R.RARE
            author = @{ name = 'SkyNet • Installation'; icon_url = $icon }
            title = '📖 INSTALLATION GUIDE'
            description = $line
            thumbnail = @{ url = $icon }
            fields = @(
                F '`1` Fabric Loader'   'Install [Fabric Loader](https://fabricmc.net/use/) for **Minecraft 26.2** ─ or use a launcher like Modrinth App / Prism Launcher.'
                F '`2` Fabric API'      'Download [Fabric API](https://modrinth.com/mod/fabric-api) for 26.2 and put it into your `mods` folder.'
                F '`3` SkyNet'          "Grab the latest ``SkyNet-x.x.x.jar`` from $($C.download)."
                F '`4` Mods folder'     'Drop the jar into `.minecraft/mods` (or your launcher profile''s mods folder).'
                F '`5` Only one SkyNet' '⚠ **Remove old SkyNet jars** ─ only one version may be in the folder.'
                F '`6` Play!'           'Start Minecraft with the Fabric profile, join Hypixel and press **`O`** for the main menu or **`Right Shift`** for settings. 🎉'
            )
        }
        @{
            color = $R.UNCOMMON
            title = '🔄 UPDATING'
            description = "Close the game ➜ delete the old SkyNet jar ➜ add the new one ➜ start the game."
        }
        @{
            color = $R.SPECIAL
            title = '❗ PROBLEMS?'
            description = "Check $($C.faq) first, then open a post in $($C.support) with your ``logs/latest.log``."
            footer = Foot 'RARE'
        }
    )
}

# ───────────────────────── FAQ ─────────────────────────
$P.faq = @{
    ping = "> ❓ **FAQ updated** ─ most questions are answered here. @everyone"
    embeds = @(
        @{
            color = $R.EPIC
            author = @{ name = 'SkyNet • FAQ'; icon_url = $icon }
            title = '❓ FREQUENTLY ASKED QUESTIONS'
            description = $line
            thumbnail = @{ url = $icon }
            fields = @(
                F '🛡 Is SkyNet allowed on Hypixel?'   'SkyNet only shows information and never plays for you ─ it sends no commands on its own. Like every client mod it is used at your own risk; Hypixel''s rules always apply.'
                F '🎮 Which Minecraft version?'        '**Minecraft 26.2** with **Fabric Loader** and **Fabric API**, Java 25.'
                F '📥 Where do I download it?'         "Only in $($C.download). Never from other sites or DMs ─ fakes can contain malware."
                F '💥 The mod doesn''t load / crashes' "▸ Fabric API installed?`n▸ Only **one** SkyNet jar in `mods`?`n▸ Right Minecraft version?`nStill broken? Post in $($C.bugs) with your ``logs/latest.log``."
                F '⌨ How do I open it?'                '**`O`** main menu · **`Right Shift`** / `/sns` settings · every key can be rebound.'
                F '🐛 How do I report a bug?'          "Post in $($C.bugs): SkyNet version, what you did, what happened, plus a screenshot or log."
                F '🧪 How do I become a Beta Tester?'  'Be active, report bugs with good details and help others ─ staff picks testers from the community.'
                F '💡 I have an idea!'                 "Awesome ─ post it in $($C.ideas)."
            )
            footer = Foot 'EPIC'
        }
    )
}

# ───────────────────────── ANNOUNCEMENT ─────────────────────────
$P.announcements = @{
    ping = "> 📢 **The SkyNet server got a full makeover!** Check it out. @everyone"
    embeds = @(
        @{
            color = $R.MYTHIC
            author = @{ name = 'SkyNet • Announcement'; icon_url = $icon }
            title = '✨ SERVER MAKEOVER ✨'
            description = "The SkyNet Discord got a fresh **Hypixel SkyBlock** look!`n$line"
            thumbnail = @{ url = $icon }
            fields = @(
                F '🎨 Rarity roles'     'Roles now use the SkyBlock rarity colours ─ from **UNCOMMON** to **SPECIAL**.'
                F '📜 Auto changelog'   "Every new release is posted to $($C.changelog) automatically, straight from GitHub."
                F '📖 New info pages'   "Fresh $($C.welcome), $($C.rules), $($C.download), $($C.installation) and $($C.faq)."
                F '⬇ Latest version'    "[Download SkyNet]($latest) ─ always the newest build."
            )
            footer = Foot 'MYTHIC'
            timestamp = (Get-Date).ToUniversalTime().ToString('o')
        }
    )
}

# ───────────────────────── SEND ─────────────────────────
function Invoke-Hook($method, $url, $payload) {
    $bytes = [Text.Encoding]::UTF8.GetBytes(($payload | ConvertTo-Json -Depth 10 -Compress))
    Invoke-RestMethod -Method $method -Uri $url -ContentType 'application/json; charset=utf-8' -Body $bytes
}
$who = @{ username = 'SkyNet'; avatar_url = $icon }
foreach ($k in $P.Keys) {
    if ($Only -and $k -notin $Only) { continue }
    $hook = $hooks.$k; if (-not $hook) { Write-Warning "no webhook for $k"; continue }
    $post = $P[$k]
    $body = @{ embeds = $post.embeds; allowed_mentions = @{ parse = @() } }
    if ($posts[$k] -and -not $Repost) {
        Invoke-Hook Patch "$hook/messages/$($posts[$k])" $body | Out-Null
        Write-Host "$k edited"
    } else {
        $m = Invoke-Hook Post "$hook`?wait=true" ($who + $body)
        $posts[$k] = $m.id
        $posts | ConvertTo-Json | Set-Content -Encoding ascii $postsFile
        Start-Sleep -Milliseconds 700
        Invoke-Hook Post $hook ($who + @{ content = $post.ping; allowed_mentions = @{ parse = @('everyone') } }) | Out-Null
        Write-Host "$k posted"
        Start-Sleep 1
    }
}
$posts | ConvertTo-Json | Set-Content -Encoding ascii $postsFile
