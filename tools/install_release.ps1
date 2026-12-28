[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^[a-fA-F0-9]{64}$')][string]$TestedHash
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$settings = Get-Content -Raw -LiteralPath (Join-Path $repo 'gradle.properties') | ConvertFrom-StringData
$installer = Join-Path $PSScriptRoot 'install_test_instance.ps1'
$instances = Join-Path $env:USERPROFILE 'curseforge\minecraft\Instances'
$logs = New-Item -ItemType Directory -Force -Path (Join-Path $repo 'run')
$errors = @()
foreach ($name in 'Rackworks Tester', 'Luminancy') {
    try {
        $instance = Join-Path $instances $name
        $pattern = [regex]::Escape($instance) + '(?=["\\]|$|\s+--)'
        $running = Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" |
            Where-Object { $_.CommandLine -and $_.CommandLine.Replace('/', '\') -match $pattern }
        if (!$running) {
            & $installer -InstanceDirectory $instance -TestedHash $TestedHash
            continue
        }

        # Each waiting worker owns its snapshot and logs, even if a later release is built.
        $prefix = Join-Path $logs.FullName "install-$($settings.mod_version)-$($name.Replace(' ', '-'))-$(Get-Date -Format yyyyMMdd-HHmmssfff)"
        $worker = Start-Process -FilePath (Get-Process -Id $PID).Path -WindowStyle Hidden -PassThru `
            -ArgumentList @('-NoProfile', '-File', "`"$installer`"", '-InstanceDirectory', "`"$instance`"", '-TestedHash', $TestedHash) `
            -RedirectStandardOutput "$prefix.log" -RedirectStandardError "$prefix.err"
        $deadline = (Get-Date).AddSeconds(30)
        do {
            Start-Sleep -Milliseconds 300
            $result = Get-Content -LiteralPath "$prefix.log" -Raw
            if ($result -match "SHA-256: $TestedHash") { break }
            if ($worker.HasExited -or (Get-Date) -gt $deadline) {
                throw "Install unconfirmed. Check $prefix.log and $prefix.err"
            }
        } while ($true)
        Write-Output "$result Log: $prefix.log"
    } catch {
        $errors += "${name}: $($_.Exception.Message)"
    }
}
if ($errors.Count) { throw ($errors -join [Environment]::NewLine) }
