# Test VM uniquement (clé USB virtuelle TESTKIT). Phase 1 : après FirstLogon ; phase 2 : après redémarrage.
param([int]$Phase = 1)
$ErrorActionPreference = 'Continue'
$work = 'C:\W10LTest'
New-Item -ItemType Directory -Path $work -Force | Out-Null
function Com($s) { try { $p = New-Object System.IO.Ports.SerialPort 'COM1', 115200; $p.Encoding = [Text.Encoding]::UTF8; $p.Open(); $p.WriteLine("W10L| $s"); $p.Close() } catch {} }
Start-Transcript -Path "$work\phase$Phase.log" -Append | Out-Null
Com "PHASE$Phase debut $(Get-Date -Format s)"
$disk = Get-Partition -DriveLetter C -ea 0 | Get-Disk -ea 0
Com ("Amorcage : micrologiciel={0} disque={1} partitions={2}" -f $env:firmware_type, $disk.PartitionStyle,
    ((Get-Partition -DiskNumber $disk.Number -ea 0 | ForEach-Object { '{0}:{1}Mo{2}{3}' -f $_.PartitionNumber, [int]($_.Size/1MB), $(if ($_.IsActive) {'*actif'}), $(if ($_.DriveLetter) {'(' + $_.DriveLetter + ':)'}) }) -join ' '))

if ($Phase -eq 1) {
    Copy-Item -Path "$PSScriptRoot\*" -Destination $work -Recurse -Force
    # Attendre que StartShellTools ait lancé l'interface (VM lente : jusqu'à 25 min)
    $deadline = (Get-Date).AddMinutes(25)
    while ((Get-Date) -lt $deadline -and -not ((Get-Process TaskbarX -ea 0) -and (Get-Process LiteStart -ea 0) -and (Get-Process windhawk -ea 0))) { Start-Sleep 15 }
    Com ("Processus : TaskbarX={0} LiteStart={1} windhawk={2}" -f [bool](Get-Process TaskbarX -ea 0), [bool](Get-Process LiteStart -ea 0), [bool](Get-Process windhawk -ea 0))
    # Installer le mod-témoin comme le fait Windhawk (DLL compilée + clé de registre)
    $ini = "$env:ProgramFiles\Windhawk\windhawk.ini"
    if (Test-Path $ini) { Com ("windhawk.ini : " + ((Get-Content $ini) -join ' ; ')) }
    $regRoot = 'HKLM:\SOFTWARE\Windhawk'
    $appData = "$env:ProgramData\Windhawk"
    $modDir = "$appData\Engine\Mods\64"
    New-Item -ItemType Directory -Path $modDir -Force | Out-Null
    $dll = Get-ChildItem $work -Filter 'w10lite-selftest_*.dll' | Select-Object -First 1
    Copy-Item $dll.FullName $modDir -Force
    $k = "$regRoot\Engine\Mods\local@w10lite-selftest"
    New-Item -Path $k -Force | Out-Null
    New-ItemProperty -Path $k -Name LibraryFileName -Value $dll.Name -PropertyType String -Force | Out-Null
    New-ItemProperty -Path $k -Name Disabled -Value 0 -PropertyType DWord -Force | Out-Null
    New-ItemProperty -Path $k -Name LoggingEnabled -Value 1 -PropertyType DWord -Force | Out-Null
    New-ItemProperty -Path $k -Name Include -Value 'explorer.exe' -PropertyType String -Force | Out-Null
    New-ItemProperty -Path $k -Name Architecture -Value 'x86-64' -PropertyType String -Force | Out-Null
    New-ItemProperty -Path $k -Name Version -Value '1.0' -PropertyType String -Force | Out-Null
    New-ItemProperty -Path $k -Name SettingsChangeTime -Value ([int][double]::Parse((Get-Date -UFormat %s))) -PropertyType DWord -Force | Out-Null
    Com ("Cles Windhawk : " + ((Get-ChildItem $regRoot -Recurse -ea 0 | Select-Object -Expand Name) -join ' | '))
    & "$env:ProgramFiles\Windhawk\windhawk.exe" -restart -tray-only
    Start-Sleep 120
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File C:\Windows\Setup\Scripts\SelfTest.ps1 -Tag phase1 -Serial
    # Phase 2 à la prochaine ouverture de session, avec droits administrateur (tâche planifiée)
    $act = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument "-NoProfile -ExecutionPolicy Bypass -File $work\TestPhase.ps1 -Phase 2"
    $prn = New-ScheduledTaskPrincipal -UserId $env:USERNAME -LogonType Interactive -RunLevel Highest
    Register-ScheduledTask -TaskName 'W10LTest2' -Action $act -Principal $prn -Trigger (New-ScheduledTaskTrigger -AtLogOn -User $env:USERNAME) -Force | Out-Null
    Com 'PHASE1 fin -> redemarrage'
    Stop-Transcript | Out-Null
    shutdown.exe /r /t 20 /c "Win10 Lite test phase 2"
} else {
    Start-Sleep 300   # laisser démarrer TaskbarX / LiteStart / Windhawk sur VM lente
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File C:\Windows\Setup\Scripts\SelfTest.ps1 -Tag phase2 -Serial -ExpectTestMod
    Unregister-ScheduledTask -TaskName 'W10LTest2' -Confirm:$false
    Com 'ALLDONE'
    Stop-Transcript | Out-Null
}
