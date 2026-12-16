param(
    [string]$Serial = 'emulator-5554',
    [string]$Adb = 'D:/ProgramSoftWare/AndroidSDK/platform-tools/adb.exe',
    [string]$OutputDirectory = 'artifacts/refactor-validation/20261009',
    [string]$Package = 'com.stillecho.wearmap',
    [string]$Activity = '.MainActivity',
    [switch]$Regression
)
$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force $OutputDirectory | Out-Null
$events = [System.Collections.Generic.List[object]]::new()
function Invoke-Adb([string[]]$Arguments) {
    $result = & $Adb -s $Serial @Arguments 2>&1
    if ($LASTEXITCODE -ne 0) { throw "ADB 操作失败：$($Arguments[0]) $result" }
    return ($result -join "`n")
}
function Save-State([string]$Name) {
    $localXml = Join-Path $OutputDirectory "$Name.xml"
    $valid = $false
    for ($attempt = 0; $attempt -lt 6; $attempt++) {
        $dump = Invoke-Adb @('shell', 'uiautomator', 'dump', '/sdcard/wearmap-observation.xml')
        if ($dump -match 'dumped to:') {
            Invoke-Adb @('pull', '/sdcard/wearmap-observation.xml', $localXml) | Out-Null
            [xml]$tree = Get-Content -LiteralPath $localXml -Raw
            if ($tree.SelectNodes('//node') | Where-Object { $_.package -eq $Package }) { $valid = $true; break }
        }
        Start-Sleep -Milliseconds 500
    }
    if (!$valid) { throw "未取得目标应用有效界面：$Name；不使用旧 XML 作为证据" }
    Invoke-Adb @('shell', 'screencap', '-p', '/sdcard/wearmap-observation.png') | Out-Null
    Invoke-Adb @('pull', '/sdcard/wearmap-observation.png', (Join-Path $OutputDirectory "$Name.png")) | Out-Null
    $events.Add([pscustomobject]@{ time = [DateTimeOffset]::Now.ToString('o'); state = $Name; package = $Package; serial = $Serial })
    return $tree
}
function Tap-Label([xml]$Tree, [string]$Label) {
    $node = $Tree.SelectNodes('//node') | Where-Object { $_.text -eq $Label -or $_.'content-desc' -eq $Label } | Select-Object -First 1
    for ($scrollAttempt = 0; !$node -and $scrollAttempt -lt 4; $scrollAttempt++) {
        Invoke-Adb @('shell', 'input', 'swipe', '192', '300', '192', '130', '450') | Out-Null
        $Tree = Save-State "scroll-$Label-$scrollAttempt"
        $node = $Tree.SelectNodes('//node') | Where-Object { $_.text -eq $Label -or $_.'content-desc' -eq $Label } | Select-Object -First 1
    }
    if (!$node) { throw "界面未出现控件：$Label" }
    if ($node.bounds -notmatch '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') { throw "控件缺少有效边界：$Label" }
    $tapX = [int](([int]$Matches[1] + [int]$Matches[3]) / 2)
    $tapY = [int](([int]$Matches[2] + [int]$Matches[4]) / 2)
    Invoke-Adb @('shell', 'input', 'tap', "$tapX", "$tapY") | Out-Null
    $events.Add([pscustomobject]@{ action = '点击'; label = $Label; x = $tapX; y = $tapY })
}
try {
    if ($Regression -and $Package -eq 'com.stillecho.wearmap') {
        # 回归前授予测试模拟器权限，避免系统权限弹窗被误认为应用截图。
        Invoke-Adb @('shell', 'pm', 'grant', $Package, 'android.permission.ACCESS_FINE_LOCATION') | Out-Null
        Invoke-Adb @('shell', 'pm', 'grant', $Package, 'android.permission.ACCESS_COARSE_LOCATION') | Out-Null
    }
    Invoke-Adb @('shell', 'input', 'keyevent', '224') | Out-Null
    Invoke-Adb @('shell', 'am', 'force-stop', $Package) | Out-Null
    Invoke-Adb @('shell', 'am', 'start', '-n', "$Package/$Activity") | Out-Null
    $tree = Save-State '01-home'
    if ($Regression) {
        Tap-Label $tree '搜索目的地'
        $tree = Save-State '02-search'
        Tap-Label $tree '附近地点'
        $tree = Save-State '03-nearby'
        Invoke-Adb @('shell', 'input', 'keyevent', '4') | Out-Null
        $tree = Save-State '04-return-map'
        Tap-Label $tree '回到当前位置'
        $tree = Save-State '05-recenter'
        $sdk = Invoke-Adb @('shell', 'getprop', 'ro.build.version.sdk')
        if ([int]$sdk -ge 36) {
            Invoke-Adb @('shell', 'input', 'rotaryencoder', 'scroll', '--axis', 'SCROLL,2') | Out-Null
            $events.Add([pscustomobject]@{ action = '注入表冠事件'; source = 'rotaryencoder'; scroll = 2 })
            $tree = Save-State '05-rotary'
        }
        Tap-Label $tree '更多'
        $tree = Save-State '06-menu'
        Tap-Label $tree '设置'
        $tree = Save-State '07-settings'
        Invoke-Adb @('shell', 'input', 'keyevent', '4') | Out-Null
        $tree = Save-State '08-settings-back'
        if (!($tree.SelectNodes('//node') | Where-Object { $_.'content-desc' -eq '回到当前位置' })) {
            Invoke-Adb @('shell', 'input', 'keyevent', '4') | Out-Null
        }
        $tree = Save-State '09-final-map'
        Invoke-Adb @('shell', 'input', 'keyevent', '223') | Out-Null
        Start-Sleep -Milliseconds 500
        Invoke-Adb @('shell', 'input', 'keyevent', '224') | Out-Null
        $tree = Save-State '10-wake-map'
        if (!($tree.SelectNodes('//node') | Where-Object { $_.'content-desc' -eq '回到当前位置' })) {
            throw '唤醒后未恢复地图主页控件'
        }
    }
    Invoke-Adb @('shell', 'dumpsys', 'gfxinfo', $Package) | Set-Content -Encoding utf8 (Join-Path $OutputDirectory 'gfxinfo.txt')
    Invoke-Adb @('logcat', '-d', '-s', 'AndroidRuntime:E', 'WearMapRender:D') | Set-Content -Encoding utf8 (Join-Path $OutputDirectory 'runtime.log')
    Write-Output "采集完成：$OutputDirectory"
} finally {
    ConvertTo-Json -InputObject $events.ToArray() -Depth 5 | Set-Content -Encoding utf8 (Join-Path $OutputDirectory 'actions.json')
}
