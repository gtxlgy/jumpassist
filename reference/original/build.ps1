param(
    [string]$SdkRoot = $env:ANDROID_HOME
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Invoke-BuildTool {
    param([string]$Tool, [string[]]$Arguments)
    & $Tool @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Tool failed with exit code $LASTEXITCODE" }
}

if ($SdkRoot) { $SdkRoot = (Resolve-Path -LiteralPath $SdkRoot).Path }
Push-Location -LiteralPath $PSScriptRoot
try {
    if (!$SdkRoot -and (Test-Path -LiteralPath '.sdk/android-35/android.jar')) {
        $platform = '.sdk/android-35/android.jar'
        $tools = '.sdk/android-15'
    } else {
        if (!$SdkRoot) { $SdkRoot = $env:ANDROID_SDK_ROOT }
        if (!$SdkRoot) { throw 'Set ANDROID_HOME or pass -SdkRoot for Android SDK Platform 35 and Build-Tools 35.0.0.' }
        $platform = Join-Path $SdkRoot 'platforms/android-35/android.jar'
        $tools = Join-Path $SdkRoot 'build-tools/35.0.0'
    }

    $aapt = Join-Path $tools 'aapt2.exe'
    $d8 = Join-Path $tools 'd8.bat'
    $align = Join-Path $tools 'zipalign.exe'
    $sign = Join-Path $tools 'apksigner.bat'
    foreach ($required in @($platform, $aapt, $d8, $align, $sign)) {
        if (!(Test-Path -LiteralPath $required -PathType Leaf)) { throw "Missing $required" }
    }

    $build = Join-Path '.work' ([Guid]::NewGuid().ToString('N'))
    $classes = Join-Path $build 'classes'
    $generated = Join-Path $build 'generated'
    New-Item -Path $classes, $generated, 'dist' -ItemType Directory -Force | Out-Null
    $key = '.work/debug.keystore'
    if (!(Test-Path -LiteralPath $key)) {
        Invoke-BuildTool 'keytool' @('-genkeypair', '-keystore', $key, '-storepass', 'android',
            '-keypass', 'android', '-alias', 'androiddebugkey', '-dname', 'CN=Android Debug',
            '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000')
    }

    $compiled = Join-Path $build 'resources.zip'
    $unsigned = Join-Path $build 'unsigned.apk'
    $aligned = Join-Path $build 'aligned.apk'
    $bytecode = Join-Path $build 'classes.jar'
    $output = 'dist/JumpAssist.apk'
    $sources = @(Get-ChildItem -LiteralPath 'src/main/java' -Filter '*.java' -Recurse |
        ForEach-Object { Resolve-Path -Relative -LiteralPath $_.FullName })

    Invoke-BuildTool $aapt @('compile', '--dir', 'src/main/res', '-o', $compiled)
    Invoke-BuildTool $aapt @('link', '-I', $platform, '--manifest', 'src/main/AndroidManifest.xml',
        '--java', $generated, '-o', $unsigned, $compiled)
    Invoke-BuildTool 'javac' (@('--release', '11', '-encoding', 'UTF-8', '-cp', $platform, '-d', $classes,
        (Join-Path $generated 'local/jumpassist/R.java')) + $sources)
    Invoke-BuildTool 'jar' @('cf', $bytecode, '-C', $classes, '.')
    Invoke-BuildTool $d8 @('--release', '--lib', $platform, '--min-api', '30', '--output', $build, $bytecode)
    Invoke-BuildTool 'jar' @('uf', $unsigned, '-C', $build, 'classes.dex')
    Invoke-BuildTool $align @('-f', '4', $unsigned, $aligned)
    Invoke-BuildTool $sign @('sign', '--ks', $key, '--ks-pass', 'pass:android', '--key-pass', 'pass:android',
        '--v4-signing-enabled', 'false', '--out', $output, $aligned)
    Invoke-BuildTool $sign @('verify', '--verbose', $output)
    Write-Output (Resolve-Path -LiteralPath $output).Path
} finally {
    Pop-Location
}
