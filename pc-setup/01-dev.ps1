# Installe Python 3.15.3 (tous les comptes, PATH) et Java : Microsoft OpenJDK 21 + 25 (25 = « java » et JAVA_HOME).
# Installeurs officiels, empreintes SHA-256 vérifiées (mêmes fichiers que le kit Win10 Lite). Journal : C:\ProgramData\PCPilotTmp\dev.log
$ErrorActionPreference = 'Continue'
$T = 'C:\ProgramData\PCPilotTmp'; New-Item -ItemType Directory $T -Force | Out-Null
Start-Transcript -Path "$T\dev.log" -Force | Out-Null
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$ProgressPreference = 'SilentlyContinue'

function Get-Verified($url, $sha, $name) {
    $f = Join-Path $T $name
    if (-not (Test-Path $f) -or (Get-FileHash $f -Algorithm SHA256).Hash -ne $sha) {
        Write-Output "Téléchargement $name..."
        Invoke-WebRequest -Uri $url -OutFile $f -UseBasicParsing
    }
    $h = (Get-FileHash $f -Algorithm SHA256).Hash
    if ($h -ne $sha) { Write-Output "ERREUR empreinte $name ($h)"; Remove-Item $f -Force; return $null }
    return $f
}
function Run($exe, $args_) {
    $p = Start-Process -FilePath $exe -ArgumentList $args_ -PassThru -Wait
    Write-Output "  -> code $($p.ExitCode)"
}

# --- Python ---
if (-not (Test-Path "$env:ProgramFiles\Python315\python.exe")) {
    $py = Get-Verified 'https://www.python.org/ftp/python/3.15.3/python-3.15.3-amd64.exe' `
        'FE13FF24929B14629D05DF373260205465162C847E940ECD00AFE7A30B182403' 'python-3.15.3-amd64.exe'
    if ($py) { Write-Output 'Installation de Python...'; Run $py '/quiet InstallAllUsers=1 PrependPath=1 Include_test=0 Include_launcher=1 InstallLauncherAllUsers=1' }
}

# --- Java ---
$msi = "$env:SystemRoot\System32\msiexec.exe"
if (-not (Get-ChildItem "$env:ProgramFiles\Microsoft" -Directory -Filter 'jdk-21.*' -ErrorAction SilentlyContinue)) {
    $j21 = Get-Verified 'https://download.visualstudio.microsoft.com/download/pr/8655481c-e073-4a0f-9299-24a100f77097/f6509de51f1ebd0d848f22434c6078af/microsoft-jdk-21.0.13.1-windows-x64.msi' `
        '31AC22AC46B5F64266A5E09903D678093DB3A2942D057413CE18CBDAC46AAFDC' 'jdk21.msi'
    if ($j21) { Write-Output 'Installation du JDK 21...'; Run $msi "/i `"$j21`" ADDLOCAL=FeatureMain /quiet /norestart" }
}
if (-not (Get-ChildItem "$env:ProgramFiles\Microsoft" -Directory -Filter 'jdk-25.*' -ErrorAction SilentlyContinue)) {
    $j25 = Get-Verified 'https://download.visualstudio.microsoft.com/download/pr/b06e42d9-c16f-439b-b399-bd37144ef051/08e588201623f5ba203c39e13fe5413c/microsoft-jdk-25.0.5.1-windows-x64.msi' `
        'D6930AF2043602701CEE23552D805A8AFA55DEA15E8D0FD7ED82B5A81C568913' 'jdk25.msi'
    if ($j25) { Write-Output 'Installation du JDK 25...'; Run $msi "/i `"$j25`" ADDLOCAL=FeatureMain,FeatureEnvironment,FeatureJarFileRunWith,FeatureJavaHome /quiet /norestart" }
}

# --- Vérification ---
$env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')
Write-Output ('Python : ' + (cmd.exe /c 'python --version 2>&1'))
Write-Output ('Java   : ' + ((cmd.exe /c 'java -version 2>&1') | Select-Object -First 1))
Write-Output ('JAVA_HOME : ' + [Environment]::GetEnvironmentVariable('JAVA_HOME', 'Machine'))
Get-ChildItem "$env:ProgramFiles\Microsoft" -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue | ForEach-Object { Write-Output "JDK : $($_.FullName)" }
Write-Output 'FIN dev'
Stop-Transcript | Out-Null
