# Baut SkyNet ohne Gradle.
# Basis: SkyNet-5.0.44.jar (liefert die Klassen, die nur in src/decompiled-5.0.44 als Lesecode liegen, und die gebündelten JARs).
# Aufruf: .\build.ps1 -BaseJar <Pfad zu SkyNet-5.0.44.jar> -Version 5.0.90
param(
   [Parameter(Mandatory = $true)][string]$BaseJar,
   [string]$Version = "5.0.90",
   [string]$Meta = "$env:APPDATA\ModrinthApp\meta",
   [string]$Mods = "$env:APPDATA\ModrinthApp\profiles\Skynet\mods"
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$b = "$root\build"
if (Test-Path $b) { Remove-Item -Recurse -Force $b }
New-Item -ItemType Directory "$b\base", "$b\classes", "$b\stage" | Out-Null

# 1) Basis-JAR entpacken (alte Klassen + META-INF/jars)
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::ExtractToDirectory($BaseJar, "$b\base")

# 2) Classpath: Minecraft 26.2 + Libraries + andere Mods + gebündelte JARs + Basis-Klassen
$cp = @("$b\base", "$Meta\versions\26.2-0.20.1\26.2-0.20.1.jar")
$cp += Get-ChildItem "$Meta\libraries" -Recurse -Filter *.jar | ? { $_.Name -notmatch 'natives' } | % FullName
$cp += Get-ChildItem $Mods -Filter *.jar | ? { $_.Name -notmatch '^SkyNet' } | % FullName
$cp += Get-ChildItem "$b\base\META-INF\jars" -Filter *.jar | % FullName
# Fabric API & Co. stecken als JARs in JARs: verschachtelte Module auspacken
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

# 3) Kompilieren (Java 25)
$files = Get-ChildItem "$root\src\main\java" -Recurse -Filter *.java | % FullName
$ErrorActionPreference = 'Continue'
& javac "@$b\cp.txt" -proc:none -nowarn -encoding UTF-8 --release 25 -d "$b\classes" $files 2>&1 | % { "$_" }
$ErrorActionPreference = 'Stop'
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

# 4) Zusammensetzen: Basis -> neue Klassen -> Ressourcen, Version setzen, JAR packen
Copy-Item "$b\base\*" "$b\stage\" -Recurse -Force
Copy-Item "$b\classes\*" "$b\stage\" -Recurse -Force
Copy-Item "$root\src\main\resources\*" "$b\stage\" -Recurse -Force
$fm = "$b\stage\fabric.mod.json"
$j = [regex]::Replace([IO.File]::ReadAllText($fm), '"version"\s*:\s*"[^"]+"', "`"version`": `"$Version`"")
[IO.File]::WriteAllText($fm, $j, (New-Object Text.UTF8Encoding $false))
& jar --create --file "$b\SkyNet-$Version.jar" --manifest "$b\stage\META-INF\MANIFEST.MF" -C "$b\stage" .
"fertig: $b\SkyNet-$Version.jar"
