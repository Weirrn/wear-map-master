param(
    [Parameter(Mandatory = $true)][string]$Serial,
    [string]$Adb = 'D:/ProgramSoftWare/AndroidSDK/platform-tools/adb.exe',
    [string]$OutputDirectory = '.artifacts/pixel-watch-validation/20261009',
    [string]$Name = 'menu-after',
    [int]$Cycles = 5
)
$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force $OutputDirectory | Out-Null
function Invoke-Adb([string[]]$Arguments) {
    $result = & $Adb -s $Serial @Arguments 2>&1
    if ($LASTEXITCODE -ne 0) { throw "ADB 操作失败：$result" }
    return ($result -join "`n")
}
# 运行前应停在地图主页；不清数据、不终止正在进行的导航或记录。
Invoke-Adb @('shell', 'input', 'keyevent', '224') | Out-Null
Invoke-Adb @('shell', 'am', 'start', '-n', 'com.stillecho.wearmap/.MainActivity') | Out-Null
Invoke-Adb @('shell', 'uiautomator', 'dump', '/sdcard/wearmap-menu.xml') | Out-Null
$xml = Invoke-Adb @('shell', 'cat', '/sdcard/wearmap-menu.xml')
if ($xml -notmatch 'text="更多"' -or $xml -notmatch 'content-desc="搜索目的地"') {
    throw '请先返回地图主页；避免在其他页面误触。'
}
Invoke-Adb @('shell', 'dumpsys', 'gfxinfo', 'com.stillecho.wearmap', 'reset') | Out-Null
$commands = [System.Collections.Generic.List[string]]::new()
for ($cycle = 0; $cycle -lt $Cycles; $cycle++) {
    $commands.Add('input tap 192 334; sleep 0.4; input keyevent 4; sleep 0.4')
}
Invoke-Adb @('shell', ($commands -join '; ')) | Out-Null
Invoke-Adb @('shell', 'dumpsys', 'gfxinfo', 'com.stillecho.wearmap') |
    Set-Content -Encoding utf8 (Join-Path $OutputDirectory "$Name-gfxinfo.txt")
Invoke-Adb @('shell', 'input', 'tap', '192', '334') | Out-Null
Invoke-Adb @('shell', 'uiautomator', 'dump', '/sdcard/wearmap-menu.xml') | Out-Null
Invoke-Adb @('pull', '/sdcard/wearmap-menu.xml', (Join-Path $OutputDirectory "$Name.xml")) | Out-Null
[xml]$menuTree = Get-Content (Join-Path $OutputDirectory "$Name.xml") -Raw
if (!($menuTree.SelectNodes('//node') | Where-Object { $_.text -eq '记录轨迹' })) {
    throw '未采集到更多菜单，不能将本次数据作为有效菜单回归。'
}
Invoke-Adb @('shell', 'screencap', '-p', '/sdcard/wearmap-menu.png') | Out-Null
Invoke-Adb @('pull', '/sdcard/wearmap-menu.png', (Join-Path $OutputDirectory "$Name.png")) | Out-Null
Invoke-Adb @('shell', 'input', 'keyevent', '4') | Out-Null
Get-Content (Join-Path $OutputDirectory "$Name-gfxinfo.txt") |
    Select-String 'Total frames|Janky frames:|percentile'
