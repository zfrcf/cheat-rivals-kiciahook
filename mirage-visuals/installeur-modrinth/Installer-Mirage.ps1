# Installe Mirage Visuals dans l'instance Modrinth Fabric 1.21.11 (Windows).
param([string]$Racine, [switch]$SansPause)
$ErrorActionPreference = 'Stop'
$ici = Split-Path -Parent $MyInvocation.MyCommand.Path
$code = 1

function Lire-Instance($dossier) {
    # Le journal du dernier lancement indique la version du jeu et le chargeur.
    $version = ''; $fabric = $false
    $journal = Join-Path $dossier.FullName 'logs/latest.log'
    if (Test-Path -LiteralPath $journal) {
        $l = Get-Content -LiteralPath $journal -TotalCount 200 | Select-String -Pattern 'Loading Minecraft (\S+) with Fabric Loader' | Select-Object -First 1
        if ($l) { $version = $l.Matches[0].Groups[1].Value; $fabric = $true }
    }
    New-Object PSObject -Property @{ Nom = $dossier.Name; Chemin = $dossier.FullName; Version = $version; Fabric = $fabric }
}

try {
    Write-Host ''
    Write-Host '  MIRAGE VISUALS - installation dans Modrinth' -ForegroundColor Yellow
    Write-Host ''

    $mirage = Get-ChildItem -LiteralPath $ici -Filter 'mirage-visuals-*.jar' | Select-Object -First 1
    $api = Get-ChildItem -LiteralPath $ici -Filter 'fabric-api-*.jar' | Select-Object -First 1
    if (-not $mirage -or -not $api) { throw "Fichiers .jar introuvables. Extrais d'abord tout le zip dans un dossier, puis relance." }

    if ($Racine) { $racines = @($Racine) }
    else { $racines = @((Join-Path $env:APPDATA 'ModrinthApp/profiles'), (Join-Path $env:APPDATA 'com.modrinth.theseus/profiles')) }
    $toutes = @()
    foreach ($r in $racines) {
        if (Test-Path -LiteralPath $r) { foreach ($d in (Get-ChildItem -LiteralPath $r -Directory)) { $toutes += Lire-Instance $d } }
    }

    # Sûr : version lue dans le journal. Sinon, le nom de l'instance ne sert que d'indice.
    $sures = @($toutes | Where-Object { $_.Fabric -and $_.Version -eq '1.21.11' })
    $choix = $null
    if ($sures.Count -eq 1) { $choix = $sures[0] }
    else {
        if ($sures.Count -gt 1) { $liste = $sures } else { $liste = @($toutes | Where-Object { $_.Version -eq '' -or $_.Version -eq '1.21.11' }) }
        if ($liste.Count -gt 0) {
            Write-Host "  Choisis ton instance Fabric 1.21.11 :"
            for ($i = 0; $i -lt $liste.Count; $i++) {
                if ($liste[$i].Version) { $info = 'Fabric ' + $liste[$i].Version } else { $info = 'version inconnue, jamais lancée' }
                Write-Host ("   {0}. {1}  ({2})" -f ($i + 1), $liste[$i].Nom, $info)
            }
            $n = 0
            if (-not [int]::TryParse((Read-Host '  Numéro'), [ref]$n) -or $n -lt 1 -or $n -gt $liste.Count) { throw 'Numéro invalide, rien n''a été modifié.' }
            $choix = $liste[$n - 1]
        } else {
            Write-Host "  Aucune instance trouvée à l'emplacement habituel."
            Write-Host "  Dans Modrinth : clic droit sur l'instance > Ouvrir le dossier, puis copie son adresse ici."
            $p = (Read-Host '  Dossier de l''instance').Trim().Trim('"')
            if (-not $p -or -not (Test-Path -LiteralPath $p -PathType Container)) { throw 'Dossier introuvable, rien n''a été modifié.' }
            $choix = Lire-Instance (Get-Item -LiteralPath $p)
            if ($choix.Version -and $choix.Version -ne '1.21.11') { throw "Cette instance est en $($choix.Version), le mod demande 1.21.11." }
        }
    }

    $mods = Join-Path $choix.Chemin 'mods'
    if (-not (Test-Path -LiteralPath $mods)) { New-Item -ItemType Directory -Path $mods | Out-Null }

    # Même nom de fichier : remplacé. Ancienne version de Mirage : retirée après la copie.
    Copy-Item -LiteralPath $mirage.FullName -Destination $mods -Force
    Get-ChildItem -LiteralPath $mods -Filter 'mirage-visuals-*.jar' | Where-Object { $_.Name -ne $mirage.Name } | Remove-Item -Force

    $dejaApi = Get-ChildItem -LiteralPath $mods -Filter 'fabric-api-*.jar' | Select-Object -First 1
    if ($dejaApi) { Write-Host "  Fabric API déjà présent : $($dejaApi.Name)" }
    else { Copy-Item -LiteralPath $api.FullName -Destination $mods -Force; Write-Host '  Fabric API ajouté.' }

    $a = (Get-FileHash -LiteralPath $mirage.FullName).Hash
    $b = (Get-FileHash -LiteralPath (Join-Path $mods $mirage.Name)).Hash
    if ($a -ne $b) { throw 'La copie est incomplète, relance l''installation.' }

    Write-Host ''
    Write-Host "  Mirage est installé dans « $($choix.Nom) »." -ForegroundColor Green
    Write-Host "  $mods"
    Write-Host '  Lance l''instance, entre dans un monde, appuie sur MAJ DROITE.'
    $code = 0
} catch [System.IO.IOException] {
    Write-Host "  Fichier bloqué : ferme Minecraft puis relance. ($($_.Exception.Message))" -ForegroundColor Red
} catch {
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
}
Write-Host ''
if (-not $SansPause) { Read-Host '  Appuie sur Entrée pour fermer' | Out-Null }
exit $code
