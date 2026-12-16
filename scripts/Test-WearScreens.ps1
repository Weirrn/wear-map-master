param(
    [string]$Serial = 'emulator-5554',
    [string]$Adb = 'D:/ProgramSoftWare/AndroidSDK/platform-tools/adb.exe',
    [string]$OutputDirectory = 'artifacts/refactor-validation/20261009/ui-fixtures',
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
if ($Serial -notmatch '^emulator-\d+$') { throw '独立 UI 测试仅允许在模拟器运行，避免操作真实手表数据' }
New-Item -ItemType Directory -Force $OutputDirectory | Out-Null
if (!$SkipBuild) {
    & .\gradlew.bat -PwearMapEmulatorUi=true assembleDebug assembleDebugAndroidTest
    if ($LASTEXITCODE -ne 0) { throw 'UI 测试 APK 构建失败' }
}
foreach ($apk in @('app/build/outputs/apk/debug/app-debug.apk', 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')) {
    & $Adb -s $Serial install -r $apk
    if ($LASTEXITCODE -ne 0) { throw "测试 APK 安装失败：$apk" }
}
# 直接运行测试 Runner，避免 Gradle 在测试结束后卸载 APK 并删除截图。
$result = & $Adb -s $Serial shell am instrument -w -e class com.stillecho.wearmap.ui.WearScreenRegressionTest com.stillecho.wearmap.test/androidx.test.runner.AndroidJUnitRunner 2>&1
$exitCode = $LASTEXITCODE
$result | Set-Content -Encoding utf8 (Join-Path $OutputDirectory 'instrumentation.txt')
Write-Output $result
if ($exitCode -ne 0 -or ($result -join "`n") -notmatch 'OK \(\d+ tests?\)') { throw '独立 UI 回归失败，请检查 instrumentation.txt' }
& $Adb -s $Serial pull /sdcard/Android/data/com.stillecho.wearmap/files/ui-regression/ $OutputDirectory
if ($LASTEXITCODE -ne 0) { throw 'UI 测试截图拉取失败' }
