[CmdletBinding()]
param(
    [string]$OutputPath = ""
)

$ErrorActionPreference = "Stop"

# Keep the shipped baseline compact enough to load quickly on-device. The app's scheduled refresh
# adds the other adult-only community feeds after first run. Do not substitute generic ad/tracker
# lists here: a safety app must not degrade ordinary browsing to gain coverage.
$sourceUrls = @(
    "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/nsfw.txt",
    "https://raw.githubusercontent.com/StevenBlack/hosts/master/alternates/porn-only/hosts"
)
$temporaryFiles = [System.Collections.Generic.List[string]]::new()

if ([string]::IsNullOrWhiteSpace($OutputPath)) {
    $scriptDirectory = Split-Path -Parent $PSCommandPath
    $OutputPath = Join-Path $scriptDirectory "..\app\src\main\assets\blocklist.txt"
}

function Get-AdultDomain([string]$line) {
    $value = $line.Split('#', 2)[0].Trim().ToLowerInvariant()
    if ([string]::IsNullOrWhiteSpace($value)) { return $null }

    $candidate = $null
    if ($value -match "^(?:0\.0\.0\.0|127\.0\.0\.1)\s+(?<domain>[^\s#]+)") {
        $candidate = $matches.domain
    } elseif ($value -match "^\|\|(?<domain>[a-z0-9.-]+)\^$") {
        $candidate = $matches.domain
    } elseif ($value -match "^(?<domain>[a-z0-9.-]+)$") {
        $candidate = $matches.domain
    }
    if ($null -eq $candidate) { return $null }

    $candidate = $candidate.TrimEnd('.')
    if ($candidate.StartsWith("www.", [System.StringComparison]::OrdinalIgnoreCase)) {
        $candidate = $candidate.Substring(4)
    }
    if ($candidate.Length -lt 3 -or $candidate.Length -gt 253) { return $null }
    if ($candidate -notmatch "^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z0-9-]{2,63}$") { return $null }
    return $candidate
}

try {
    $domains = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::OrdinalIgnoreCase)
    foreach ($sourceUrl in $sourceUrls) {
        $temporaryFile = Join-Path $env:TEMP ("ruptr-adult-" + [guid]::NewGuid().ToString("N") + ".txt")
        $temporaryFiles.Add($temporaryFile)
        Invoke-WebRequest -Uri $sourceUrl -OutFile $temporaryFile

        Get-Content -LiteralPath $temporaryFile | ForEach-Object {
            $domain = Get-AdultDomain $_
            if ($domain) { [void]$domains.Add($domain) }
        }
    }

    if ($domains.Count -lt 50000) {
        throw "Parsed only $($domains.Count) adult domains; refusing to replace the existing asset."
    }

    $directory = Split-Path -Parent $OutputPath
    New-Item -ItemType Directory -Force -Path $directory | Out-Null
    [System.IO.File]::WriteAllLines(
        $OutputPath,
        [string[]]($domains | Sort-Object),
        [System.Text.UTF8Encoding]::new($false)
    )
    Write-Host "Wrote $($domains.Count) adult domains to $OutputPath"
}
finally {
    $temporaryFiles | ForEach-Object {
        Remove-Item -LiteralPath $_ -Force -ErrorAction SilentlyContinue
    }
}
