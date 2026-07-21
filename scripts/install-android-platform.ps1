$ErrorActionPreference = "Stop"
$sdkRoot = Join-Path $PSScriptRoot "..\.android-sdk"
$logPath = Join-Path $sdkRoot "platform-install.log"

$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = $sdkRoot
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$sdkManager = Join-Path $sdkRoot "cmdline-tools\latest\bin\sdkmanager.bat"

"$(Get-Date -Format o) Installing Android platform 36" | Tee-Object -FilePath $logPath -Append
& $sdkManager "--sdk_root=$sdkRoot" "platform-tools" "platforms;android-36" *>> $logPath
if ($LASTEXITCODE -ne 0) { throw "sdkmanager exited with code $LASTEXITCODE" }
"$(Get-Date -Format o) Android platform install completed" | Tee-Object -FilePath $logPath -Append
