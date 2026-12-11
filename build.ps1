# Builds SkyNet without Gradle.
# Base: SkyNet-5.0.44.jar (provides the classes that exist only as read-only code in src/decompiled-5.0.44, and the bundled jars).
# Usage: .\build.ps1 -BaseJar <path to SkyNet-5.0.44.jar> -Version 5.0.92
param(
   [Parameter(Mandatory = $true)][string]$BaseJar,
   [string]$Version = "5.0.92",
   [string]$Meta = "$env:APPDATA\ModrinthApp\meta",
   [string]$Mods = "$env:APPDATA\ModrinthApp\profiles\Skynet\mods"
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$b = "$root\build"
if (Test-Path $b) { Remove-Item -Recurse -Force $b }
New-Item -ItemType Directory "$b\base", "$b\classes", "$b\stage" | Out-Null

# 1) Extract the base jar (old classes + META-INF/jars)
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::ExtractToDirectory($BaseJar, "$b\base")

# 2) Classpath: Minecraft 26.2 + libraries + other mods + bundled jars + base classes
$cp = @("$b\base", "$Meta\versions\26.2-0.20.1\26.2-0.20.1.jar")
$cp += Get-ChildItem "$Meta\libraries" -Recurse -Filter *.jar | ? { $_.Name -notmatch 'natives' } | % FullName
$cp += Get-ChildItem $Mods -Filter *.jar | ? { $_.Name -notmatch '^SkyNet' } | % FullName
$cp += Get-ChildItem "$b\base\META-INF\jars" -Filter *.jar | % FullName
# Fabric API and others ship jars inside jars: extract the nested modules
New-Item -ItemType Directory "$b\nested" | Out-Null
foreach ($m in Get-ChildItem $Mods -Filter *.jar | ? { $_.Name -notmatch '^SkyNet' }) {
   $z = [IO.Compression.ZipFile]::OpenRead($m.FullName)
   foreach ($e in $z.Entries | ? { $_.FullName -like 'META-INF/jars/*.jar' }) {
      $t = "$b\nested\$($m.BaseName)-$($e.Name)"
      [IO.Compression.ZipFileExtensions]::ExtractToFile($e, $t, $true)
      $cp += $t
   }
   $z.Dispose()
}
('-cp "' + (($cp -join ';') -replace '\\', '/') + '"') | Set-Content -Encoding ascii "$b\cp.txt"

# 3) Compile (Java 25)
$files = Get-ChildItem "$root\src\main\java" -Recurse -Filter *.java | % FullName
$ErrorActionPreference = 'Continue'
& javac "@$b\cp.txt" -proc:none -nowarn -encoding UTF-8 --release 25 -d "$b\classes" $files 2>&1 | % { "$_" }
$ErrorActionPreference = 'Stop'
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

# 4) Assemble: base -> new classes -> resources, set version, pack the jar
Copy-Item "$b\base\*" "$b\stage\" -Recurse -Force
Copy-Item "$b\classes\*" "$b\stage\" -Recurse -Force
Copy-Item "$root\src\main\resources\*" "$b\stage\" -Recurse -Force
$fm = "$b\stage\fabric.mod.json"
$j = [regex]::Replace([IO.File]::ReadAllText($fm), '"version"\s*:\s*"[^"]+"', "`"version`": `"$Version`"")
[IO.File]::WriteAllText($fm, $j, (New-Object Text.UTF8Encoding $false))
& jar --create --file "$b\SkyNet-$Version.jar" --manifest "$b\stage\META-INF\MANIFEST.MF" -C "$b\stage" .
"done: $b\SkyNet-$Version.jar"
