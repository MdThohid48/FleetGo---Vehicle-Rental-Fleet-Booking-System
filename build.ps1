$ErrorActionPreference = "Stop"

$jdkBin = "C:\Program Files\Java\jdk-27\bin"
$javac = Join-Path $jdkBin "javac.exe"
$java = Join-Path $jdkBin "java.exe"

New-Item -ItemType Directory -Force -Path out | Out-Null

$sources = Get-ChildItem -Path src, test -Recurse -Filter *.java | ForEach-Object { $_.FullName }
& $javac -cp "lib/*" -d out $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Build succeeded. Running automated tests..." -ForegroundColor Cyan
& $java -cp "out;lib/*" com.vehiclerental.VehicleRentalTest
exit $LASTEXITCODE
