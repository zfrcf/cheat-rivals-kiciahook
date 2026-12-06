# Attend que la barre des tâches existe puis lance TaskbarX, Open-Shell et Windhawk (icône de notification).
$deadline = (Get-Date).AddMinutes(30)
Add-Type -Namespace W10L -Name U -MemberDefinition '[DllImport("user32.dll")] public static extern System.IntPtr FindWindow(string c, string w);'
while ([W10L.U]::FindWindow('Shell_TrayWnd', $null) -eq [IntPtr]::Zero -and (Get-Date) -lt $deadline) { Start-Sleep -Seconds 5 }
Start-Sleep -Seconds 10
$tbx = "$env:ProgramFiles\TaskbarX"
if (-not (Get-Process TaskbarX -ErrorAction SilentlyContinue) -and (Test-Path "$tbx\TaskbarX.exe")) {
    $a = (Get-Content -LiteralPath 'C:\Windows\Setup\Scripts\taskbarx-args.txt' -Raw).Trim()
    Start-Process -FilePath "$tbx\TaskbarX.exe" -ArgumentList $a -WorkingDirectory $tbx
}
$os = "$env:ProgramFiles\Open-Shell\StartMenu.exe"
if (-not (Get-Process StartMenu -ErrorAction SilentlyContinue) -and (Test-Path $os)) { Start-Process $os -ArgumentList '-autorun' }
$wh = "$env:ProgramFiles\Windhawk\windhawk.exe"
if (-not (Get-Process windhawk -ErrorAction SilentlyContinue) -and (Test-Path $wh)) { Start-Process $wh -ArgumentList '-tray-only' }
