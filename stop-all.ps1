# Arrete les services demarres par start-all.ps1.
$ProjectRoot = (Get-Location).Path
$PidFile = Join-Path $ProjectRoot "running-services.json"

if (-not (Test-Path $PidFile)) {
    Write-Host "Aucun fichier running-services.json trouve. Rien a arreter." -ForegroundColor Yellow
    exit
}

$items = Get-Content $PidFile -Raw | ConvertFrom-Json
foreach ($item in @($items)) {
    if ($item.PID) {
        Write-Host "Arret de $($item.Name) (PID $($item.PID))..."
        & taskkill.exe /PID $item.PID /T /F 2>$null | Out-Null
    }
}
Remove-Item $PidFile -Force
Write-Host "Arret termine." -ForegroundColor Green
