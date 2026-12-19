$ErrorActionPreference = "Stop"

$jdkBin = "C:\Program Files\Java\jdk-27\bin"
$java = Join-Path $jdkBin "java.exe"

if (-not (Test-Path "out")) {
    & "$PSScriptRoot\build.ps1"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

$port = if ($args.Count -gt 0) { $args[0] } else { "8080" }
& $java -cp "out;lib/*" com.vehiclerental.web.RentalServer $port
