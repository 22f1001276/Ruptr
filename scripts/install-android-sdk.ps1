[CmdletBinding()]
param(
    [string]$SdkRoot = "C:\tmp\android-sdk",
    [string]$ToolsVersion = "14742923"
)

$ErrorActionPreference = "Stop"
$logPath = "C:\tmp\ruptr-android-sdk-install.log"
$toolsZip = "C:\tmp\commandlinetools-win-$ToolsVersion.zip"
$toolsUri = "https://dl.google.com/android/repository/commandlinetools-win-${ToolsVersion}_latest.zip"

function Write-InstallLog([string]$message) {
    "$(Get-Date -Format o)  $message" | Tee-Object -FilePath $logPath -Append
}

try {
    Write-InstallLog "Starting Android SDK setup in $SdkRoot"
    $sdkManager = Join-Path $SdkRoot "cmdline-tools\latest\bin\sdkmanager.bat"

    if (-not (Test-Path $sdkManager)) {
        Write-InstallLog "Downloading Android command-line tools"
        Invoke-WebRequest -Uri $toolsUri -OutFile $toolsZip
        New-Item -ItemType Directory -Force -Path (Join-Path $SdkRoot "cmdline-tools") | Out-Null
        Expand-Archive -LiteralPath $toolsZip -DestinationPath (Join-Path $SdkRoot "cmdline-tools") -Force
        Move-Item -LiteralPath (Join-Path $SdkRoot "cmdline-tools\cmdline-tools") -Destination (Join-Path $SdkRoot "cmdline-tools\latest") -Force
    }

    $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
    $env:ANDROID_HOME = $SdkRoot
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    $sdkManager = Join-Path $SdkRoot "cmdline-tools\latest\bin\sdkmanager.bat"

    Write-InstallLog "Accepting SDK licenses"
    (1..100 | ForEach-Object { "y" }) | & $sdkManager "--sdk_root=$SdkRoot" --licenses
    Write-InstallLog "Installing Android platform and build tools"
    & $sdkManager "--sdk_root=$SdkRoot" "platform-tools" "platforms;android-36" "build-tools;36.0.0"
    Write-InstallLog "Android SDK setup completed"
    New-Item -ItemType File -Force -Path "C:\tmp\ruptr-android-sdk-ready" | Out-Null
}
catch {
    Write-InstallLog "FAILED: $($_.Exception.Message)"
    exit 1
}
