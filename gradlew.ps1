Param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]] $ScriptArgs
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Path $MyInvocation.MyCommand.Path -Parent
$WrapperProps = Join-Path $ScriptDir "gradle\wrapper\gradle-wrapper.properties"

if (-not (Test-Path $WrapperProps)) {
    Write-Error "Missing gradle/wrapper/gradle-wrapper.properties"
}

$distributionLine = (Select-String -Path $WrapperProps -Pattern '^distributionUrl=').Line
if (-not $distributionLine) {
    Write-Error "distributionUrl not configured in gradle-wrapper.properties"
}

$distributionUrl = $distributionLine.Substring("distributionUrl=".Length).Replace("\:",":")

$gradleUserHome = if ($Env:GRADLE_USER_HOME) { $Env:GRADLE_USER_HOME } else { Join-Path $ScriptDir ".gradle" }
$distDir = Join-Path $gradleUserHome "wrapper\dists"
New-Item -ItemType Directory -Force -Path $distDir | Out-Null

$zipName = Split-Path $distributionUrl -Leaf
$distName = [System.IO.Path]::GetFileNameWithoutExtension($zipName)
$zipPath = Join-Path $distDir $zipName
$unpackDir = Join-Path $distDir $distName

if (-not (Test-Path $zipPath)) {
    Write-Host "Downloading Gradle distribution: $distributionUrl"
    Invoke-WebRequest -Uri $distributionUrl -OutFile $zipPath
}

if (-not (Test-Path $unpackDir)) {
    Write-Host "Unpacking Gradle distribution to $unpackDir"
    Expand-Archive -Path $zipPath -DestinationPath $unpackDir
}

$gradleExe = Get-ChildItem -Path $unpackDir -Recurse -Filter gradle.exe | Select-Object -First 1
if (-not $gradleExe) {
    Write-Error "Unable to locate Gradle executable in $unpackDir"
}

& $gradleExe.FullName @ScriptArgs
