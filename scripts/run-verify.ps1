# Этап Run and Verify: запуск развернутого JAR, Smoke Test и откат при ошибке.
param(
    [Parameter(Mandatory = $true)][string]$DeployDir,
    [ValidateSet('dev', 'test')][string]$Environment = 'dev'
)

$ErrorActionPreference = 'Stop'
try { [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false) } catch { }

$jar = Join-Path $DeployDir 'application.jar'
$configDir = Join-Path $DeployDir 'config'
$config = Join-Path $configDir "$Environment.properties"
$backupDir = Join-Path $DeployDir 'backup'
$backupJar = Join-Path $backupDir 'previous-application.jar'
$stateFile = Join-Path $backupDir 'deploy-state.txt'

function Get-Sha([string]$Path) { (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash }

function Get-ConfigValue([string]$Key) {
    $line = Get-Content -LiteralPath $config | Where-Object { $_.StartsWith("$Key=") } | Select-Object -First 1
    if ($line) { return $line.Substring($Key.Length + 1).Trim() }
    return ''
}

# Возвращает $true, только если код завершения 0 и результат соответствует конфигурации
function Test-Application {
    if (-not (Test-Path -LiteralPath $jar) -or -not (Test-Path -LiteralPath $config)) {
        Write-Host "SMOKE: нет файла $jar или $config"
        return $false
    }
    $javaArgs = @('-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8',
        "-Dapp.config=$config", '-jar', $jar, '--demo')

    # Сообщения Java в stderr не должны прерывать скрипт: результат определяется по коду завершения
    $ErrorActionPreference = 'Continue'
    $output = & java @javaArgs 2>&1 | ForEach-Object { "$_" }
    $code = $LASTEXITCODE
    $output | ForEach-Object { Write-Host $_ }
    Write-Host "SMOKE: код завершения = $code"
    if ($code -ne 0) { return $false }

    $expected = "SMOKE-TEST: PASSED env=$Environment maxBooks=$(Get-ConfigValue 'max.books.per.reader')" +
        " loanDays=$(Get-ConfigValue 'loan.period.days') "
    if (-not ($output | Where-Object { $_.StartsWith($expected) })) {
        Write-Host "SMOKE: в выводе нет ожидаемой строки: $expected"
        return $false
    }
    return $true
}

if (Test-Application) {
    Write-Host "VERIFY: УСПЕХ, окружение $Environment, SHA256=$(Get-Sha $jar)"
    exit 0
}

Write-Host 'VERIFY: ОШИБКА, новая версия не прошла проверку. Начинаю ROLLBACK'
$hasBackup = (Test-Path -LiteralPath $stateFile) -and ((Get-Content -LiteralPath $stateFile) -contains 'HAS_BACKUP=True')

if (-not $hasBackup) {
    if (Test-Path -LiteralPath $jar) { Remove-Item -LiteralPath $jar -Force }
    Write-Host 'ROLLBACK НЕВОЗМОЖЕН: предыдущей версии нет. Неисправный application.jar удален'
    exit 1
}

try {
    Copy-Item -LiteralPath $backupJar -Destination $jar -Force
    Copy-Item -Path (Join-Path $backupDir 'config\*') -Destination $configDir -Force
    if ((Get-Sha $jar) -ne (Get-Sha $backupJar)) { throw 'контрольные суммы не совпали' }
} catch {
    Write-Host "ROLLBACK НЕ ВЫПОЛНЕН, нужно ручное восстановление: $($_.Exception.Message)"
    exit 1
}
Write-Host "ROLLBACK: восстановлен предыдущий JAR, SHA256=$(Get-Sha $jar)"

if (Test-Application) {
    Write-Host 'ROLLBACK: восстановленная версия проверена и работает'
} else {
    Write-Host 'ROLLBACK: восстановленная версия тоже не прошла проверку, нужна ручная диагностика'
}
# Сборка всегда неуспешна: новая версия не развернута
exit 1
