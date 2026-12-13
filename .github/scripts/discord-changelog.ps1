# Posts one SkyNet release to the Discord #changelog channel in SkyBlock item style.
# Used by .github/workflows/discord-changelog.yml and for local backfills.
param(
    [Parameter(Mandatory)][string]$Version,   # e.g. 5.0.130 or v5.0.130
    [string]$Notes,                           # release text; empty = section from CHANGELOG.md
    [string]$Url,                             # release page; empty = built from repo + tag
    [string]$Webhook = $env:DISCORD_WEBHOOK,
    [string]$Repo = 'GamerofSteel/Skynet',
    [switch]$Ping                             # follow-up message ending with @everyone
)
$ErrorActionPreference = 'Stop'
if (-not $Webhook) { throw 'No webhook (param -Webhook or env DISCORD_WEBHOOK).' }
$v = $Version.TrimStart('v')
if (-not $Url) { $Url = "https://github.com/$Repo/releases/tag/v$v" }

if (-not $Notes) {
    $log = Get-Content -Raw -Encoding UTF8 (Join-Path $PSScriptRoot '..\..\CHANGELOG.md')
    $m = [regex]::Match($log, ('(?ms)^## ' + [regex]::Escape($v) + '[ \t]*\r?\n(.*?)(?=^## |\z)'))
    if (-not $m.Success) { throw "Version $v not in CHANGELOG.md" }
    $Notes = $m.Groups[1].Value
}

# Lore-style bullets; drop headings that repeat the version
$lines = foreach ($l in ($Notes -replace "`r", '') -split "`n") {
    $t = $l.TrimEnd()
    if ($t -match '^\s*#+\s') { continue }
    if ($t -match '^(\s*)[-*]\s+(.*)$') { "$($Matches[1])▸ $($Matches[2])" } else { $t }
}
$desc = (($lines -join "`n").Trim())
if (-not $desc) { $desc = 'Bug fixes and improvements.' }
if ($desc.Length -gt 3900) { $desc = $desc.Substring(0, 3900) + "`n… *full notes on GitHub*" }

$icon = "https://raw.githubusercontent.com/$Repo/main/src/main/resources/assets/skynet/icon.png"
$embed = [ordered]@{
    author      = @{ name = 'SkyNet • Hypixel SkyBlock Mod'; icon_url = $icon; url = "https://github.com/$Repo" }
    title       = "✦ SkyNet v$v ✦"
    url         = $Url
    color       = 0xFFAA00   # LEGENDARY gold
    thumbnail   = @{ url = $icon }
    description = $desc
    fields      = @(
        @{ name = '📥 Download'; value = "[SkyNet-$v.jar]($Url)"; inline = $true }
        @{ name = '🎮 Needs'; value = 'MC 26.2 • Fabric API'; inline = $true }
    )
    footer      = @{ text = 'LEGENDARY MOD UPDATE'; icon_url = $icon }
    timestamp   = (Get-Date).ToUniversalTime().ToString('o')
}

function Send($payload) {
    $json = $payload | ConvertTo-Json -Depth 8 -Compress
    $bytes = [Text.Encoding]::UTF8.GetBytes($json)
    Invoke-RestMethod -Method Post -Uri "$Webhook`?wait=true" -ContentType 'application/json; charset=utf-8' -Body $bytes | Out-Null
}

$who = @{ username = 'SkyNet Updates'; avatar_url = $icon }
Send ($who + @{ embeds = @($embed); allowed_mentions = @{ parse = @() } })
if ($Ping) {
    Start-Sleep -Milliseconds 800
    Send ($who + @{ content = "**SkyNet v$v is out!** ⚡ Grab it from the release above. @everyone"; allowed_mentions = @{ parse = @('everyone') } })
}
Write-Host "Posted v$v to Discord."
