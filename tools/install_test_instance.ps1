[CmdletBinding()]
param(
    [string]$InstanceDirectory = (Join-Path $env:USERPROFILE 'curseforge\minecraft\Instances\Rackworks Tester'),
    [ValidatePattern('^[a-fA-F0-9]{64}$')][string]$TestedHash
)

$ErrorActionPreference = 'Stop'
$instance = (Get-Item -LiteralPath $InstanceDirectory).FullName.TrimEnd('\')
$repo = Split-Path -Parent $PSScriptRoot
$settings = Get-Content -Raw -LiteralPath (Join-Path $repo 'gradle.properties') | ConvertFrom-StringData
$profile = Get-Content -Raw -LiteralPath (Join-Path $instance 'minecraftinstance.json') | ConvertFrom-Json
$loader = $profile.baseModLoader
if ($profile.gameVersion -ne $settings.minecraft_version -or
    $loader.minecraftVersion -ne $settings.minecraft_version -or
    $loader.name -ne "forge-$($settings.forge_version)" -or
    $loader.forgeVersion -ne $settings.forge_version) {
    throw "Expected a Minecraft $($settings.minecraft_version), Forge $($settings.forge_version) instance at $instance."
}

$artifact = Join-Path $repo "build\libs\$($settings.mod_id)-$($settings.mod_version).jar"
if (!(Test-Path -LiteralPath $artifact -PathType Leaf)) { throw "Build the production JAR first: $artifact" }
$buildHash = (Get-FileHash -LiteralPath $artifact -Algorithm SHA256).Hash
if ($TestedHash -and $TestedHash -ne $buildHash) { throw 'JAR differs from the tested build.' }
$python = Get-Command py.exe, python.exe -ErrorAction SilentlyContinue | Select-Object -First 1
if (!$python) { throw 'Install Python 3.11 or later to read Forge TOML metadata.' }
$pythonArgs = @()
if ($python.Name -eq 'py.exe') { $pythonArgs += '-3' }

# Serialize installers for this instance, including ones started from another checkout.
$sha = [Security.Cryptography.SHA256]::Create()
try {
    $key = [BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($instance.ToUpperInvariant())))
} finally { $sha.Dispose() }
$mutex = [Threading.Mutex]::new($false, "Local\LuminancyInstall-$key")
$locked = $false
$pending = $null
try {
    try { $locked = $mutex.WaitOne(0) }
    catch [Threading.AbandonedMutexException] { $locked = $true }
    if (!$locked) { throw "Another Luminancy installer is using $instance." }

    $instancePattern = [regex]::Escape($instance) + '(?=["\\]|$|\s+--)'
    while ($true) {
        $java = @(Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'")
        $running = $false
        foreach ($process in $java) {
            if (!$process.CommandLine) { throw "Cannot check Java process $($process.ProcessId). Retry when it exits." }
            if ($process.CommandLine.Replace('/', '\') -match $instancePattern) {
                $running = $true
            }
        }
        if (!$running) { break }
        if (!$pending) {
            # A clean build can replace build/libs while the player is still in the game.
            $pending = New-Item -ItemType Directory -Path (Join-Path $repo "run\pending-install-$([guid]::NewGuid().ToString('N'))")
            $snapshot = Join-Path $pending.FullName (Split-Path -Leaf $artifact)
            Copy-Item -LiteralPath $artifact -Destination $snapshot
            if ((Get-FileHash -LiteralPath $snapshot -Algorithm SHA256).Hash -ne $buildHash) {
                throw 'Queued JAR differs from the tested build.'
            }
            $artifact = $snapshot
            Write-Host "Waiting for Minecraft to exit $instance. Queued SHA-256: $buildHash"
        }
        Start-Sleep -Seconds 3
    }

    if ((Get-FileHash -LiteralPath $artifact -Algorithm SHA256).Hash -ne $buildHash) {
        throw 'JAR changed before installation.'
    }
    & $python.Source @pythonArgs (Join-Path $PSScriptRoot 'install_jar.py') $instance $artifact $settings.mod_id $settings.mod_version
    if ($LASTEXITCODE -ne 0) { throw 'Luminancy installation did not complete.' }
} finally {
    if ($locked) { $mutex.ReleaseMutex() }
    $mutex.Dispose()
    if ($pending) {
        if ($snapshot -and (Test-Path -LiteralPath $snapshot -PathType Leaf)) { Remove-Item -LiteralPath $snapshot }
        [System.IO.Directory]::Delete($pending.FullName, $false)
    }
}
