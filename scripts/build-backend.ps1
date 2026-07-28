$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
$backendRoot = Join-Path $projectRoot "backend"
$sourceRoot = Join-Path $backendRoot "src"
$launcher = Join-Path $backendRoot "launcher.py"
$distRoot = Join-Path $backendRoot "dist"
$workRoot = Join-Path $backendRoot "build"

python -m pip install --disable-pip-version-check -r (Join-Path $backendRoot "requirements.txt")
python -m PyInstaller `
  --noconfirm `
  --clean `
  --onedir `
  --name "osl-backend" `
  --paths $sourceRoot `
  --specpath $backendRoot `
  --distpath $distRoot `
  --workpath $workRoot `
  $launcher

$executable = Join-Path $distRoot "osl-backend\osl-backend.exe"
if (-not (Test-Path -LiteralPath $executable)) {
  throw "Backend empacotado não foi encontrado em $executable"
}

Write-Host "Backend criado em $executable"
