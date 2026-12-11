$ErrorActionPreference = 'Continue'
$gradleWrapper = Join-Path $PSScriptRoot 'gradlew.bat'
$logFile = Join-Path $PSScriptRoot 'build-full.log'

# Let cmd.exe merge Gradle's stdout/stderr before PowerShell receives the stream.
# This avoids PowerShell 5.1 wrapping Gradle stderr lines as NativeCommandError
# records, while preserving the real Gradle exit code from cmd.exe.
$command = '"' + $gradleWrapper + '" build --console=plain --warning-mode all --stacktrace --info 2>&1'
& $env:ComSpec /d /c $command | Tee-Object -FilePath $logFile
$buildExitCode = $LASTEXITCODE
exit $buildExitCode
