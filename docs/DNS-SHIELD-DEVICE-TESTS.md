# DNS Shield device test matrix

This test validates Android's resolver path while RUPTR DNS Shield is enabled. It resolves one safe domain and one blocklisted domain through Android's normal DNS API. A passing run shows that the selected transport can forward a safe lookup and that Android reports the tested blocked lookup as unknown (the expected result of RUPTR's local `NXDOMAIN`). It does not prove protection against encrypted DNS, custom resolvers, direct-IP access, or every browser.

## Prepare a device

1. Connect one physical Android device with USB debugging enabled.
2. Build and install the debug and instrumentation APKs:

   ```powershell
   .\.android-sdk\platform-tools\adb.exe install -r .\app\build\outputs\apk\debug\app-debug.apk
   .\.android-sdk\platform-tools\adb.exe install -r .\app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
   ```

3. Open RUPTR, enable **DNS Shield**, and approve Android's VPN dialog. Keep the shield running for every case.

## Run the matrix

Run each command only after the named transport is connected and Android reports it as validated. In Settings, the `DNS NETWORK PATH` card should show `ACTIVE` and the same transport before you run the command.

```powershell
# Wi-Fi
.\.android-sdk\platform-tools\adb.exe shell am instrument -w -e class com.ruptr.app.services.DnsShieldDeviceTest -e network_case wifi com.ruptr.app.codextest/androidx.test.runner.AndroidJUnitRunner

# Turn Wi-Fi off, wait for mobile data to validate and for RUPTR to show MOBILE DATA / ACTIVE.
.\.android-sdk\platform-tools\adb.exe shell am instrument -w -e class com.ruptr.app.services.DnsShieldDeviceTest -e network_case mobile com.ruptr.app.codextest/androidx.test.runner.AndroidJUnitRunner

# Turn Wi-Fi back on and wait for RUPTR to return to WI-FI / ACTIVE.
.\.android-sdk\platform-tools\adb.exe shell am instrument -w -e class com.ruptr.app.services.DnsShieldDeviceTest -e network_case wifi com.ruptr.app.codextest/androidx.test.runner.AndroidJUnitRunner
```

Record the device model, Android version, carrier, Wi-Fi type, and outcome for all three runs. A run passes only when the safe lookup returns one or more addresses and the blocklisted lookup throws `UnknownHostException` (RUPTR's local `NXDOMAIN` result).

## Failure interpretation

- `WAITING` in RUPTR means Android has not supplied a validated non-VPN network with a DNS resolver. This is an honest paused state, not active filtering.
- A safe-query failure means forwarding failed on that network. Keep the result, collect `adb logcat`, and do not claim reliable hand-off support for that device/network pair.
- A blocklisted query that does not return `NXDOMAIN` is a regression in the local filtering path.

Do not run this matrix by browsing to a blocked site: the test uses Android DNS resolution rather than browser UI, so the pass criteria remain deterministic. Use a spare device or profile because installing instrumentation can alter app state and VPN consent.
